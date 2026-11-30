package com.chesslan.application.usecase;

import com.chesslan.application.port.DiscoveryPort;
import com.chesslan.application.port.MatchClientTransportPort;
import com.chesslan.application.port.MatchClientTransportPort.ClientEventListener;
import com.chesslan.application.port.TransportSignals.*;
import com.chesslan.domain.model.DiscoveredLobby;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.PlayerProfile;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Orchestrates LAN lobby discovery and manual IP:Port TCP joining (compatible with Radmin VPN and similar).
 */
public final class JoinMatchUseCase {

    private static final String APP_VERSION = "0.1.0";

    private final MatchClientTransportPort clientTransport;
    private final DiscoveryPort discoveryPort;
    private volatile ClientEventListener activeSessionDelegate;

    public JoinMatchUseCase(MatchClientTransportPort clientTransport, DiscoveryPort discoveryPort) {
        this.clientTransport = Objects.requireNonNull(clientTransport);
        this.discoveryPort = Objects.requireNonNull(discoveryPort);
    }

    public void startDiscovery(Consumer<List<DiscoveredLobby>> onLobbiesUpdated) {
        discoveryPort.startListening(onLobbiesUpdated);
    }

    public void stopDiscovery() {
        discoveryPort.stopListening();
    }

    public void attachSessionDelegate(ClientEventListener delegate) {
        this.activeSessionDelegate = delegate;
    }

    public void joinMatch(
            String hostIp,
            int port,
            PlayerProfile localProfile,
            Consumer<PairedMatchContext> onJoined,
            Consumer<String> onError
    ) {
        Objects.requireNonNull(localProfile, "localProfile must not be null");
        if (hostIp == null || hostIp.isBlank()) {
            onError.accept("Informe o endereço IP do anfitrião.");
            return;
        }
        if (port < 1024 || port > 65535) {
            onError.accept("A porta deve estar entre 1024 e 65535.");
            return;
        }

        this.activeSessionDelegate = null;
        ClientHello hello = new ClientHello(localProfile.playerId(), localProfile.displayName(), APP_VERSION);

        clientTransport.connect(hostIp.trim(), port, hello, new ClientEventListener() {
            @Override
            public void onWelcome(WelcomePacket welcome) {
                discoveryPort.stopListening();
                PieceColor localColor = welcome.whitePlayer().playerId().equals(localProfile.playerId())
                        ? PieceColor.WHITE
                        : PieceColor.BLACK;
                onJoined.accept(new PairedMatchContext(
                        welcome.matchId(),
                        welcome.matchName(),
                        false,
                        localColor,
                        welcome.whitePlayer(),
                        welcome.blackPlayer(),
                        welcome.initialFen(),
                        welcome.timeControl()
                ));
            }

            @Override
            public void onJoinRejected(JoinRejectedPacket rejected) {
                onError.accept(rejected.reason());
            }

            @Override
            public void onMoveAccepted(MoveAcceptedPacket accepted) {
                ClientEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onMoveAccepted(accepted);
                }
            }

            @Override
            public void onClockSync(ClockSyncPacket clockSync) {
                ClientEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onClockSync(clockSync);
                }
            }

            @Override
            public void onMoveRejected(MoveRejectedPacket rejected) {
                ClientEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onMoveRejected(rejected);
                }
            }

            @Override
            public void onDrawOffer(DrawOfferPacket offer) {
                ClientEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onDrawOffer(offer);
                }
            }

            @Override
            public void onDrawResponse(DrawResponsePacket response) {
                ClientEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onDrawResponse(response);
                }
            }

            @Override
            public void onGameEnded(GameEndedPacket ended) {
                ClientEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onGameEnded(ended);
                }
            }

            @Override
            public void onConnectionFailed(String message) {
                onError.accept(message);
            }

            @Override
            public void onDisconnected(String reason) {
                ClientEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onDisconnected(reason);
                }
            }
        });
    }

    public void disconnect() {
        discoveryPort.stopListening();
        clientTransport.disconnect();
        activeSessionDelegate = null;
    }
}
