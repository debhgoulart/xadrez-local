package com.chesslan.infrastructure.network.tcp;

import com.chesslan.application.port.MatchClientTransportPort;
import com.chesslan.application.port.TransportSignals.*;
import com.chesslan.domain.model.ParticipantInfo;
import com.chesslan.infrastructure.network.protocol.JsonFrameCodec;
import com.chesslan.infrastructure.network.protocol.MessageEnvelope;
import com.chesslan.infrastructure.network.protocol.MessageType;
import com.chesslan.infrastructure.network.protocol.ProtocolException;
import com.chesslan.infrastructure.network.protocol.ProtocolPayloads.*;
import com.chesslan.infrastructure.network.protocol.ProtocolValidator;
import com.chesslan.infrastructure.network.protocol.ProtocolValidator.SenderRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Client-side TCP connection handling handshake, gameplay sync, and heartbeat timeout.
 */
public final class TcpClientConnection implements MatchClientTransportPort {

    private static final Logger log = LoggerFactory.getLogger(TcpClientConnection.class);
    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final int HANDSHAKE_TIMEOUT_MS = 5_000;

    private final JsonFrameCodec codec = new JsonFrameCodec();
    private final ProtocolValidator validator = new ProtocolValidator();
    private final Object sendLock = new Object();
    private final long pingIntervalMs;
    private final long inactivityTimeoutMs;

    private volatile Socket socket;
    private volatile OutputStream out;
    private ClientEventListener listener;
    private HeartbeatMonitor heartbeat;
    private ExecutorService ioExecutor;
    private final AtomicBoolean connected = new AtomicBoolean(false);
    private final AtomicBoolean disconnectNotified = new AtomicBoolean(false);

    public TcpClientConnection() {
        this(HeartbeatMonitor.DEFAULT_PING_INTERVAL_MS, HeartbeatMonitor.DEFAULT_INACTIVITY_TIMEOUT_MS);
    }

    public TcpClientConnection(long pingIntervalMs, long inactivityTimeoutMs) {
        this.pingIntervalMs = pingIntervalMs;
        this.inactivityTimeoutMs = inactivityTimeoutMs;
    }

    @Override
    public void connect(String hostIp, int port, ClientHello hello, ClientEventListener listener) {
        disconnect();
        this.listener = Objects.requireNonNull(listener, "listener must not be null");
        this.disconnectNotified.set(false);
        this.ioExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "chesslan-tcp-client");
            t.setDaemon(true);
            return t;
        });

        ioExecutor.submit(() -> {
            try {
                Socket sock = new Socket();
                sock.connect(new InetSocketAddress(hostIp, port), CONNECT_TIMEOUT_MS);
                sock.setTcpNoDelay(true);
                sock.setSoTimeout(HANDSHAKE_TIMEOUT_MS);

                this.socket = sock;
                this.out = sock.getOutputStream();
                InputStream in = sock.getInputStream();

                codec.writeFrame(out, codec.wrap(MessageType.HELLO,
                        new HelloPayload(hello.playerId(), hello.displayName(), hello.clientAppVersion())));

                MessageEnvelope response = codec.readFrame(in);
                if (response == null) {
                    listener.onConnectionFailed("O anfitrião encerrou a conexão antes de responder.");
                    disconnect();
                    return;
                }
                validator.validateEnvelope(response, SenderRole.HOST);
                if (response.type() == MessageType.JOIN_REJECTED) {
                    JoinRejectedPayload rej = codec.unwrap(response, JoinRejectedPayload.class);
                    listener.onJoinRejected(new JoinRejectedPacket(rej.code(), rej.reason()));
                    disconnect();
                    return;
                }
                if (response.type() != MessageType.WELCOME) {
                    listener.onConnectionFailed("Resposta inesperada do anfitrião: " + response.type());
                    disconnect();
                    return;
                }

                WelcomePayload welcome = codec.unwrap(response, WelcomePayload.class);
                sock.setSoTimeout((int) inactivityTimeoutMs);
                connected.set(true);

                this.heartbeat = new HeartbeatMonitor(pingIntervalMs, inactivityTimeoutMs);
                this.heartbeat.start(
                        seq -> sendEnvelopeQuietly(codec.wrap(MessageType.PING, new PingPongPayload(seq))),
                        () -> notifyDisconnected("Tempo limite de resposta do anfitrião excedido.")
                );

                listener.onWelcome(new WelcomePacket(
                        welcome.matchId(),
                        welcome.matchName(),
                        new ParticipantInfo(welcome.whitePlayer().playerId(), welcome.whitePlayer().displayName()),
                        new ParticipantInfo(welcome.blackPlayer().playerId(), welcome.blackPlayer().displayName()),
                        welcome.initialFen(),
                        welcome.timeControl() != null ? welcome.timeControl().toDomain() : null
                ));

                readLoop(sock, in);
            } catch (SocketTimeoutException e) {
                if (!connected.get()) {
                    listener.onConnectionFailed("Tempo limite ao conectar em " + hostIp + ":" + port);
                } else {
                    notifyDisconnected("Tempo limite de comunicação com o anfitrião excedido.");
                }
                disconnect();
            } catch (ProtocolException e) {
                if (!connected.get()) {
                    listener.onConnectionFailed(e.getMessage());
                } else {
                    notifyDisconnected("Protocolo inválido recebido do anfitrião.");
                }
                disconnect();
            } catch (IOException e) {
                if (!connected.get()) {
                    listener.onConnectionFailed("Não foi possível conectar em " + hostIp + ":" + port + " (" + e.getMessage() + ")");
                } else if (connected.get()) {
                    notifyDisconnected("Conexão perdida com o anfitrião.");
                }
                disconnect();
            }
        });
    }

    private void readLoop(Socket sock, InputStream in) throws IOException {
        while (connected.get() && !sock.isClosed()) {
            MessageEnvelope envelope = codec.readFrame(in);
            if (envelope == null) {
                notifyDisconnected("O anfitrião encerrou a conexão.");
                return;
            }
            if (heartbeat != null) {
                heartbeat.recordActivity();
            }
            validator.validateEnvelope(envelope, SenderRole.HOST);
            dispatchHostMessage(envelope);
        }
    }

    private void dispatchHostMessage(MessageEnvelope envelope) {
        switch (envelope.type()) {
            case PING -> {
                PingPongPayload ping = codec.unwrap(envelope, PingPongPayload.class);
                sendEnvelopeQuietly(codec.wrap(MessageType.PONG, new PingPongPayload(ping.seq())));
            }
            case PONG -> {
                // Activity already recorded
            }
            case MOVE_ACCEPTED -> {
                MoveAcceptedPayload p = codec.unwrap(envelope, MoveAcceptedPayload.class);
                listener.onMoveAccepted(new MoveAcceptedPacket(
                        p.matchId(), p.plyIndex(), p.from(), p.to(), p.uci(), p.san(),
                        p.promotion(), p.fenAfter(), p.sideToMove(), p.isCheck(),
                        p.whiteRemainingMs(), p.blackRemainingMs(),
                        p.whiteClockStarted(), p.blackClockStarted()
                ));
            }
            case CLOCK_SYNC -> {
                ClockSyncPayload p = codec.unwrap(envelope, ClockSyncPayload.class);
                validator.validateClockSync(p);
                listener.onClockSync(new ClockSyncPacket(
                        p.matchId(), p.whiteRemainingMs(), p.blackRemainingMs(),
                        p.runningColor(), p.whiteClockStarted(), p.blackClockStarted(), p.seq()
                ));
            }
            case MOVE_REJECTED -> {
                MoveRejectedPayload p = codec.unwrap(envelope, MoveRejectedPayload.class);
                listener.onMoveRejected(new MoveRejectedPacket(p.matchId(), p.reasonCode(), p.message()));
            }
            case DRAW_OFFER -> {
                DrawOfferPayload p = codec.unwrap(envelope, DrawOfferPayload.class);
                listener.onDrawOffer(new DrawOfferPacket(p.matchId(), p.offeredByColor(), p.atPly()));
            }
            case DRAW_RESPONSE -> {
                DrawResponsePayload p = codec.unwrap(envelope, DrawResponsePayload.class);
                listener.onDrawResponse(new DrawResponsePacket(p.matchId(), p.accepted(), p.respondingColor()));
            }
            case GAME_ENDED -> {
                GameEndedPayload p = codec.unwrap(envelope, GameEndedPayload.class);
                listener.onGameEnded(new GameEndedPacket(
                        p.matchId(), p.result(), p.terminationReason(), p.winnerColor(),
                        p.pgnText(), p.moveCount(), p.endedAt(),
                        p.whiteRemainingMs(), p.blackRemainingMs()
                ));
            }
            case ERROR -> {
                ErrorPayload p = codec.unwrap(envelope, ErrorPayload.class);
                log.warn("Host returned protocol error {}: {}", p.code(), p.message());
            }
            default -> log.debug("Ignoring host message {}", envelope.type());
        }
    }

    @Override
    public void sendMoveRequest(MoveRequestPacket request) {
        sendEnvelopeQuietly(codec.wrap(MessageType.MOVE_REQUEST, new MoveRequestPayload(
                request.matchId(), request.expectedPly(), request.fromSquare(), request.toSquare(), request.promotion()
        )));
    }

    @Override
    public void sendDrawOffer(DrawOfferPacket offer) {
        sendEnvelopeQuietly(codec.wrap(MessageType.DRAW_OFFER,
                new DrawOfferPayload(offer.matchId(), offer.offeredByColor(), offer.atPly())));
    }

    @Override
    public void sendDrawResponse(DrawResponsePacket response) {
        sendEnvelopeQuietly(codec.wrap(MessageType.DRAW_RESPONSE,
                new DrawResponsePayload(response.matchId(), response.accepted(), response.respondingColor())));
    }

    @Override
    public void sendResign(ResignPacket resign) {
        sendEnvelopeQuietly(codec.wrap(MessageType.RESIGN,
                new ResignPayload(resign.matchId(), resign.resigningColor())));
    }

    private void sendEnvelopeQuietly(MessageEnvelope envelope) {
        synchronized (sendLock) {
            if (out == null || socket == null || socket.isClosed()) {
                return;
            }
            try {
                codec.writeFrame(out, envelope);
            } catch (IOException e) {
                log.debug("Client failed to send {}: {}", envelope.type(), e.getMessage());
                notifyDisconnected("Falha ao enviar dados ao anfitrião.");
            }
        }
    }

    private void notifyDisconnected(String reason) {
        boolean wasConnected = connected.getAndSet(false);
        if (heartbeat != null) {
            heartbeat.stop();
        }
        if (wasConnected && disconnectNotified.compareAndSet(false, true) && listener != null) {
            listener.onDisconnected(reason);
        }
    }

    @Override
    public void disconnect() {
        connected.set(false);
        if (heartbeat != null) {
            heartbeat.stop();
            heartbeat = null;
        }
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            socket = null;
        }
        out = null;
        if (ioExecutor != null) {
            ioExecutor.shutdownNow();
            ioExecutor = null;
        }
    }
}
