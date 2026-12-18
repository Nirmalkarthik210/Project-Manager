package com.constructionmanager.database;

import java.io.IOException;
import java.nio.file.*;

public record AppPaths(Path root) {
    public static AppPaths open() throws IOException {
        String local = System.getenv("LOCALAPPDATA");
        Path base = local == null ? Path.of(System.getProperty("user.home"), ".local", "share") : Path.of(local);
        var paths = new AppPaths(Path.of(System.getProperty("construction.data",
            base.resolve("ConstructionManager").toString())).toAbsolutePath().normalize());
        for (String name : new String[]{"database","attachments/expenses","attachments/income",
                "attachments/company","backups","exports","logs","config"})
            Files.createDirectories(paths.root.resolve(name));
        return paths;
    }
    public Path database() { return root.resolve("database/construction.db"); }
}
