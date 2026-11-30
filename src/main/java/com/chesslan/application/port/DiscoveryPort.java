package com.chesslan.application.port;

import com.chesslan.domain.model.DiscoveredLobby;
import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.TimeControl;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * UDP LAN discovery port for advertising and discovering open lobbies.
 */
public interface DiscoveryPort {

    void startAdvertising(LobbyAdvertisement advertisement);

    void stopAdvertising();

    void startListening(Consumer<List<DiscoveredLobby>> onLobbiesUpdated);

    void stopListening();

    record LobbyAdvertisement(
            UUID lobbyId,
            String matchName,
            String hostName,
            ColorPreference hostColorPreference,
            TimeControl timeControl,
            String advertisedIp,
            String broadcastIp,
            int tcpPort,
            boolean broadcastToAllAdapters
    ) {
    }
}
