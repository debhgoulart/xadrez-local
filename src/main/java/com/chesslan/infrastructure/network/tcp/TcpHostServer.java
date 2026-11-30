package com.chesslan.infrastructure.network.tcp;

import com.chesslan.application.port.MatchHostTransportPort;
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
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Authoritative host TCP server accepting at most one active player and rejecting extra clients.
 */
public final class TcpHostServer implements MatchHostTransportPort {

    private static final Logger log = LoggerFactory.getLogger(TcpHostServer.class);
    private static final int HANDSHAKE_TIMEOUT_MS = 5_000;

    private final JsonFrameCodec codec = new JsonFrameCodec();
    private final ProtocolValidator validator = new ProtocolValidator();
    private final Object sendLock = new Object();
    private final long pingIntervalMs;
    private final long inactivityTimeoutMs;

    private ServerSocket serverSocket;
    private volatile Socket activeClientSocket;
    private volatile OutputStream clientOut;
    private HostEventListener listener;
    private HeartbeatMonitor heartbeat;
    private ExecutorService acceptExecutor;
    private ExecutorService clientReaderExecutor;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean disconnectNotified = new AtomicBoolean(false);

    public TcpHostServer() {
        this(HeartbeatMonitor.DEFAULT_PING_INTERVAL_MS, HeartbeatMonitor.DEFAULT_INACTIVITY_TIMEOUT_MS);
    }

    public TcpHostServer(long pingIntervalMs, long inactivityTimeoutMs) {
        this.pingIntervalMs = pingIntervalMs;
        this.inactivityTimeoutMs = inactivityTimeoutMs;
    }

    @Override
    public int startServer(int preferredPort, HostEventListener listener) {
        stop();
        this.listener = Objects.requireNonNull(listener, "listener must not be null");
        this.disconnectNotified.set(false);
        try {
            ServerSocket ss = new ServerSocket();
            ss.setReuseAddress(true);
            ss.bind(new InetSocketAddress("0.0.0.0", preferredPort));
            this.serverSocket = ss;
            this.running.set(true);

            this.acceptExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "chesslan-tcp-accept");
                t.setDaemon(true);
                return t;
            });
            this.acceptExecutor.submit(this::acceptLoop);
            int boundPort = ss.getLocalPort();
            log.info("Host TCP server listening on 0.0.0.0:{}", boundPort);
            return boundPort;
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível iniciar o servidor TCP na porta " + preferredPort, e);
        }
    }

    private void acceptLoop() {
        while (running.get() && serverSocket != null && !serverSocket.isClosed()) {
            try {
                Socket incoming = serverSocket.accept();
                incoming.setTcpNoDelay(true);

                if (activeClientSocket != null && !activeClientSocket.isClosed()) {
                    rejectExtraClient(incoming, "ROOM_FULL", "A sala já possui dois jogadores conectados.");
                    continue;
                }
                handleIncomingHandshake(incoming);
            } catch (IOException e) {
                if (running.get()) {
                    log.warn("Accept loop error", e);
                }
                break;
            }
        }
    }

    private void handleIncomingHandshake(Socket socket) {
        try {
            socket.setSoTimeout(HANDSHAKE_TIMEOUT_MS);
            InputStream in = socket.getInputStream();
            OutputStream out = socket.getOutputStream();

            MessageEnvelope envelope = codec.readFrame(in);
            if (envelope == null) {
                socket.close();
                return;
            }
            validator.validateEnvelope(envelope, SenderRole.CLIENT);
            if (envelope.type() != MessageType.HELLO) {
                sendRejectAndClose(out, socket, "INVALID_HELLO", "Mensagem inicial deve ser HELLO.");
                return;
            }
            HelloPayload hello = codec.unwrap(envelope, HelloPayload.class);
            validator.validateHello(hello);

            Object response = listener.onClientHello(new ClientHello(
                    hello.playerId(),
                    hello.displayName(),
                    hello.clientAppVersion()
            ));

            if (response instanceof JoinRejectedPacket rejected) {
                sendRejectAndClose(out, socket, rejected.code(), rejected.reason());
                return;
            }
            if (!(response instanceof WelcomePacket welcome)) {
                sendRejectAndClose(out, socket, "SERVER_ERROR", "Resposta interna inválida.");
                return;
            }

            socket.setSoTimeout((int) inactivityTimeoutMs);
            synchronized (sendLock) {
                this.activeClientSocket = socket;
                this.clientOut = out;
                sendWelcome(welcome);
            }

            this.heartbeat = new HeartbeatMonitor(pingIntervalMs, inactivityTimeoutMs);
            this.heartbeat.start(
                    seq -> sendEnvelopeQuietly(codec.wrap(MessageType.PING, new PingPongPayload(seq))),
                    () -> handleClientDisconnect("Tempo limite de resposta excedido.")
            );

            this.clientReaderExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "chesslan-host-reader");
                t.setDaemon(true);
                return t;
            });
            this.clientReaderExecutor.submit(() -> readLoop(socket, in));
        } catch (ProtocolException e) {
            log.warn("Rejected client handshake: {}", e.getMessage());
            try {
                sendRejectAndClose(socket.getOutputStream(), socket, e.errorCode(), e.getMessage());
            } catch (IOException ignored) {
                closeQuietly(socket);
            }
        } catch (IOException e) {
            log.warn("Handshake I/O error: {}", e.getMessage());
            closeQuietly(socket);
        }
    }

    private void readLoop(Socket socket, InputStream in) {
        try {
            while (running.get() && !socket.isClosed()) {
                MessageEnvelope envelope = codec.readFrame(in);
                if (envelope == null) {
                    handleClientDisconnect("O oponente encerrou a conexão.");
                    return;
                }
                if (heartbeat != null) {
                    heartbeat.recordActivity();
                }
                validator.validateEnvelope(envelope, SenderRole.CLIENT);
                dispatchClientMessage(envelope);
            }
        } catch (SocketTimeoutException e) {
            handleClientDisconnect("Tempo limite de comunicação com o oponente excedido.");
        } catch (ProtocolException e) {
            log.warn("Protocol violation from client: {}", e.getMessage());
            sendEnvelopeQuietly(codec.wrap(MessageType.ERROR, new ErrorPayload(e.errorCode(), e.getMessage())));
            handleClientDisconnect("Mensagem inválida recebida do oponente.");
        } catch (IOException e) {
            if (running.get()) {
                handleClientDisconnect("Conexão perdida com o oponente.");
            }
        }
    }

    private void dispatchClientMessage(MessageEnvelope envelope) {
        switch (envelope.type()) {
            case PING -> {
                PingPongPayload ping = codec.unwrap(envelope, PingPongPayload.class);
                sendEnvelopeQuietly(codec.wrap(MessageType.PONG, new PingPongPayload(ping.seq())));
            }
            case PONG -> {
                // Activity already recorded
            }
            case MOVE_REQUEST -> {
                MoveRequestPayload req = codec.unwrap(envelope, MoveRequestPayload.class);
                validator.validateMoveRequest(req);
                listener.onMoveRequest(new MoveRequestPacket(
                        req.matchId(), req.expectedPly(), req.from(), req.to(), req.promotion()
                ));
            }
            case DRAW_OFFER -> {
                DrawOfferPayload offer = codec.unwrap(envelope, DrawOfferPayload.class);
                listener.onDrawOffer(new DrawOfferPacket(offer.matchId(), offer.offeredByColor(), offer.atPly()));
            }
            case DRAW_RESPONSE -> {
                DrawResponsePayload resp = codec.unwrap(envelope, DrawResponsePayload.class);
                listener.onDrawResponse(new DrawResponsePacket(resp.matchId(), resp.accepted(), resp.respondingColor()));
            }
            case RESIGN -> {
                ResignPayload resign = codec.unwrap(envelope, ResignPayload.class);
                listener.onResign(new ResignPacket(resign.matchId(), resign.resigningColor()));
            }
            default -> throw new ProtocolException("UNAUTHORIZED", "Mensagem inesperada: " + envelope.type());
        }
    }

    private void handleClientDisconnect(String reason) {
        if (heartbeat != null) {
            heartbeat.stop();
        }
        closeQuietly(activeClientSocket);
        activeClientSocket = null;
        clientOut = null;
        if (running.get() && disconnectNotified.compareAndSet(false, true) && listener != null) {
            listener.onClientDisconnected(reason);
        }
    }

    private void rejectExtraClient(Socket socket, String code, String reason) {
        try {
            socket.setSoTimeout(1_000);
            // Read client's HELLO before closing so kernel sends FIN instead of RST over unread input
            codec.readFrame(socket.getInputStream());
        } catch (Exception ignored) {
        }
        try {
            OutputStream out = socket.getOutputStream();
            codec.writeFrame(out, codec.wrap(MessageType.JOIN_REJECTED, new JoinRejectedPayload(code, reason)));
            out.flush();
            socket.shutdownOutput();
        } catch (IOException ignored) {
        } finally {
            closeQuietly(socket);
        }
    }

    private void sendRejectAndClose(OutputStream out, Socket socket, String code, String reason) throws IOException {
        try {
            codec.writeFrame(out, codec.wrap(MessageType.JOIN_REJECTED, new JoinRejectedPayload(code, reason)));
            out.flush();
            try {
                socket.shutdownOutput();
            } catch (IOException ignored) {
            }
        } finally {
            closeQuietly(socket);
        }
    }

    @Override
    public void sendWelcome(WelcomePacket packet) {
        WelcomePayload payload = new WelcomePayload(
                packet.matchId(),
                packet.matchName(),
                toWire(packet.whitePlayer()),
                toWire(packet.blackPlayer()),
                packet.initialFen(),
                WireTimeControl.fromDomain(packet.timeControl())
        );
        sendEnvelopeQuietly(codec.wrap(MessageType.WELCOME, payload));
    }

    @Override
    public void sendMoveAccepted(MoveAcceptedPacket packet) {
        MoveAcceptedPayload payload = new MoveAcceptedPayload(
                packet.matchId(),
                packet.plyIndex(),
                packet.fromSquare(),
                packet.toSquare(),
                packet.uci(),
                packet.san(),
                packet.promotion(),
                packet.fenAfter(),
                packet.sideToMove(),
                packet.isCheck(),
                packet.whiteRemainingMs(),
                packet.blackRemainingMs(),
                packet.whiteClockStarted(),
                packet.blackClockStarted()
        );
        sendEnvelopeQuietly(codec.wrap(MessageType.MOVE_ACCEPTED, payload));
    }

    @Override
    public void sendClockSync(ClockSyncPacket packet) {
        ClockSyncPayload payload = new ClockSyncPayload(
                packet.matchId(),
                packet.whiteRemainingMs(),
                packet.blackRemainingMs(),
                packet.runningColor(),
                packet.whiteClockStarted(),
                packet.blackClockStarted(),
                packet.seq()
        );
        sendEnvelopeQuietly(codec.wrap(MessageType.CLOCK_SYNC, payload));
    }

    @Override
    public void sendMoveRejected(MoveRejectedPacket packet) {
        sendEnvelopeQuietly(codec.wrap(MessageType.MOVE_REJECTED,
                new MoveRejectedPayload(packet.matchId(), packet.reasonCode(), packet.message())));
    }

    @Override
    public void sendDrawOffer(DrawOfferPacket packet) {
        sendEnvelopeQuietly(codec.wrap(MessageType.DRAW_OFFER,
                new DrawOfferPayload(packet.matchId(), packet.offeredByColor(), packet.atPly())));
    }

    @Override
    public void sendDrawResponse(DrawResponsePacket packet) {
        sendEnvelopeQuietly(codec.wrap(MessageType.DRAW_RESPONSE,
                new DrawResponsePayload(packet.matchId(), packet.accepted(), packet.respondingColor())));
    }

    @Override
    public void sendGameEnded(GameEndedPacket packet) {
        sendEnvelopeQuietly(codec.wrap(MessageType.GAME_ENDED, new GameEndedPayload(
                packet.matchId(),
                packet.result(),
                packet.terminationReason(),
                packet.winnerColor(),
                packet.pgnText(),
                packet.moveCount(),
                packet.endedAt(),
                packet.whiteRemainingMs(),
                packet.blackRemainingMs()
        )));
    }

    private void sendEnvelopeQuietly(MessageEnvelope envelope) {
        synchronized (sendLock) {
            if (clientOut == null || activeClientSocket == null || activeClientSocket.isClosed()) {
                return;
            }
            try {
                codec.writeFrame(clientOut, envelope);
            } catch (IOException e) {
                log.debug("Failed to write frame {}: {}", envelope.type(), e.getMessage());
                handleClientDisconnect("Falha ao enviar dados ao oponente.");
            }
        }
    }

    private static WireParticipant toWire(ParticipantInfo info) {
        return new WireParticipant(info.playerId(), info.displayName());
    }

    @Override
    public void stop() {
        running.set(false);
        if (heartbeat != null) {
            heartbeat.stop();
            heartbeat = null;
        }
        closeQuietly(activeClientSocket);
        activeClientSocket = null;
        clientOut = null;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
            serverSocket = null;
        }
        if (acceptExecutor != null) {
            acceptExecutor.shutdownNow();
            acceptExecutor = null;
        }
        if (clientReaderExecutor != null) {
            clientReaderExecutor.shutdownNow();
            clientReaderExecutor = null;
        }
    }

    private static void closeQuietly(Socket socket) {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}
