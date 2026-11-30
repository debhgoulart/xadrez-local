package com.chesslan.infrastructure.network.tcp;

import com.chesslan.application.port.DiscoveryPort;
import com.chesslan.application.port.NetworkInterfacePort;
import com.chesslan.application.usecase.ActiveMatchUseCase;
import com.chesslan.application.usecase.ActiveMatchUseCase.SessionUiObserver;
import com.chesslan.application.usecase.HistoryUseCase;
import com.chesslan.application.usecase.HostMatchUseCase;
import com.chesslan.application.usecase.JoinMatchUseCase;
import com.chesslan.application.usecase.PairedMatchContext;
import com.chesslan.domain.model.ChessClock.ClockSnapshot;
import com.chesslan.domain.model.DomainEnums.AdapterKind;
import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.TerminationReason;
import com.chesslan.domain.model.DomainEnums.ThemeMode;
import com.chesslan.domain.model.GameOutcome;
import com.chesslan.domain.model.GameSession;
import com.chesslan.domain.model.MatchConfig;
import com.chesslan.domain.model.MatchLobby;
import com.chesslan.domain.model.NetworkAdapterInfo;
import com.chesslan.domain.model.PlayerProfile;
import com.chesslan.domain.model.TimeControl;
import com.chesslan.infrastructure.chess.ChessLibEngineAdapter;
import com.chesslan.infrastructure.persistence.SqliteConnectionFactory;
import com.chesslan.infrastructure.persistence.SqliteMatchRepository;
import com.chesslan.infrastructure.persistence.SqliteSchemaMigrator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class TcpMatchSyncIntegrationTest {

    private ActiveMatchUseCase hostActive;
    private ActiveMatchUseCase clientActive;

    @AfterEach
    void tearDown() {
        if (clientActive != null) clientActive.closeSession();
        if (hostActive != null) hostActive.closeSession();
    }

    @Test
    void playsFullFoolsMateOverTcpAndPersistsIdempotentlyOnBothPeers(@TempDir Path tempDir) throws Exception {
        var hostDb = createRepo(tempDir.resolve("host.db"));
        var clientDb = createRepo(tempDir.resolve("client.db"));
        var engine = new ChessLibEngineAdapter();

        var hostServer = new TcpHostServer(2_000, 10_000);
        var clientConn = new TcpClientConnection(2_000, 10_000);
        var discovery = Mockito.mock(DiscoveryPort.class);
        var adapter = new NetworkAdapterInfo("lo", "Loopback", "127.0.0.1", "127.255.255.255", AdapterKind.OTHER);
        NetworkInterfacePort nifPort = () -> List.of(adapter);

        var hostMatch = new HostMatchUseCase(hostServer, discovery, nifPort, engine);
        var joinMatch = new JoinMatchUseCase(clientConn, discovery);
        hostActive = new ActiveMatchUseCase(engine, hostMatch, hostServer, joinMatch, clientConn, new HistoryUseCase(hostDb));
        clientActive = new ActiveMatchUseCase(engine, hostMatch, hostServer, joinMatch, clientConn, new HistoryUseCase(clientDb));

        CountDownLatch pairedLatch = new CountDownLatch(2);
        CountDownLatch endLatch = new CountDownLatch(2);
        AtomicInteger expectedMoveUpdates = new AtomicInteger(0);
        AtomicReference<CountDownLatch> moveStepLatch = new AtomicReference<>(new CountDownLatch(2));
        AtomicReference<GameOutcome> hostEndOutcome = new AtomicReference<>();
        AtomicReference<GameOutcome> clientEndOutcome = new AtomicReference<>();

        SessionUiObserver hostObs = createObserver(moveStepLatch, endLatch, hostEndOutcome, expectedMoveUpdates);
        SessionUiObserver clientObs = createObserver(moveStepLatch, endLatch, clientEndOutcome, expectedMoveUpdates);

        MatchConfig cfg = new MatchConfig("Mate Loopback", "HostW", ColorPreference.WHITE, TimeControl.noClock(), false, adapter, 46661);
        MatchLobby lobby = hostMatch.createLobby(UUID.randomUUID(), cfg, ctx -> {
            hostActive.startSession(ctx, hostObs);
            pairedLatch.countDown();
        });

        PlayerProfile clientProfile = new PlayerProfile(UUID.randomUUID(), "ClientB", ThemeMode.DARK, true, null, Instant.now());
        joinMatch.joinMatch("127.0.0.1", lobby.tcpPort(), clientProfile, ctx -> {
            clientActive.startSession(ctx, clientObs);
            pairedLatch.countDown();
        }, err -> fail("Join failed: " + err));

        assertTrue(pairedLatch.await(5, TimeUnit.SECONDS));

        // 4-ply Fool's Mate: f3, e5, g4, Qh4# with < 300ms latency assertion per move (SC-003)
        playAndMeasure(hostActive, "f2", "f3", moveStepLatch);
        playAndMeasure(clientActive, "e7", "e5", moveStepLatch);
        playAndMeasure(hostActive, "g2", "g4", moveStepLatch);
        playAndMeasure(clientActive, "d8", "h4", moveStepLatch);

        assertTrue(endLatch.await(5, TimeUnit.SECONDS));
        assertEquals(GameResult.BLACK_WIN, hostEndOutcome.get().result());
        assertEquals(TerminationReason.CHECKMATE, hostEndOutcome.get().terminationReason());
        assertEquals(hostEndOutcome.get(), clientEndOutcome.get());

        // Both peers saved independently
        var hostMatches = hostDb.findAllOrderedByDateDesc();
        var clientMatches = clientDb.findAllOrderedByDateDesc();
        assertEquals(1, hostMatches.size());
        assertEquals(1, clientMatches.size());
        assertEquals(hostMatches.getFirst().matchId(), clientMatches.getFirst().matchId());
        assertEquals(PieceColor.WHITE, hostMatches.getFirst().localPlayerColor());
        assertEquals(PieceColor.BLACK, clientMatches.getFirst().localPlayerColor());
        assertEquals(4, hostDb.findById(hostMatches.getFirst().matchId()).orElseThrow().moves().size());
    }

    @Test
    void handlesMutualDrawOfferAndDisconnectTimeoutWithLocalPersistence(@TempDir Path tempDir) throws Exception {
        var hostDb = createRepo(tempDir.resolve("host2.db"));
        var clientDb = createRepo(tempDir.resolve("client2.db"));
        var engine = new ChessLibEngineAdapter();

        // Short heartbeat (300ms ping, 900ms timeout) to test disconnect cleanly
        var hostServer = new TcpHostServer(300, 900);
        var clientConn = new TcpClientConnection(300, 900);
        var discovery = Mockito.mock(DiscoveryPort.class);
        var adapter = new NetworkAdapterInfo("lo", "Loopback", "127.0.0.1", "127.255.255.255", AdapterKind.OTHER);
        NetworkInterfacePort nifPort = () -> List.of(adapter);

        var hostMatch = new HostMatchUseCase(hostServer, discovery, nifPort, engine);
        var joinMatch = new JoinMatchUseCase(clientConn, discovery);
        hostActive = new ActiveMatchUseCase(engine, hostMatch, hostServer, joinMatch, clientConn, new HistoryUseCase(hostDb));
        clientActive = new ActiveMatchUseCase(engine, hostMatch, hostServer, joinMatch, clientConn, new HistoryUseCase(clientDb));

        CountDownLatch pairedLatch = new CountDownLatch(2);
        CountDownLatch drawOfferReceivedLatch = new CountDownLatch(1);
        CountDownLatch hostDisconnectEndLatch = new CountDownLatch(1);
        AtomicReference<CountDownLatch> moveStepLatch = new AtomicReference<>(new CountDownLatch(2));
        AtomicReference<GameOutcome> hostOutcome = new AtomicReference<>();

        SessionUiObserver hostObs = new SessionUiObserver() {
            @Override public void onStateUpdated(GameSession session) {
                if (session.moveCount() > 0) moveStepLatch.get().countDown();
            }
            @Override public void onMoveRejected(String reason) { fail(reason); }
            @Override public void onDrawOfferReceived(PieceColor offeredBy) { drawOfferReceivedLatch.countDown(); }
            @Override public void onDrawDeclined() {}
            @Override public void onMatchEnded(GameSession session, GameOutcome outcome, String banner) {
                hostOutcome.set(outcome);
                hostDisconnectEndLatch.countDown();
            }
            @Override public void onConnectionStatusChanged(boolean connected, String msg) {}
        };
        SessionUiObserver clientObs = createObserver(moveStepLatch, new CountDownLatch(1), new AtomicReference<>(), new AtomicInteger());

        MatchConfig cfg = new MatchConfig("Timeout Test", "HostW", ColorPreference.WHITE, TimeControl.noClock(), false, adapter, 46662);
        MatchLobby lobby = hostMatch.createLobby(UUID.randomUUID(), cfg, ctx -> {
            hostActive.startSession(ctx, hostObs);
            pairedLatch.countDown();
        });

        PlayerProfile clientProfile = new PlayerProfile(UUID.randomUUID(), "ClientB", ThemeMode.DARK, true, null, Instant.now());
        joinMatch.joinMatch("127.0.0.1", lobby.tcpPort(), clientProfile, ctx -> {
            clientActive.startSession(ctx, clientObs);
            pairedLatch.countDown();
        }, err -> fail("Join failed: " + err));

        assertTrue(pairedLatch.await(5, TimeUnit.SECONDS));

        // Play 1 move, client offers draw, host declines
        playAndMeasure(hostActive, "e2", "e4", moveStepLatch);
        clientActive.offerDraw();
        assertTrue(drawOfferReceivedLatch.await(3, TimeUnit.SECONDS));
        hostActive.respondToDrawOffer(false);

        // Abruptly drop client socket -> host must detect disconnect and save local history (>= 1 move)
        clientConn.disconnect();
        assertTrue(hostDisconnectEndLatch.await(5, TimeUnit.SECONDS));
        assertEquals(TerminationReason.DISCONNECT_TIMEOUT, hostOutcome.get().terminationReason());
        assertEquals(1, hostDb.findAllOrderedByDateDesc().size());
    }

    @Test
    void synchronizesClocksAndIncrementAndDetectsAuthoritativeTimeoutOverLoopback(@TempDir Path tempDir) throws Exception {
        var hostDb = createRepo(tempDir.resolve("host3.db"));
        var clientDb = createRepo(tempDir.resolve("client3.db"));
        var engine = new ChessLibEngineAdapter();

        var hostServer = new TcpHostServer(2_000, 10_000);
        var clientConn = new TcpClientConnection(2_000, 10_000);
        var discovery = Mockito.mock(DiscoveryPort.class);
        var adapter = new NetworkAdapterInfo("lo", "Loopback", "127.0.0.1", "127.255.255.255", AdapterKind.OTHER);
        NetworkInterfacePort nifPort = () -> List.of(adapter);

        AtomicLong hostNanos = new AtomicLong(1_000_000_000L);
        var hostMatch = new HostMatchUseCase(hostServer, discovery, nifPort, engine);
        var joinMatch = new JoinMatchUseCase(clientConn, discovery);
        hostActive = new ActiveMatchUseCase(engine, hostMatch, hostServer, joinMatch, clientConn,
                new HistoryUseCase(hostDb), hostNanos::get);
        clientActive = new ActiveMatchUseCase(engine, hostMatch, hostServer, joinMatch, clientConn,
                new HistoryUseCase(clientDb));

        CountDownLatch pairedLatch = new CountDownLatch(2);
        CountDownLatch endLatch = new CountDownLatch(2);
        CountDownLatch afterPly2ClockLatch = new CountDownLatch(1);
        CountDownLatch periodicClockSyncLatch = new CountDownLatch(1);
        AtomicReference<CountDownLatch> moveStepLatch = new AtomicReference<>(new CountDownLatch(2));
        AtomicReference<ClockSnapshot> afterPly2Clock = new AtomicReference<>();
        AtomicReference<GameOutcome> hostEndOutcome = new AtomicReference<>();
        AtomicReference<GameOutcome> clientEndOutcome = new AtomicReference<>();

        SessionUiObserver hostObs = createObserver(moveStepLatch, endLatch, hostEndOutcome, new AtomicInteger());
        SessionUiObserver clientObs = new SessionUiObserver() {
            @Override public void onStateUpdated(GameSession session) {
                if (session.moveCount() > 0) moveStepLatch.get().countDown();
            }
            @Override public void onClockUpdated(ClockSnapshot snapshot) {
                if (snapshot.whiteClockStarted()
                        && snapshot.runningColor() == PieceColor.WHITE) {
                    afterPly2Clock.compareAndSet(null, snapshot);
                    afterPly2ClockLatch.countDown();
                    if (snapshot.whiteRemainingMs() <= 58_000L) {
                        periodicClockSyncLatch.countDown();
                    }
                }
            }
            @Override public void onMoveRejected(String reason) { fail("Unexpected rejection: " + reason); }
            @Override public void onDrawOfferReceived(PieceColor offeredBy) {}
            @Override public void onDrawDeclined() {}
            @Override public void onMatchEnded(GameSession session, GameOutcome outcome, String banner) {
                clientEndOutcome.set(outcome);
                endLatch.countDown();
            }
            @Override public void onConnectionStatusChanged(boolean connected, String msg) {}
        };

        TimeControl bullet1Plus2 = TimeControl.bullet(1, 2);
        MatchConfig cfg = new MatchConfig("Relógio Loopback", "HostW", ColorPreference.WHITE, bullet1Plus2, false, adapter, 46663);
        MatchLobby lobby = hostMatch.createLobby(UUID.randomUUID(), cfg, ctx -> {
            hostActive.startSession(ctx, hostObs);
            pairedLatch.countDown();
        });

        PlayerProfile clientProfile = new PlayerProfile(UUID.randomUUID(), "ClientB", ThemeMode.DARK, true, null, Instant.now());
        joinMatch.joinMatch("127.0.0.1", lobby.tcpPort(), clientProfile, ctx -> {
            clientActive.startSession(ctx, clientObs);
            pairedLatch.countDown();
        }, err -> fail("Join failed: " + err));

        assertTrue(pairedLatch.await(5, TimeUnit.SECONDS));

        // 1. e4: White does not get increment on ply 1, Black clock starts
        playAndMeasure(hostActive, "e2", "e4", moveStepLatch);

        // Client thinks 4s, plays 1...e5 -> Black deducts 4000ms + gets 2000ms increment = 58_000ms
        hostNanos.addAndGet(4_000_000_000L);
        playAndMeasure(clientActive, "e7", "e5", moveStepLatch);

        assertTrue(afterPly2ClockLatch.await(3, TimeUnit.SECONDS), "Clock update after ply 2 did not arrive");
        ClockSnapshot afterPly2 = afterPly2Clock.get();
        assertNotNull(afterPly2);
        assertEquals(60_000L, afterPly2.whiteRemainingMs());
        assertEquals(58_000L, afterPly2.blackRemainingMs());
        assertEquals(PieceColor.WHITE, afterPly2.runningColor());

        // Advance host clock 2s and verify periodic CLOCK_SYNC delivers <= 58_000ms to client
        hostNanos.addAndGet(2_000_000_000L);
        assertTrue(periodicClockSyncLatch.await(3, TimeUnit.SECONDS), "Periodic CLOCK_SYNC did not arrive");

        // Advance host clock past remaining White time -> host 100ms ticker flags TIME_OUT
        hostNanos.addAndGet(60_000_000_000L);
        assertTrue(endLatch.await(5, TimeUnit.SECONDS), "Authoritative host timeout did not conclude match");
        assertEquals(GameResult.BLACK_WIN, hostEndOutcome.get().result());
        assertEquals(TerminationReason.TIME_OUT, hostEndOutcome.get().terminationReason());
        assertEquals(hostEndOutcome.get(), clientEndOutcome.get());

        // Verify TimeControl persisted cleanly
        assertEquals(bullet1Plus2, hostDb.findAllOrderedByDateDesc().getFirst().timeControl());
        assertEquals(bullet1Plus2, clientDb.findAllOrderedByDateDesc().getFirst().timeControl());
    }

    private void playAndMeasure(ActiveMatchUseCase actor, String from, String to, AtomicReference<CountDownLatch> latchRef) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(2);
        latchRef.set(latch);
        long startNs = System.nanoTime();
        actor.submitMove(from, to, null);
        assertTrue(latch.await(5, TimeUnit.SECONDS), "Move " + from + "->" + to + " did not sync in time");
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);
        assertTrue(elapsedMs < 300, "Loopback move sync took " + elapsedMs + "ms (limit < 300ms)");
    }

    private static SqliteMatchRepository createRepo(Path dbPath) {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(dbPath);
        new SqliteSchemaMigrator(factory).migrate();
        return new SqliteMatchRepository(factory);
    }

    private static SessionUiObserver createObserver(
            AtomicReference<CountDownLatch> moveStepLatch,
            CountDownLatch endLatch,
            AtomicReference<GameOutcome> outcomeRef,
            AtomicInteger updates
    ) {
        return new SessionUiObserver() {
            @Override public void onStateUpdated(GameSession session) {
                if (session.moveCount() > 0) {
                    updates.incrementAndGet();
                    moveStepLatch.get().countDown();
                }
            }
            @Override public void onMoveRejected(String reason) { fail("Unexpected rejection: " + reason); }
            @Override public void onDrawOfferReceived(PieceColor offeredBy) {}
            @Override public void onDrawDeclined() {}
            @Override public void onMatchEnded(GameSession session, GameOutcome outcome, String banner) {
                outcomeRef.set(outcome);
                endLatch.countDown();
            }
            @Override public void onConnectionStatusChanged(boolean connected, String msg) {}
        };
    }
}
