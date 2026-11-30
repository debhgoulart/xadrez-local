package com.chesslan.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Participant identity in an active match session.
 */
public record ParticipantInfo(UUID playerId, String displayName) {
    public ParticipantInfo {
        Objects.requireNonNull(playerId, "playerId must not be null");
        displayName = PlayerProfile.validateAndNormalizeDisplayName(displayName);
    }
}
