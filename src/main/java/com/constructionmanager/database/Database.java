package com.constructionmanager.database;

import java.nio.file.*;
import java.sql.*;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.sqlite.SQLiteDataSource;

public final class Database {
    private Database() {}

    public static SQLiteDataSource start(AppPaths paths) throws Exception {
        var config = new org.sqlite.SQLiteConfig();
        config.enforceForeignKeys(true);
        config.setBusyTimeout(5000);
        var source = new SQLiteDataSource(config);
        source.setUrl("jdbc:sqlite:" + paths.database());

        boolean existing = Files.exists(paths.database()) && Files.size(paths.database()) > 0;
        var flyway = Flyway.configure().dataSource(source).cleanDisabled(true).load();
        if (existing && flyway.info().pending().length > 0) {
            try (var c = source.getConnection(); var stmt = c.prepareStatement("VACUUM INTO ?")) {
                stmt.setString(1, paths.root().resolve("backups/pre-upgrade-" + UUID.randomUUID() + ".db").toString());
                stmt.execute();
            }
        }
        flyway.migrate();
        try (var c = source.getConnection(); var stmt = c.createStatement()) {
            stmt.execute("PRAGMA journal_mode=WAL");
        }
        return source;
    }
}

