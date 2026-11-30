package com.chesslan.infrastructure.network.discovery;

import com.chesslan.application.port.DiscoveryPort;
import com.chesslan.application.port.NetworkInterfacePort;
import com.chesslan.domain.model.DiscoveredLobby;
import com.chesslan.domain.model.NetworkAdapterInfo;
import com.chesslan.infrastructure.network.protocol.JsonFrameCodec;
import com.chesslan.infrastructure.network.protocol.MessageEnvelope;
import com.chesslan.infrastructure.network.protocol.MessageType;
import com.chesslan.infrastructure.network.protocol.ProtocolPayloads.LobbyBeaconPayload;
import com.chesslan.infrastructure.network.protocol.ProtocolPayloads.WireTimeControl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * UDP LAN discovery service (port 44556): broadcasts waiting lobbies every 2s
 * and listens for LAN beacons with 6s stale-lobby expiration.
 */
public final class UdpDiscoveryService implements DiscoveryPort {

    private static final Logger log = LoggerFactory.getLogger(UdpDiscoveryService.class);
    public static final int DISCOVERY_UDP_PORT = 44556;
    private static final long BROADCAST_INTERVAL_MS = 2_000L;
    private static final long LOBBY_EXPIRATION_MS = 6_000L;
    private static final int MAX_BEACON_BYTES = 1024;

    private final NetworkInterfacePort networkInterfacePort;
    private final JsonFrameCodec codec = new JsonFrameCodec();

    private ScheduledExecutorService advertiseExecutor;
    private DatagramSocket advertiseSocket;

    private ScheduledExecutorService listenExecutor;
    private DatagramSocket listenSocket;
    private final Map<UUID, DiscoveredLobby> discoveredLobbies = new ConcurrentHashMap<>();

    public UdpDiscoveryService(NetworkInterfacePort networkInterfacePort) {
        this.networkInterfacePort = Objects.requireNonNull(networkInterfacePort, "networkInterfacePort must not be null");
    }

    @Override
    public void startAdvertising(LobbyAdvertisement adv) {
        stopAdvertising();
        try {
            DatagramSocket socket = new DatagramSocket();
            socket.setBroadcast(true);
            this.advertiseSocket = socket;

            LobbyBeaconPayload payload = new LobbyBeaconPayload(
                    MessageEnvelope.CURRENT_PROTOCOL_VERSION,
                    MessageType.LOBBY_BEACON,
                    adv.lobbyId(),
                    adv.matchName(),
                    adv.hostName(),
                    adv.hostColorPreference(),
                    WireTimeControl.fromDomain(adv.timeControl()),
                    adv.advertisedIp(),
                    adv.tcpPort()
            );
            byte[] bytes = codec.serializeBeacon(payload);
            if (bytes.length > MAX_BEACON_BYTES) {
                log.warn("Lobby beacon exceeds {} bytes ({}), skipping broadcast", MAX_BEACON_BYTES, bytes.length);
                return;
            }

            Set<String> targets = new LinkedHashSet<>();
            if (adv.broadcastIp() != null && !adv.broadcastIp().isBlank()) {
                targets.add(adv.broadcastIp());
            }
            if (adv.broadcastToAllAdapters()) {
                for (NetworkAdapterInfo adapter : networkInterfacePort.listActiveIpv4Adapters()) {
                    if (adapter.broadcastAddress() != null) {
                        targets.add(adapter.broadcastAddress());
                    }
                }
            }
            targets.add("255.255.255.255");

            this.advertiseExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "chesslan-udp-advertise");
                t.setDaemon(true);
                return t;
            });
            this.advertiseExecutor.scheduleAtFixedRate(() -> {
                for (String target : targets) {
                    try {
                        InetAddress addr = InetAddress.getByName(target);
                        DatagramPacket packet = new DatagramPacket(bytes, bytes.length, addr, DISCOVERY_UDP_PORT);
                        socket.send(packet);
                    } catch (IOException ignored) {
                        // Broadcast on restricted interfaces can fail silently; manual IP:Port remains available
                    }
                }
            }, 0, BROADCAST_INTERVAL_MS, TimeUnit.MILLISECONDS);
        } catch (IOException e) {
            log.warn("Unable to start UDP discovery broadcaster: {}", e.getMessage());
        }
    }

    @Override
    public void stopAdvertising() {
        if (advertiseExecutor != null) {
            advertiseExecutor.shutdownNow();
            advertiseExecutor = null;
        }
        if (advertiseSocket != null) {
            advertiseSocket.close();
            advertiseSocket = null;
        }
    }

    @Override
    public void startListening(Consumer<List<DiscoveredLobby>> onLobbiesUpdated) {
        stopListening();
        discoveredLobbies.clear();
        try {
            DatagramSocket socket = new DatagramSocket(null);
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(DISCOVERY_UDP_PORT));
            socket.setSoTimeout(1_000);
            this.listenSocket = socket;

            this.listenExecutor = Executors.newScheduledThreadPool(2, r -> {
                Thread t = new Thread(r, "chesslan-udp-listen");
                t.setDaemon(true);
                return t;
            });

            this.listenExecutor.submit(() -> receiveLoop(socket, onLobbiesUpdated));
            this.listenExecutor.scheduleAtFixedRate(
                    () -> pruneExpired(onLobbiesUpdated),
                    2, 2, TimeUnit.SECONDS
            );
        } catch (IOException e) {
            log.warn("Unable to bind UDP discovery listener on port {}: {}", DISCOVERY_UDP_PORT, e.getMessage());
        }
    }

    private void receiveLoop(DatagramSocket socket, Consumer<List<DiscoveredLobby>> onLobbiesUpdated) {
        byte[] buffer = new byte[MAX_BEACON_BYTES];
        while (!socket.isClosed()) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                LobbyBeaconPayload beacon = codec.deserializeBeacon(packet.getData(), packet.getLength());
                if (beacon == null
                        || beacon.protocolVersion() != MessageEnvelope.CURRENT_PROTOCOL_VERSION
                        || beacon.type() != MessageType.LOBBY_BEACON
                        || beacon.lobbyId() == null) {
                    continue;
                }
                String resolvedIp = (beacon.advertisedIp() != null && !beacon.advertisedIp().isBlank())
                        ? beacon.advertisedIp()
                        : packet.getAddress().getHostAddress();
                DiscoveredLobby lobby = new DiscoveredLobby(
                        beacon.lobbyId(),
                        beacon.matchName(),
                        beacon.hostName(),
                        beacon.hostColorPreference(),
                        beacon.timeControl() != null ? beacon.timeControl().toDomain() : null,
                        resolvedIp,
                        beacon.tcpPort(),
                        Instant.now()
                );
                discoveredLobbies.put(lobby.lobbyId(), lobby);
                publishSorted(onLobbiesUpdated);
            } catch (SocketTimeoutException ignored) {
                // Normal poll wakeup
            } catch (IOException e) {
                if (!socket.isClosed()) {
                    log.debug("UDP discovery receive error: {}", e.getMessage());
                }
                break;
            }
        }
    }

    private void pruneExpired(Consumer<List<DiscoveredLobby>> onLobbiesUpdated) {
        Instant cutoff = Instant.now().minusMillis(LOBBY_EXPIRATION_MS);
        boolean removed = discoveredLobbies.values().removeIf(lobby -> lobby.lastSeenAt().isBefore(cutoff));
        if (removed) {
            publishSorted(onLobbiesUpdated);
        }
    }

    private void publishSorted(Consumer<List<DiscoveredLobby>> onLobbiesUpdated) {
        List<DiscoveredLobby> sorted = new ArrayList<>(discoveredLobbies.values());
        sorted.sort(Comparator.comparing(DiscoveredLobby::matchName, String.CASE_INSENSITIVE_ORDER));
        onLobbiesUpdated.accept(List.copyOf(sorted));
    }

    @Override
    public void stopListening() {
        if (listenExecutor != null) {
            listenExecutor.shutdownNow();
            listenExecutor = null;
        }
        if (listenSocket != null) {
            listenSocket.close();
            listenSocket = null;
        }
        discoveredLobbies.clear();
    }
}
