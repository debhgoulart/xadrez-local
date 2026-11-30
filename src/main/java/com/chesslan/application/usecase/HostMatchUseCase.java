package com.chesslan.application.usecase;

import com.chesslan.application.port.DiscoveryPort;
import com.chesslan.application.port.DiscoveryPort.LobbyAdvertisement;
import com.chesslan.application.port.MatchHostTransportPort;
import com.chesslan.application.port.MatchHostTransportPort.HostEventListener;
import com.chesslan.application.port.NetworkInterfacePort;
import com.chesslan.application.port.TransportSignals.*;
import com.chesslan.domain.model.DomainEnums.AdapterKind;
import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.DomainEnums.LobbyStatus;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.MatchConfig;
import com.chesslan.domain.model.MatchLobby;
import com.chesslan.domain.model.NetworkAdapterInfo;
import com.chesslan.domain.model.ParticipantInfo;
import com.chesslan.domain.rules.ChessEnginePort;

import java.security.SecureRandom;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Orchestrates hosting a LAN/VPN match lobby, advertising via UDP, and pairing the opponent.
 */
public final class HostMatchUseCase {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final MatchHostTransportPort hostTransport;
    private final DiscoveryPort discoveryPort;
    private final NetworkInterfacePort networkInterfacePort;
    private final ChessEnginePort chessEngine;

    private volatile MatchLobby activeLobby;
    private volatile HostEventListener activeSessionDelegate;

    public HostMatchUseCase(
            MatchHostTransportPort hostTransport,
            DiscoveryPort discoveryPort,
            NetworkInterfacePort networkInterfacePort,
            ChessEnginePort chessEngine
    ) {
        this.hostTransport = Objects.requireNonNull(hostTransport);
        this.discoveryPort = Objects.requireNonNull(discoveryPort);
        this.networkInterfacePort = Objects.requireNonNull(networkInterfacePort);
        this.chessEngine = Objects.requireNonNull(chessEngine);
    }

    public List<NetworkAdapterInfo> listAvailableAdapters() {
        return networkInterfacePort.listActiveIpv4Adapters();
    }

    public void attachSessionDelegate(HostEventListener delegate) {
        this.activeSessionDelegate = delegate;
    }

    public MatchLobby createLobby(
            UUID hostPlayerId,
            MatchConfig config,
            Consumer<PairedMatchContext> onOpponentJoined
    ) {
        Objects.requireNonNull(hostPlayerId, "hostPlayerId must not be null");
        Objects.requireNonNull(config, "config must not be null");
        Objects.requireNonNull(onOpponentJoined, "onOpponentJoined must not be null");

        cancelLobby();
        this.activeSessionDelegate = null;

        UUID lobbyId = UUID.randomUUID();
        AtomicBoolean paired = new AtomicBoolean(false);

        int boundPort = hostTransport.startServer(config.preferredTcpPort(), new HostEventListener() {
            @Override
            public Object onClientHello(ClientHello hello) {
                if (!paired.compareAndSet(false, true)) {
                    return new JoinRejectedPacket("ROOM_FULL", "A partida já está em andamento.");
                }
                discoveryPort.stopAdvertising();
                if (activeLobby != null) {
                    activeLobby = activeLobby.withStatus(LobbyStatus.IN_PROGRESS);
                }
                PieceColor hostColor = resolveHostColor(config.colorPreference());
                ParticipantInfo hostParticipant = new ParticipantInfo(hostPlayerId, config.hostDisplayName());
                ParticipantInfo clientParticipant = new ParticipantInfo(hello.playerId(), hello.displayName());

                ParticipantInfo white = hostColor == PieceColor.WHITE ? hostParticipant : clientParticipant;
                ParticipantInfo black = hostColor == PieceColor.BLACK ? hostParticipant : clientParticipant;
                String initialFen = chessEngine.createInitialState().fen();

                WelcomePacket welcome = new WelcomePacket(
                        lobbyId,
                        config.matchName(),
                        white,
                        black,
                        initialFen,
                        config.timeControl()
                );

                onOpponentJoined.accept(new PairedMatchContext(
                        lobbyId,
                        config.matchName(),
                        true,
                        hostColor,
                        white,
                        black,
                        initialFen,
                        config.timeControl()
                ));
                return welcome;
            }

            @Override
            public void onMoveRequest(MoveRequestPacket request) {
                HostEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onMoveRequest(request);
                }
            }

            @Override
            public void onDrawOffer(DrawOfferPacket offer) {
                HostEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onDrawOffer(offer);
                }
            }

            @Override
            public void onDrawResponse(DrawResponsePacket response) {
                HostEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onDrawResponse(response);
                }
            }

            @Override
            public void onResign(ResignPacket resign) {
                HostEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onResign(resign);
                }
            }

            @Override
            public void onClientDisconnected(String reason) {
                HostEventListener delegate = activeSessionDelegate;
                if (delegate != null) {
                    delegate.onClientDisconnected(reason);
                }
            }
        });

        String primaryLanIp = detectPrimaryLanIp(config.selectedAdapter());
        MatchLobby lobby = new MatchLobby(
                lobbyId,
                config.matchName(),
                hostPlayerId,
                config.hostDisplayName(),
                config.colorPreference(),
                config.timeControl(),
                config.discoverableOnLan(),
                config.selectedAdapter().ipv4Address(),
                primaryLanIp,
                boundPort,
                LobbyStatus.WAITING_FOR_PLAYER
        );
        this.activeLobby = lobby;

        if (config.discoverableOnLan()) {
            discoveryPort.startAdvertising(new LobbyAdvertisement(
                    lobbyId,
                    config.matchName(),
                    config.hostDisplayName(),
                    config.colorPreference(),
                    config.timeControl(),
                    config.selectedAdapter().ipv4Address(),
                    config.selectedAdapter().broadcastAddress(),
                    boundPort,
                    true
            ));
        }

        return lobby;
    }

    public void cancelLobby() {
        discoveryPort.stopAdvertising();
        hostTransport.stop();
        if (activeLobby != null) {
            activeLobby = activeLobby.withStatus(LobbyStatus.CLOSED);
            activeLobby = null;
        }
        activeSessionDelegate = null;
    }

    private String detectPrimaryLanIp(NetworkAdapterInfo selected) {
        return networkInterfacePort.listActiveIpv4Adapters().stream()
                .filter(a -> a.adapterKind() == AdapterKind.PHYSICAL_LAN)
                .map(NetworkAdapterInfo::ipv4Address)
                .findFirst()
                .orElse(selected.ipv4Address());
    }

    private static PieceColor resolveHostColor(ColorPreference preference) {
        return switch (preference) {
            case WHITE -> PieceColor.WHITE;
            case BLACK -> PieceColor.BLACK;
            case RANDOM -> RANDOM.nextBoolean() ? PieceColor.WHITE : PieceColor.BLACK;
        };
    }
}
