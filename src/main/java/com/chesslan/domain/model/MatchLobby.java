package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.DomainEnums.LobbyStatus;

import java.util.Objects;
import java.util.UUID;

/**
 * Active match lobby opened by the host awaiting an opponent.
 */
public record MatchLobby(
        UUID lobbyId,
        String matchName,
        UUID hostPlayerId,
        String hostDisplayName,
        ColorPreference colorPreference,
        TimeControl timeControl,
        boolean discoverableOnLan,
        String advertisedIp,
        String primaryLanIp,
        int tcpPort,
        LobbyStatus status
) {
    public MatchLobby {
        Objects.requireNonNull(lobbyId, "lobbyId must not be null");
        Objects.requireNonNull(matchName, "matchName must not be null");
        Objects.requireNonNull(hostPlayerId, "hostPlayerId must not be null");
        Objects.requireNonNull(hostDisplayName, "hostDisplayName must not be null");
        Objects.requireNonNull(colorPreference, "colorPreference must not be null");
        timeControl = timeControl != null ? timeControl : TimeControl.noClock();
        Objects.requireNonNull(advertisedIp, "advertisedIp must not be null");
        Objects.requireNonNull(status, "status must not be null");
    }

    public String timeControlLabel() {
        return timeControl.label();
    }

    public MatchLobby withStatus(LobbyStatus newStatus) {
        return new MatchLobby(
                lobbyId, matchName, hostPlayerId, hostDisplayName, colorPreference,
                timeControl, discoverableOnLan, advertisedIp, primaryLanIp, tcpPort, newStatus
        );
    }
}
