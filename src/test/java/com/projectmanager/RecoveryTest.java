package com.projectmanager;

import com.projectmanager.database.*;
import com.projectmanager.service.Backups;
import java.io.IOException;
import java.nio.file.*;
import java.util.zip.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class RecoveryTest {
    @Test void interruptedSwaps(@TempDir Path base) throws Exception {
        for (int step=0;step<=4;step++) {
            Path parent=base.resolve("step"+step);
            Path root=parent.resolve("ProjectManager");
            Files.createDirectories(parent.resolve("ConstructionManager/database"));
            Files.createFile(parent.resolve("ConstructionManager/"+AppPaths.PREVIOUS_DB));
            Path db=Files.createDirectories(root.resolve("database"));
            Path files=Files.createDirectories(root.resolve("attachments"));
            Files.writeString(db.resolve("project.db"),"original ledger");
            Files.writeString(files.resolve("receipt"),"original receipt");
            Path old=Files.createTempDirectory(root,"previous-");
            Files.writeString(root.resolve(AppPaths.RESTORE_MARKER),old.getFileName().toString());
            if (step>=1) Files.move(db,old.resolve("database"));
            if (step>=2) Files.writeString(Files.createDirectory(db).resolve("project.db"),"incoming");
            if (step>=3) Files.move(files,old.resolve("attachments"));
            if (step>=4) Files.writeString(Files.createDirectory(files).resolve("receipt"),"incoming");
            var paths=AppPaths.forUser(parent);
            assertEquals(root,paths.root());
            Files.createDirectories(db);
            Files.createDirectories(files);
            Backups.recover(paths);
            Backups.recover(paths);
            assertEquals("original ledger",Files.readString(paths.database()));
            assertEquals("original receipt",Files.readString(files.resolve("receipt")));
            assertTrue(Files.notExists(root.resolve(AppPaths.RESTORE_MARKER)));
        }
    }

    @Test void rejectsMissingFileAndChangedSchema(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("database"));
        Files.createDirectories(root.resolve("attachments"));
        var paths=new AppPaths(root);
        var service=new Backups(paths,Database.start(paths));
        var folder=root.resolve("backups");
        var original=service.create(folder);
        try (var c=service.source().getConnection(); var s=c.createStatement()) {
            s.execute("CREATE TABLE unexpected(id INTEGER)");
            var failure=assertThrows(IOException.class,()->service.inspect(original));
            assertEquals("Schema mismatch",failure.getMessage());
            s.execute("DROP TABLE unexpected");
            s.execute("INSERT INTO projects(code,name,client,contract,budget,status) VALUES('A','Demo','Sample',1,1,'Planned')");
            s.execute("INSERT INTO income(project_id,date,type_id,contract,amount,method_id) VALUES(1,'2026-01-01',1,1,1,1)");
            s.execute("INSERT INTO attachments(income_id,path,original_name) VALUES(1,'attachments/income/missing.pdf','receipt.pdf')");
        }
        var missing=assertThrows(IOException.class,()->service.create(folder));
        assertEquals("Missing attachment",missing.getMessage());
        assertEquals(1,service.history(folder).size());
        assertTrue(Files.exists(original));
    }

    @Test void failedAttachmentSwapRollsBackDatabase(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("database"));
        Path files=Files.createDirectories(root.resolve("attachments"));
        var paths=new AppPaths(root);
        var service=new Backups(paths,Database.start(paths));
        var archive=service.create(root.resolve("backups"));
        Files.writeString(files.resolve("receipt.txt"),"current");
        try (var c=service.source().getConnection(); var s=c.createStatement()) {
            s.execute("INSERT INTO settings VALUES('rollback-test','current')");
        }
        try (var staged=service.inspect(archive); var dirs=Files.newDirectoryStream(root,"restore-*")) {
            Path incoming=dirs.iterator().next();
            Files.move(incoming.resolve("attachments"),incoming.resolve("unavailable"));
            assertThrows(NoSuchFileException.class,staged::restore);
        }
        assertTrue(Files.notExists(root.resolve(AppPaths.RESTORE_MARKER)));
        assertEquals("current",Files.readString(files.resolve("receipt.txt")));
        try (var c=service.source().getConnection(); var s=c.createStatement();
             var rows=s.executeQuery("SELECT value FROM settings WHERE key='rollback-test'")) {
            assertTrue(rows.next());
            assertEquals("current",rows.getString(1));
        }
    }

    @Test void rejectsTraversal(@TempDir Path root) throws Exception {
        Path archive=root.resolve("bad.zip");
        try (var zip=new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("attachments/../../outside"));
            zip.write(1);
        }
        var service=new Backups(new AppPaths(root),null);
        var error=assertThrows(IOException.class,()->service.inspect(archive));
        assertEquals("Invalid backup path",error.getMessage());
        assertTrue(Files.notExists(root.resolve("outside")));
    }
}
