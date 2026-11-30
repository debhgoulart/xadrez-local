package com.chesslan.infrastructure.persistence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.Objects;

/**
 * Applies versioned SQL migrations on startup inside a transaction.
 */
public final class SqliteSchemaMigrator {

    private static final Logger log = LoggerFactory.getLogger(SqliteSchemaMigrator.class);
    private static final String[] MIGRATION_RESOURCES = {
            "/db/migrations/V1__init.sql",
            "/db/migrations/V2__time_control.sql"
    };

    private final SqliteConnectionFactory connectionFactory;

    public SqliteSchemaMigrator(SqliteConnectionFactory connectionFactory) {
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory must not be null");
    }

    public void migrate() {
        try (Connection conn = connectionFactory.openConnection()) {
            conn.setAutoCommit(false);
            try {
                ensureMigrationTable(conn);
                for (int i = 0; i < MIGRATION_RESOURCES.length; i++) {
                    int version = i + 1;
                    if (!isVersionApplied(conn, version)) {
                        applySqlScript(conn, MIGRATION_RESOURCES[i]);
                        recordVersion(conn, version);
                        log.info("Applied SQLite migration V{}", version);
                    }
                }
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw new IllegalStateException("Failed to migrate SQLite database", e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("SQLite migration connection failed", e);
        }
    }

    private void ensureMigrationTable(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS schema_migrations (
                        version INTEGER PRIMARY KEY,
                        applied_at TEXT NOT NULL
                    );
                    """);
        }
    }

    private boolean isVersionApplied(Connection conn, int version) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM schema_migrations WHERE version = ?")) {
            ps.setInt(1, version);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void applySqlScript(Connection conn, String resourcePath) throws IOException, SQLException {
        String sql;
        try (InputStream is = SqliteSchemaMigrator.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                throw new IllegalStateException("Migration resource not found: " + resourcePath);
            }
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
        String[] statements = sql.split(";");
        try (Statement stmt = conn.createStatement()) {
            for (String raw : statements) {
                String trimmed = raw.trim();
                if (!trimmed.isEmpty()) {
                    stmt.execute(trimmed);
                }
            }
        }
    }

    private void recordVersion(Connection conn, int version) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO schema_migrations (version, applied_at) VALUES (?, ?)")) {
            ps.setInt(1, version);
            ps.setString(2, Instant.now().toString());
            ps.executeUpdate();
        }
    }
}
