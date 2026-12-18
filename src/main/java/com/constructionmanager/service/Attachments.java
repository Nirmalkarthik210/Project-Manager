package com.constructionmanager.service;

import com.constructionmanager.database.AppPaths;
import com.constructionmanager.repository.Ledger;
import com.constructionmanager.repository.Ledger.Attachment;
import com.constructionmanager.service.FinancialCalculationService.*;
import java.io.IOException;
import java.nio.file.*;
import java.sql.SQLException;
import java.util.*;

public record Attachments(AppPaths paths,Ledger ledger) {
    public static final class CleanupFailure extends IOException {
        public CleanupFailure(IOException cause) { super("Saved, but a previous attachment copy remains on disk.",cause); }
    }

    private void cleanup(Path path) throws CleanupFailure {
        try { Files.deleteIfExists(path); }
        catch (IOException ex) { throw new CleanupFailure(ex); }
    }

    public void deleteRecord(Entry entry,List<Attachment> items) throws SQLException,IOException {
        var targets=new ArrayList<Path>();
        for (var item:items) if (item.belongsTo(entry)) targets.add(file(item));
        ledger.remove(entry);
        CleanupFailure failure=null;
        for (var target:targets) {
            try { cleanup(target); }
            catch (CleanupFailure ex) { failure=ex; }
        }
        if (failure!=null) throw failure;
    }
    private static String folder(boolean expense) {
        return expense?"attachments/expenses/":"attachments/income/";
    }

    private Path directory(boolean expense) throws IOException {
        var root=paths.root().toRealPath();
        var dir=root.resolve(folder(expense));
        if (!dir.toRealPath().equals(dir)) throw new IOException("Invalid attachment directory");
        return dir;
    }

    public Path file(Attachment item) throws IOException {
        String prefix=folder(item.expense());
        if (!item.path().matches(prefix+"[a-f0-9-]{36}[.](pdf|jpeg|jpg|png)"))
            throw new IOException("Invalid attachment path");
        var path=directory(item.expense()).resolve(item.path().substring(prefix.length()));
        if (Files.isSymbolicLink(path)) throw new IOException("Invalid attachment link");
        return path;
    }

    public void save(Entry entry,Attachment old,Path source) throws IOException,SQLException {
        String original=source.getFileName().toString();
        String extension=original.substring(original.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        if (!original.contains(".") || !Set.of("pdf","jpg","jpeg","png").contains(extension)
            || !Files.isRegularFile(source)) throw new IOException("Choose a PDF, JPG, JPEG or PNG file.");
        boolean expense=entry.kind()==Kind.EXPENSE;
        String name=UUID.randomUUID()+"."+extension;
        var target=directory(expense).resolve(name);
        var previous=old==null?null:file(old);
        Files.createFile(target);
        try {
            try (var out=Files.newOutputStream(target)) { Files.copy(source,out); }
            ledger.saveAttachment(entry,old,folder(expense)+name,original);
        } catch (IOException | SQLException | RuntimeException ex) {
            Files.deleteIfExists(target);
            throw ex;
        }
        if (previous!=null) cleanup(previous);
    }

    public void remove(Entry entry,Attachment item) throws IOException,SQLException {
        var target=file(item);
        ledger.saveAttachment(entry,item,null,null);
        cleanup(target);
    }
}
