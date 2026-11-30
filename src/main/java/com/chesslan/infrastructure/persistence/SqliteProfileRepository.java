package com.chesslan.infrastructure.persistence;

import com.chesslan.application.port.ProfileRepository;
import com.chesslan.domain.model.DomainEnums.ThemeMode;
import com.chesslan.domain.model.PlayerProfile;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * SQLite-backed repository for the single local PlayerProfile row (id = 1).
 */
public final class SqliteProfileRepository implements ProfileRepository {

    private static final String DEFAULT_NAME = "Jogador";
    private final SqliteConnectionFactory connectionFactory;

    public SqliteProfileRepository(SqliteConnectionFactory connectionFactory) {
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory must not be null");
    }

    @Override
    public Optional<PlayerProfile> findExisting() {
        String sql = """
                SELECT player_id, display_name, theme_mode, show_coordinates, preferred_interface, updated_at
                FROM player_profile
                WHERE id = 1
                """;
        try (Connection conn = connectionFactory.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                return Optional.empty();
            }
            return Optional.of(new PlayerProfile(
                    UUID.fromString(rs.getString("player_id")),
                    rs.getString("display_name"),
                    ThemeMode.valueOf(rs.getString("theme_mode")),
                    rs.getInt("show_coordinates") == 1,
                    rs.getString("preferred_interface"),
                    Instant.parse(rs.getString("updated_at"))
            ));
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load player profile", e);
        }
    }

    @Override
    public PlayerProfile loadOrCreateDefault() {
        Optional<PlayerProfile> existing = findExisting();
        if (existing.isPresent()) {
            return existing.get();
        }
        PlayerProfile created = new PlayerProfile(
                UUID.randomUUID(),
                DEFAULT_NAME,
                ThemeMode.DARK,
                true,
                null,
                Instant.now()
        );
        save(created);
        return created;
    }

    @Override
    public void save(PlayerProfile profile) {
        Objects.requireNonNull(profile, "profile must not be null");
        String sql = """
                INSERT INTO player_profile (id, player_id, display_name, theme_mode, show_coordinates, preferred_interface, updated_at)
                VALUES (1, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    display_name = excluded.display_name,
                    theme_mode = excluded.theme_mode,
                    show_coordinates = excluded.show_coordinates,
                    preferred_interface = excluded.preferred_interface,
                    updated_at = excluded.updated_at
                """;
        try (Connection conn = connectionFactory.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, profile.playerId().toString());
            ps.setString(2, profile.displayName());
            ps.setString(3, profile.themeMode().name());
            ps.setInt(4, profile.showCoordinates() ? 1 : 0);
            ps.setString(5, profile.preferredNetworkInterface());
            ps.setString(6, profile.updatedAt().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to save player profile", e);
        }
    }
}
