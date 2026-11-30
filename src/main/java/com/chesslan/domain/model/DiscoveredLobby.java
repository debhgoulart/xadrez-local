package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.ColorPreference;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Lobby discovered on the local network via UDP beacon.
 */
public record DiscoveredLobby(
        UUID lobbyId,
        String matchName,
        String hostName,
        ColorPreference hostColorPreference,
        String timeControlLabel,
        String hostIp,
        int tcpPort,
        Instant lastSeenAt
) {
    public DiscoveredLobby {
        Objects.requireNonNull(lobbyId, "lobbyId must not be null");
        Objects.requireNonNull(matchName, "matchName must not be null");
        Objects.requireNonNull(hostName, "hostName must not be null");
        Objects.requireNonNull(hostColorPreference, "hostColorPreference must not be null");
        Objects.requireNonNull(timeControlLabel, "timeControlLabel must not be null");
        Objects.requireNonNull(hostIp, "hostIp must not be null");
        lastSeenAt = lastSeenAt != null ? lastSeenAt : Instant.now();
    }
}
