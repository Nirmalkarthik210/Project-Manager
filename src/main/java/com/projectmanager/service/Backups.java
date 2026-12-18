package com.projectmanager.service;

import com.projectmanager.database.AppPaths;
import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.*;
import javax.sql.DataSource;

public record Backups(AppPaths paths, DataSource source) {
    private static final String DB = AppPaths.DB;
    private static final String META = "backup.properties";
    private static final String VERSION = "SELECT version FROM flyway_schema_history WHERE success=1 ORDER BY installed_rank DESC LIMIT 1";

    private static String scalar(Connection c, String sql) throws SQLException {
        try (var stmt=c.createStatement(); var result=stmt.executeQuery(sql)) {
            if (!result.next()) throw new SQLException("Missing result");
            return result.getString(1);
        }
    }

    private static void add(ZipOutputStream out, String name, Path file) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        Files.copy(file,out);
        out.closeEntry();
    }

    public void validateFolder(Path folder) throws IOException {
        Path existing=folder.toAbsolutePath().normalize();
        while (existing!=null && Files.notExists(existing)) existing=existing.getParent();
        if (existing==null) throw new IOException("Backup location unavailable");
        var real=existing.toRealPath();
        for (String name:List.of("database","attachments"))
            if (real.startsWith(paths.root().resolve(name).toRealPath()))
                throw new IOException("Choose a folder outside the database and attachment directories");
    }

    public Path create(Path folder) throws Exception {
        return create(folder,LocalDateTime.now(),null);
    }

    public record History(Path file,LocalDateTime created,boolean automatic) {}
    private static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss_SSS");

    public List<History> history(Path folder) throws IOException {
        if (Files.notExists(folder)) return List.of();
        var result=new ArrayList<History>();
        try (var files=Files.list(folder)) {
            for (var file:files.filter(p -> Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).toList()) {
                String name=file.getFileName().toString();
                boolean automatic=name.startsWith("ProjectManager_Auto_");
                if (!automatic && !name.startsWith("ProjectManager_Backup_")) continue;
                if (!name.endsWith(".zip")) continue;
                try {
                    var date=LocalDateTime.parse(name.substring(automatic?20:22,name.length()-4),STAMP);
                    result.add(new History(file,date,automatic));
                } catch (java.time.DateTimeException | IndexOutOfBoundsException ignored) { }
            }
        }
        result.sort(Comparator.comparing(History::created).reversed());
        return List.copyOf(result);
    }

    private boolean owned(History item,String owner) {
        if (!item.automatic()) return false;
        try (var zip=new ZipFile(item.file().toFile())) {
            var meta=new Properties();
            var entry=zip.getEntry(META);
            if (entry==null || entry.getSize()>8192 || (zip.getEntry(DB)==null && zip.getEntry(AppPaths.PREVIOUS_DB)==null)) return false;
            try (var in=zip.getInputStream(entry)) { meta.load(in); }
            return owner.equals(meta.getProperty("automaticOwner")) &&
                item.created().format(STAMP).equals(meta.getProperty("created"));
        } catch (IOException | IllegalArgumentException ex) { return false; }
    }

    public Optional<Path> automatic(Path folder,LocalDateTime now,int days,int retain) throws Exception {
        if (days<1 || retain<1) throw new IllegalArgumentException("Invalid backup schedule");
        validateFolder(folder);
        var config=Files.createDirectories(paths.root().resolve("config")).resolve("backup-owner");
        if (Files.notExists(config)) Files.writeString(config,UUID.randomUUID().toString(),StandardOpenOption.CREATE_NEW);
        String owner=UUID.fromString(Files.readString(config)).toString();
        var previous=history(folder).stream().filter(h -> owned(h,owner)).toList();
        if (!previous.isEmpty() && previous.getFirst().created().toLocalDate().plusDays(days).isAfter(now.toLocalDate()))
            return Optional.empty();
        Path created=create(folder,now,owner);
        for (int i=retain-1;i<previous.size();i++) {
            var old=previous.get(i);
            if (owned(old,owner)) Files.deleteIfExists(old.file());
        }
        return Optional.of(created);
    }

    private Path create(Path folder,LocalDateTime now,String owner) throws Exception {
        validateFolder(folder);
        Files.createDirectories(folder);
        validateFolder(folder);
        var stamp=now.format(STAMP);
        Path target=folder.resolve((owner==null?"ProjectManager_Backup_":"ProjectManager_Auto_")+stamp+".zip");
        Path partial=Files.createTempFile(folder,"snapshot-",".tmp");
        Path work=Files.createTempDirectory(paths.root(),"snapshot-");
        Path snapshot=work.resolve("project.db");
        var meta=new Properties();
        if (owner!=null) meta.setProperty("automaticOwner",owner);
        try {
            try (var c=source.getConnection(); var statement=c.prepareStatement("VACUUM INTO ?")) {
                statement.setString(1,snapshot.toString());
                statement.execute();
                meta.setProperty("schema",scalar(c,VERSION));
                meta.setProperty("created",stamp);
                meta.setProperty("format","ProjectManager-1");
            }
            try (var zip=new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(partial)));
                 var files=Files.walk(paths.root().resolve("attachments"))) {
                zip.putNextEntry(new ZipEntry(META));
                meta.store(zip,null);
                zip.closeEntry();
                add(zip,DB,snapshot);
                for (var file:files.filter(p -> Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).toList())
                    add(zip,paths.root().relativize(file).toString().replace('\\','/'),file);
            }
            return Files.move(partial,target);
        } finally {
            Files.deleteIfExists(partial);
            Files.deleteIfExists(snapshot);
            Files.deleteIfExists(work);
        }
    }

    private static void extract(Path archive,Path staging) throws IOException {
        long left=8L*1024*1024*1024;
        try (var zip=new ZipFile(archive.toFile())) {
            var entries=zip.entries();
            if (zip.size()>100000) throw new IOException("Too many entries");
            byte[] buffer=new byte[65536];
            while (entries.hasMoreElements()) {
                var entry=entries.nextElement();
                String name=entry.getName();
                if (name.equals(AppPaths.PREVIOUS_DB)) name=DB;
                if (!(name.equals(META) || name.equals(DB) || name.startsWith("attachments/"))
                    || name.contains("\\") || name.contains(":") || name.contains("../") || entry.isDirectory())
                    throw new IOException("Invalid backup path");
                Path file=staging.resolve(name).normalize();
                if (!file.startsWith(staging)) throw new IOException("Invalid backup path");
                Files.createDirectories(file.getParent());
                CRC32 crc=new CRC32();
                try (var in=zip.getInputStream(entry); var out=Files.newOutputStream(file,StandardOpenOption.CREATE_NEW)) {
                    for (int n;(n=in.read(buffer))!=-1;) {
                        left-=n;
                        if (left<0) throw new IOException("Archive too large");
                        crc.update(buffer,0,n);
                        out.write(buffer,0,n);
                    }
                }
                if (crc.getValue()!=entry.getCrc()) throw new IOException("Checksum mismatch");
            }
        }
    }

    private static void discard(Path directory) throws IOException {
        try (var files=Files.walk(directory)) {
            for (var file:files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
        }
    }

    public final class Staged implements AutoCloseable {
        private final Path directory;
        private final String description;
        private Staged(Path dir,String info) { directory=dir; description=info; }
        public String description() { return description; }
        public void close() throws IOException { discard(directory); }

        public Path restore() throws Exception {
            for (String name:List.of("database","attachments")) {
                try (var files=Files.walk(paths.root().resolve(name))) {
                    if (files.anyMatch(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip")))
                        throw new IOException("Move existing ZIP archives outside database and attachments before restoring");
                }
            }
            Path safety=create(paths.root().resolve("backups"));
            var incomingDb=directory.resolve(DB);
            var liveName=paths.database().getFileName();
            if (!incomingDb.getFileName().equals(liveName))
                Files.move(incomingDb,incomingDb.resolveSibling(liveName));
            Path old=Files.createTempDirectory(paths.root(),"previous-");
            var swaps=new ArrayDeque<Path[]>();
            try {
                for (String name:List.of("database","attachments")) {
                    Path live=paths.root().resolve(name);
                    Path previous=old.resolve(name);
                    Path incoming=directory.resolve(name);
                    Files.move(live,previous,StandardCopyOption.ATOMIC_MOVE);
                    swaps.push(new Path[]{previous,live});
                    Files.move(incoming,live,StandardCopyOption.ATOMIC_MOVE);
                    swaps.push(new Path[]{live,incoming});
                }
                try (var c=source.getConnection()) {
                    if (!"ok".equals(scalar(c,"PRAGMA integrity_check"))) throw new IOException("Restore failed");
                    scalar(c,"PRAGMA journal_mode=WAL");
                }
            } catch (Exception failure) {
                for (var move:swaps) Files.move(move[0],move[1],StandardCopyOption.ATOMIC_MOVE);
                throw failure;
            }
            discard(old);
            return safety;
        }
    }

    public Staged inspect(Path archive) throws Exception {
        Path staging=Files.createTempDirectory(paths.root(),"restore-");
        try {
            extract(archive,staging);
            var meta=new Properties();
            try (var in=Files.newInputStream(staging.resolve(META))) { meta.load(in); }
            if (!Set.of("ProjectManager-1",AppPaths.PREVIOUS_FORMAT).contains(meta.getProperty("format","")) || !Files.isRegularFile(staging.resolve(DB)))
                throw new IOException("Invalid backup");
            String created=meta.getProperty("created","");
            LocalDateTime.parse(created,DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss_SSS"));
            for (String dir:List.of("expenses","income","company")) Files.createDirectories(staging.resolve("attachments/"+dir));
            try (var live=source.getConnection(); var c=DriverManager.getConnection("jdbc:sqlite:"+staging.resolve(DB))) {
                String schema=scalar(live,VERSION);
                String scale="SELECT value FROM settings WHERE key='scale'";
                if (!schema.equals(meta.getProperty("schema")) || !schema.equals(scalar(c,VERSION))
                        || !scalar(live,scale).equals(scalar(c,scale)) || !"ok".equals(scalar(c,"PRAGMA integrity_check"))
                        || !"0".equals(scalar(c,"SELECT COUNT(*) FROM pragma_foreign_key_check")))
                    throw new IOException("Incompatible database");
                String tables="SELECT group_concat(sql,';') FROM (SELECT sql FROM sqlite_master WHERE sql IS NOT NULL ORDER BY type,name)";
                if (!scalar(live,tables).equals(scalar(c,tables))) throw new IOException("Schema mismatch");
                String logo=scalar(c,"SELECT coalesce((SELECT value FROM settings WHERE key='logo'),'')");
                if (!logo.isEmpty() && (!logo.matches("[a-f0-9-]{36}[.]png") ||
                        !Files.isRegularFile(staging.resolve("attachments/company").resolve(logo))))
                    throw new IOException("Missing company logo");
                try (var s=c.createStatement(); var rows=s.executeQuery("SELECT path FROM attachments")) {
                    while (rows.next()) {
                        var path=staging.resolve(rows.getString(1)).normalize();
                        if (!path.startsWith(staging.resolve("attachments")) || !Files.isRegularFile(path))
                            throw new IOException("Missing attachment");
                    }
                }
                return new Staged(staging,created+" · schema "+schema+" · "+scalar(c,"SELECT COUNT(*) FROM projects")+" projects");
            }
        } catch (Exception e) {
            discard(staging);
            throw e;
        }
    }
}
