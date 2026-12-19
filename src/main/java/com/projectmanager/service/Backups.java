package com.projectmanager.service;

import com.projectmanager.database.AppPaths;
import com.projectmanager.repository.Ledger;
import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.*;
import javax.sql.DataSource;

public record Backups(AppPaths paths, DataSource source) {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(Backups.class);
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
            // Only publish archives that pass the same checks as a restore.
            try (var verified=inspect(partial)) { /* close removes the extracted copy */ }
            Path saved=Files.move(partial,target);
            LOG.info("Verified {} backup created",owner==null?"manual":"automatic");
            return saved;
        } catch (Exception failure) {
            LOG.warn("Backup creation failed ({})",failure.getClass().getSimpleName());
            throw failure;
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

    /** Called under the workspace lock before SQLite opens. Each move can be retried after a crash. */
    public static void recover(AppPaths paths) throws IOException {
        Path marker=paths.root().resolve(AppPaths.RESTORE_MARKER);
        if (Files.notExists(marker)) return;
        String id=Files.readString(marker);
        if (!id.matches("previous-[0-9]+")) throw new IOException("Invalid restore marker");
        Path old=paths.root().resolve(id);
        if (!Files.isDirectory(old,LinkOption.NOFOLLOW_LINKS)) throw new IOException("Missing recovery directory");
        for (String name:List.of("attachments","database")) {
            Path original=old.resolve(name), live=paths.root().resolve(name);
            if (Files.notExists(original)) continue;
            if (!Files.isDirectory(original,LinkOption.NOFOLLOW_LINKS)) throw new IOException("Invalid recovery directory");
            if (!Files.notExists(live))
                Files.move(live,old.resolve(name+"-incoming-"+UUID.randomUUID()),StandardCopyOption.ATOMIC_MOVE);
            Files.move(original,live,StandardCopyOption.ATOMIC_MOVE);
        }
        if (!Files.isRegularFile(paths.database()) || !Files.isDirectory(paths.root().resolve("attachments")))
            throw new IOException("Incomplete restore recovery");
        Files.delete(marker);
        LOG.warn("Rolled back interrupted workspace restore");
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
            Path marker=paths.root().resolve(AppPaths.RESTORE_MARKER);
            Files.writeString(marker,old.getFileName().toString(),StandardOpenOption.CREATE_NEW,StandardOpenOption.SYNC);
            try {
                for (String name:List.of("database","attachments")) {
                    Path live=paths.root().resolve(name);
                    Path previous=old.resolve(name);
                    Path incoming=directory.resolve(name);
                    Files.move(live,previous,StandardCopyOption.ATOMIC_MOVE);
                    Files.move(incoming,live,StandardCopyOption.ATOMIC_MOVE);
                }
                try (var c=source.getConnection()) {
                    if (!"ok".equals(scalar(c,"PRAGMA integrity_check"))) throw new IOException("Restore failed");
                    scalar(c,"PRAGMA journal_mode=WAL");
                }
                Files.delete(marker);
            } catch (Exception failure) {
                LOG.error("Workspace restore failed ({})",failure.getClass().getSimpleName());
                try { recover(paths); }
                catch (IOException rollback) { failure.addSuppressed(rollback); }
                throw failure;
            }
            try { discard(old); }
            catch (IOException cleanup) {
                org.slf4j.LoggerFactory.getLogger(Backups.class).warn("Previous workspace retained at {}",old,cleanup);
            }
            LOG.info("Workspace restore completed with safety backup");
            return safety;
        }
    }

    private static void verifyDatesAndPayments(Connection c) throws SQLException {
        try (var statement=c.createStatement();
             var dates=statement.executeQuery("""
                 SELECT date FROM expenses UNION ALL SELECT date FROM expense_payments
                 UNION ALL SELECT date FROM income
                 UNION ALL SELECT start_date FROM projects WHERE start_date IS NOT NULL
                 UNION ALL SELECT expected_date FROM projects WHERE expected_date IS NOT NULL
                 UNION ALL SELECT completed_date FROM projects WHERE completed_date IS NOT NULL
                 """)) {
            while (dates.next()) java.time.LocalDate.parse(dates.getString(1));
        } catch (java.time.DateTimeException invalid) {
            throw new SQLException("Invalid ledger date",invalid);
        }
        try (var statement=c.createStatement();
             var rows=statement.executeQuery("""
                 SELECT e.id FROM expenses e JOIN expense_payments p ON p.expense_id=e.id
                 GROUP BY e.id HAVING min(p.date)<e.date OR sum(p.amount)>e.amount LIMIT 1
                 """)) {
            if (rows.next()) throw new SQLException("Invalid payments for expense "+rows.getLong(1));
        }
    }

    private static void verifyLineAmounts(Connection c,int scale) throws SQLException {
        var calc=new FinancialCalculationService(scale);
        try (var statement=c.createStatement();
             var rows=statement.executeQuery("SELECT id,material,quantity,unit,rate,amount FROM expense_items")) {
            while (rows.next()) {
                try {
                    var item=new FinancialCalculationService.Item(rows.getString(2),
                        new java.math.BigDecimal(rows.getString(3)),rows.getString(4),new java.math.BigDecimal(rows.getString(5)));
                    if (calc.minor(calc.line(item))!=rows.getLong(6))
                        throw new SQLException("Incorrect amount for material line "+rows.getLong(1));
                } catch (IllegalArgumentException | ArithmeticException invalid) {
                    throw new SQLException("Invalid material line "+rows.getLong(1),invalid);
                }
            }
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
                        || !"ok".equals(scalar(c,"PRAGMA integrity_check"))
                        || !"0".equals(scalar(c,"SELECT COUNT(*) FROM pragma_foreign_key_check")))
                    throw new IOException("Incompatible database");
                String tables="SELECT group_concat(sql,';') FROM (SELECT sql FROM sqlite_master WHERE sql IS NOT NULL ORDER BY type,name)";
                if (!scalar(live,tables).equals(scalar(c,tables))) throw new IOException("Schema mismatch");
                String precision=scalar(c,scale);
                String notice="";
                if (!scalar(live,scale).equals(precision)) {
                    if (!"0".equals(scalar(live,"SELECT COUNT(*) FROM projects")))
                        throw new IOException("Currency precision differs. Restore into an empty workspace.");
                    notice="\nRestore will set currency decimal places to "+precision+".";
                }
                Ledger.verifyInvoices(c,null);
                verifyDatesAndPayments(c);
                verifyLineAmounts(c,Integer.parseInt(precision));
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
                return new Staged(staging,created+" · schema "+schema+" · "+scalar(c,"SELECT COUNT(*) FROM projects")+" projects"+notice);
            }
        } catch (Exception e) {
            discard(staging);
            throw e;
        }
    }
}
