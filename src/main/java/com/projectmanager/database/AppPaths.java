package com.projectmanager.database;

import java.io.IOException;
import java.nio.file.*;

public record AppPaths(Path root) {
    public static final String RESTORE_MARKER = "restore.pending";
    // Earlier Project Manager releases used these identifiers for the shared ledger and its ZIPs.
    private static final String PREVIOUS_HOME="ConstructionManager";
    public static final String PREVIOUS_FORMAT=PREVIOUS_HOME+"-1";
    public static final String PREVIOUS_DB="database/construction.db";
    public static final String DB="database/project.db";

    public static AppPaths forUser(Path base) {
        Path home=base.resolve("ProjectManager");
        Path previous=base.resolve(PREVIOUS_HOME);
        if (Files.notExists(home.resolve(DB)) && Files.notExists(home.resolve(RESTORE_MARKER))
                && (Files.isRegularFile(previous.resolve(PREVIOUS_DB)) || Files.exists(previous.resolve(RESTORE_MARKER))))
            return new AppPaths(previous);
        return new AppPaths(home);
    }

    public static AppPaths open() throws IOException {
        String local = System.getenv("LOCALAPPDATA");
        Path base = local == null ? Path.of(System.getProperty("user.home"), ".local", "share") : Path.of(local);
        String override=System.getProperty("projectmanager.data",System.getProperty("construction.data"));
        var paths = override==null?forUser(base.toAbsolutePath().normalize()):
            new AppPaths(Path.of(override).toAbsolutePath().normalize());
        for (String name : new String[]{"database","attachments/expenses","attachments/income",
                "attachments/company","backups","exports","logs","config"})
            Files.createDirectories(paths.root.resolve(name));
        return paths;
    }
    public Path database() {
        Path current=root.resolve(DB);
        return Files.notExists(current) && Files.isRegularFile(root.resolve(PREVIOUS_DB))?root.resolve(PREVIOUS_DB):current;
    }
}
