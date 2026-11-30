package com.chesslan.infrastructure.network.tcp;

import com.chesslan.application.port.DiscoveryPort;
import com.chesslan.application.port.NetworkInterfacePort;
import com.chesslan.application.usecase.HostMatchUseCase;
import com.chesslan.application.usecase.JoinMatchUseCase;
import com.chesslan.application.usecase.PairedMatchContext;
import com.chesslan.domain.model.DomainEnums.AdapterKind;
import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.DomainEnums.ThemeMode;
import com.chesslan.domain.model.MatchConfig;
import com.chesslan.domain.model.MatchLobby;
import com.chesslan.domain.model.NetworkAdapterInfo;
import com.chesslan.domain.model.PlayerProfile;
import com.chesslan.domain.model.TimeControl;
import com.chesslan.infrastructure.chess.ChessLibEngineAdapter;
import com.chesslan.infrastructure.network.protocol.JsonFrameCodec;
import com.chesslan.infrastructure.network.protocol.MessageEnvelope;
import com.chesslan.infrastructure.network.protocol.MessageType;
import com.chesslan.infrastructure.network.protocol.ProtocolPayloads.HelloPayload;
import com.chesslan.infrastructure.network.protocol.ProtocolPayloads.JoinRejectedPayload;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.net.Socket;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class TcpHandshakeIntegrationTest {

    private TcpHostServer hostServer;
    private TcpClientConnection client1;
    private TcpClientConnection client2;

    @AfterEach
    void tearDown() {
        if (client1 != null) client1.disconnect();
        if (client2 != null) client2.disconnect();
        if (hostServer != null) hostServer.stop();
    }

    @Test
    void pairsTwoPlayersWithRandomColorAndRejectsThirdClient() throws Exception {
        hostServer = new TcpHostServer(2_000, 10_000);
        client1 = new TcpClientConnection(2_000, 10_000);
        client2 = new TcpClientConnection(2_000, 10_000);

        DiscoveryPort discoveryMock = Mockito.mock(DiscoveryPort.class);
        NetworkAdapterInfo adapter = new NetworkAdapterInfo("lo", "Local", "127.0.0.1", "127.255.255.255", AdapterKind.OTHER);
        NetworkInterfacePort nifPort = () -> List.of(adapter);

        HostMatchUseCase hostUseCase = new HostMatchUseCase(hostServer, discoveryMock, nifPort, new ChessLibEngineAdapter());
        JoinMatchUseCase joinUseCase1 = new JoinMatchUseCase(client1, discoveryMock);
        JoinMatchUseCase joinUseCase2 = new JoinMatchUseCase(client2, discoveryMock);

        CountDownLatch pairedLatch = new CountDownLatch(2);
        AtomicReference<PairedMatchContext> hostCtx = new AtomicReference<>();
        AtomicReference<PairedMatchContext> clientCtx = new AtomicReference<>();

        UUID hostId = UUID.randomUUID();
        TimeControl blitz = TimeControl.blitz(3, 2);
        MatchConfig highPortConfig = new MatchConfig("Sala Loopback", "Anfitrião", ColorPreference.RANDOM, blitz, false, adapter, 46555);
        MatchLobby lobby = hostUseCase.createLobby(hostId, highPortConfig, ctx -> {
            hostCtx.set(ctx);
            pairedLatch.countDown();
        });

        PlayerProfile p1 = new PlayerProfile(UUID.randomUUID(), "Convidado1", ThemeMode.DARK, true, null, Instant.now());
        joinUseCase1.joinMatch("127.0.0.1", lobby.tcpPort(), p1, ctx -> {
            clientCtx.set(ctx);
            pairedLatch.countDown();
        }, err -> fail("Unexpected join failure: " + err));

        assertTrue(pairedLatch.await(5, TimeUnit.SECONDS));
        assertNotNull(hostCtx.get());
        assertNotNull(clientCtx.get());
        assertEquals(hostCtx.get().matchId(), clientCtx.get().matchId());
        assertEquals(blitz, hostCtx.get().timeControl());
        assertEquals(blitz, clientCtx.get().timeControl());
        assertEquals(hostCtx.get().localColor().opposite(), clientCtx.get().localColor());

        // 3rd client must be rejected with ROOM_FULL
        CountDownLatch rejectedLatch = new CountDownLatch(1);
        AtomicReference<String> rejectedMessage = new AtomicReference<>();
        PlayerProfile p2 = new PlayerProfile(UUID.randomUUID(), "Intruso", ThemeMode.DARK, true, null, Instant.now());
        joinUseCase2.joinMatch("127.0.0.1", lobby.tcpPort(), p2,
                ctx -> fail("3rd client should not join"),
                err -> {
                    rejectedMessage.set(err);
                    rejectedLatch.countDown();
                });

        assertTrue(rejectedLatch.await(5, TimeUnit.SECONDS));
        assertNotNull(rejectedMessage.get());
        assertTrue(rejectedMessage.get().toLowerCase().contains("dois jogadores")
                || rejectedMessage.get().toLowerCase().contains("andamento"));
    }

    @Test
    void reportsClearErrorOnUnreachablePort() throws Exception {
        client1 = new TcpClientConnection();
        JoinMatchUseCase joinUseCase = new JoinMatchUseCase(client1, Mockito.mock(DiscoveryPort.class));
        PlayerProfile p1 = new PlayerProfile(UUID.randomUUID(), "Jogador", ThemeMode.DARK, true, null, Instant.now());

        CountDownLatch errLatch = new CountDownLatch(1);
        AtomicReference<String> errRef = new AtomicReference<>();
        joinUseCase.joinMatch("127.0.0.1", 49999, p1,
                ctx -> fail("Should fail"),
                err -> {
                    errRef.set(err);
                    errLatch.countDown();
                });

        assertTrue(errLatch.await(5, TimeUnit.SECONDS));
        assertNotNull(errRef.get());
    }

    @Test
    void rejectsProtocolVersion1HelloWithProtocolMismatch() throws Exception {
        hostServer = new TcpHostServer(2_000, 10_000);
        DiscoveryPort discoveryMock = Mockito.mock(DiscoveryPort.class);
        NetworkAdapterInfo adapter = new NetworkAdapterInfo("lo", "Local", "127.0.0.1", "127.255.255.255", AdapterKind.OTHER);
        HostMatchUseCase hostUseCase = new HostMatchUseCase(hostServer, discoveryMock, () -> List.of(adapter), new ChessLibEngineAdapter());

        MatchConfig config = new MatchConfig("Sala v2", "Host", ColorPreference.WHITE, TimeControl.rapid(10, 0), false, adapter, 46556);
        MatchLobby lobby = hostUseCase.createLobby(UUID.randomUUID(), config, ctx -> fail("v1 client should be rejected"));

        JsonFrameCodec codec = new JsonFrameCodec();
        JsonNode payload = new ObjectMapper().valueToTree(new HelloPayload(UUID.randomUUID(), "LegacyV1", "0.1.0"));
        MessageEnvelope v1Hello = new MessageEnvelope(1, MessageType.HELLO, UUID.randomUUID(), Instant.now(), payload);

        try (Socket socket = new Socket("127.0.0.1", lobby.tcpPort())) {
            codec.writeFrame(socket.getOutputStream(), v1Hello);
            MessageEnvelope reply = codec.readFrame(socket.getInputStream());
            assertNotNull(reply);
            assertEquals(MessageType.JOIN_REJECTED, reply.type());
            JoinRejectedPayload rejected = codec.unwrap(reply, JoinRejectedPayload.class);
            assertEquals("PROTOCOL_MISMATCH", rejected.code());
        }
    }
}
