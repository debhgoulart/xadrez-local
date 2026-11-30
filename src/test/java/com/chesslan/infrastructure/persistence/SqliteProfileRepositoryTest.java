package com.chesslan.infrastructure.persistence;

import com.chesslan.domain.model.DomainEnums.ThemeMode;
import com.chesslan.domain.model.PlayerProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SqliteProfileRepositoryTest {

    @Test
    void createsDefaultProfileAndPersistsUpdates(@TempDir Path tempDir) {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(tempDir.resolve("chesslan.db"));
        new SqliteSchemaMigrator(factory).migrate();
        SqliteProfileRepository repository = new SqliteProfileRepository(factory);

        PlayerProfile initial = repository.loadOrCreateDefault();
        assertNotNull(initial.playerId());
        assertEquals("Jogador", initial.displayName());
        assertEquals(ThemeMode.DARK, initial.themeMode());
        assertTrue(initial.showCoordinates());

        PlayerProfile modified = initial
                .withDisplayName("Carlos")
                .withPreferences(ThemeMode.LIGHT, false, "radmin0");
        repository.save(modified);

        PlayerProfile reloaded = repository.loadOrCreateDefault();
        assertEquals(initial.playerId(), reloaded.playerId());
        assertEquals("Carlos", reloaded.displayName());
        assertEquals(ThemeMode.LIGHT, reloaded.themeMode());
        assertFalse(reloaded.showCoordinates());
        assertEquals("radmin0", reloaded.preferredNetworkInterface());
    }
}
