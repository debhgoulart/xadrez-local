package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.ThemeMode;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Local player profile and application preferences.
 */
public record PlayerProfile(
        UUID playerId,
        String displayName,
        ThemeMode themeMode,
        boolean showCoordinates,
        String preferredNetworkInterface,
        Instant updatedAt
) {
    public static final int MAX_DISPLAY_NAME_LENGTH = 32;

    public PlayerProfile {
        Objects.requireNonNull(playerId, "playerId must not be null");
        displayName = validateAndNormalizeDisplayName(displayName);
        themeMode = themeMode != null ? themeMode : ThemeMode.DARK;
        preferredNetworkInterface = (preferredNetworkInterface == null || preferredNetworkInterface.isBlank())
                ? null
                : preferredNetworkInterface.trim();
        updatedAt = updatedAt != null ? updatedAt : Instant.now();
    }

    public static String validateAndNormalizeDisplayName(String rawName) {
        if (rawName == null) {
            throw new IllegalArgumentException("O nome do jogador não pode ser vazio.");
        }
        String sanitized = rawName.replaceAll("[\\p{Cntrl}]", "").trim();
        if (sanitized.isEmpty()) {
            throw new IllegalArgumentException("O nome do jogador não pode ser vazio.");
        }
        if (sanitized.length() > MAX_DISPLAY_NAME_LENGTH) {
            throw new IllegalArgumentException("O nome do jogador deve ter no máximo " + MAX_DISPLAY_NAME_LENGTH + " caracteres.");
        }
        return sanitized;
    }

    public PlayerProfile withDisplayName(String newName) {
        return new PlayerProfile(playerId, newName, themeMode, showCoordinates, preferredNetworkInterface, Instant.now());
    }

    public PlayerProfile withPreferences(ThemeMode newTheme, boolean newShowCoordinates, String newPreferredInterface) {
        return new PlayerProfile(playerId, displayName, newTheme, newShowCoordinates, newPreferredInterface, Instant.now());
    }
}
