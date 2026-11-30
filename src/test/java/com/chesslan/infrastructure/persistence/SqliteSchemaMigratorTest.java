package com.chesslan.infrastructure.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class SqliteSchemaMigratorTest {

    @TempDir
    Path tempDir;

    @Test
    void migratesExistingV1DatabaseToV2PreservingPhase1MatchesWithNoClockDefaults() throws Exception {
        Path dbPath = tempDir.resolve("legacy-v1.db");
        SqliteConnectionFactory factory = new SqliteConnectionFactory(dbPath);

        // Simulate existing Phase 1 database containing a saved match without time_control columns
        String v1Sql;
        try (InputStream is = getClass().getResourceAsStream("/db/migrations/V1__init.sql")) {
            assertNotNull(is);
            v1Sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        try (Connection conn = factory.openConnection();
             Statement stmt = conn.createStatement()) {
            for (String statement : v1Sql.split(";")) {
                String trimmed = statement.trim();
                if (!trimmed.isEmpty()) {
                    stmt.execute(trimmed);
                }
            }
            stmt.execute("INSERT INTO schema_migrations (version, applied_at) VALUES (1, '2026-01-01T00:00:00Z')");
            stmt.execute("""
                    INSERT INTO matches (
                        match_id, match_name, local_player_color, white_player_name, black_player_name,
                        result, termination_reason, initial_fen, pgn_text, move_count, started_at, ended_at, saved_at
                    ) VALUES (
                        'legacy-match-1', 'Sala Legacy', 'WHITE', 'Alice', 'Bob',
                        'WHITE_WIN', 'CHECKMATE', 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1',
                        '1. e4 e5', 2, '2026-01-01T10:00:00Z', '2026-01-01T10:15:00Z', '2026-01-01T10:15:01Z'
                    )
                    """);
        }

        // Run V2 migrator
        SqliteSchemaMigrator migrator = new SqliteSchemaMigrator(factory);
        migrator.migrate();
        // Idempotent second call
        migrator.migrate();

        try (Connection conn = factory.openConnection();
             Statement stmt = conn.createStatement()) {
            try (ResultSet rs = stmt.executeQuery("SELECT MAX(version) FROM schema_migrations")) {
                assertTrue(rs.next());
                assertEquals(2, rs.getInt(1));
            }
            try (ResultSet rs = stmt.executeQuery(
                    "SELECT time_control_category, initial_time_seconds, increment_seconds, time_control_label " +
                            "FROM matches WHERE match_id = 'legacy-match-1'")) {
                assertTrue(rs.next());
                assertEquals("NO_CLOCK", rs.getString("time_control_category"));
                assertEquals(0, rs.getInt("initial_time_seconds"));
                assertEquals(0, rs.getInt("increment_seconds"));
                assertEquals("Sem relógio", rs.getString("time_control_label"));
            }
        }
    }
}
