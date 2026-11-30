package com.chesslan.infrastructure.persistence;

import com.chesslan.application.port.AppPathsPort;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

/**
 * Creates configured SQLite JDBC connections (WAL mode, foreign_keys=ON, busy_timeout=5000).
 */
public final class SqliteConnectionFactory {

    static {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private final Path databasePath;
    private final String jdbcUrl;

    public SqliteConnectionFactory(AppPathsPort appPaths) {
        this(Objects.requireNonNull(appPaths, "appPaths must not be null").databaseFile());
    }

    public SqliteConnectionFactory(Path databasePath) {
        this.databasePath = Objects.requireNonNull(databasePath, "databasePath must not be null").toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + this.databasePath;
    }

    public Connection openConnection() throws SQLException {
        ensureParentDirectory();
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA journal_mode=WAL;");
            stmt.execute("PRAGMA foreign_keys=ON;");
            stmt.execute("PRAGMA busy_timeout=5000;");
        }
        return conn;
    }

    public Path databasePath() {
        return databasePath;
    }

    private void ensureParentDirectory() {
        Path parent = databasePath.getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                throw new UncheckedIOException("Unable to create database directory: " + parent, e);
            }
        }
    }
}
