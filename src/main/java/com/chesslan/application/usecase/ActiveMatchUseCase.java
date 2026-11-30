package com.chesslan.application.usecase;

import com.chesslan.application.port.MatchClientTransportPort;
import com.chesslan.application.port.MatchClientTransportPort.ClientEventListener;
import com.chesslan.application.port.MatchHostTransportPort;
import com.chesslan.application.port.MatchHostTransportPort.HostEventListener;
import com.chesslan.application.port.TransportSignals.*;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.model.DomainEnums.SessionStatus;
import com.chesslan.domain.model.GameOutcome;
import com.chesslan.domain.model.GameSession;
import com.chesslan.domain.model.MoveRecord;
import com.chesslan.domain.rules.ChessEnginePort;
import com.chesslan.domain.rules.ChessPositionState;
import com.chesslan.domain.rules.LegalMoveOption;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Coordinates an active multiplayer chess session for either Host (authoritative) or Client (projected).
 * Serializes all host state mutations on a dedicated single-thread executor.
 */
public final class ActiveMatchUseCase {

    public interface SessionUiObserver {
        void onStateUpdated(GameSession session);

        void onMoveRejected(String reason);

        void onDrawOfferReceived(PieceColor offeredBy);

        void onDrawDeclined();

        void onMatchEnded(GameSession session, GameOutcome outcome, String bannerMessage);

        void onConnectionStatusChanged(boolean connected, String statusMessage);
    }

    private final ChessEnginePort chessEngine;
    private final HostMatchUseCase hostMatchUseCase;
    private final MatchHostTransportPort hostTransport;
    private final JoinMatchUseCase joinMatchUseCase;
    private final MatchClientTransportPort clientTransport;
    private final HistoryUseCase historyUseCase;

    private GameSession session;
    private PairedMatchContext context;
    private SessionUiObserver uiObserver;
    private ExecutorService hostSerialExecutor;
    private final AtomicBoolean endedPersisted = new AtomicBoolean(false);

    public ActiveMatchUseCase(
            ChessEnginePort chessEngine,
            HostMatchUseCase hostMatchUseCase,
            MatchHostTransportPort hostTransport,
            JoinMatchUseCase joinMatchUseCase,
            MatchClientTransportPort clientTransport,
            HistoryUseCase historyUseCase
    ) {
        this.chessEngine = Objects.requireNonNull(chessEngine);
        this.hostMatchUseCase = Objects.requireNonNull(hostMatchUseCase);
        this.hostTransport = Objects.requireNonNull(hostTransport);
        this.joinMatchUseCase = Objects.requireNonNull(joinMatchUseCase);
        this.clientTransport = Objects.requireNonNull(clientTransport);
        this.historyUseCase = Objects.requireNonNull(historyUseCase);
    }

    public void startSession(PairedMatchContext context, SessionUiObserver observer) {
        closeSession();
        this.context = Objects.requireNonNull(context);
        this.uiObserver = Objects.requireNonNull(observer);
        this.endedPersisted.set(false);
        this.session = new GameSession(
                context.matchId(),
                context.matchName(),
                context.whitePlayer(),
                context.blackPlayer(),
                context.initialFen(),
                Instant.now(),
                chessEngine
        );

        if (context.hostRole()) {
            this.hostSerialExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "chesslan-host-session");
                t.setDaemon(true);
                return t;
            });
            hostMatchUseCase.attachSessionDelegate(new HostInboundBridge());
        } else {
            joinMatchUseCase.attachSessionDelegate(new ClientInboundBridge());
        }

        uiObserver.onConnectionStatusChanged(true, "Conectado");
        uiObserver.onStateUpdated(session);
    }

    public List<LegalMoveOption> legalMovesForLocalSquare(String fromSquare) {
        if (session == null || context == null || session.status() != SessionStatus.IN_PROGRESS) {
            return List.of();
        }
        if (session.currentState().sideToMove() != context.localColor()) {
            return List.of();
        }
        return chessEngine.legalMovesFrom(session.currentState().fen(), fromSquare);
    }

    public Character pieceAt(String square) {
        if (session == null) {
            return null;
        }
        return chessEngine.pieceSymbolAt(session.currentState().fen(), square);
    }

    public void submitMove(String fromSquare, String toSquare, PromotionPiece promotion) {
        if (session == null || context == null || session.status() != SessionStatus.IN_PROGRESS) {
            return;
        }
        if (context.hostRole()) {
            hostSerialExecutor.submit(() -> processAuthoritativeMove(context.localColor(), session.moveCount(), fromSquare, toSquare, promotion, false));
        } else {
            clientTransport.sendMoveRequest(new MoveRequestPacket(
                    session.matchId(),
                    session.moveCount(),
                    fromSquare,
                    toSquare,
                    promotion
            ));
        }
    }

    public void offerDraw() {
        if (session == null || context == null || session.status() != SessionStatus.IN_PROGRESS) {
            return;
        }
        if (context.hostRole()) {
            hostSerialExecutor.submit(() -> processDrawOffer(context.localColor(), false));
        } else {
            var attempt = session.offerDraw(context.localColor());
            if (!attempt.valid()) {
                uiObserver.onMoveRejected(attempt.errorMessage());
                return;
            }
            clientTransport.sendDrawOffer(new DrawOfferPacket(session.matchId(), context.localColor(), attempt.atPly()));
            uiObserver.onStateUpdated(session);
        }
    }

    public void respondToDrawOffer(boolean accepted) {
        if (session == null || context == null || session.status() != SessionStatus.IN_PROGRESS) {
            return;
        }
        if (context.hostRole()) {
            hostSerialExecutor.submit(() -> processDrawResponse(context.localColor(), accepted, false));
        } else {
            clientTransport.sendDrawResponse(new DrawResponsePacket(session.matchId(), accepted, context.localColor()));
            if (!accepted) {
                session.respondDraw(context.localColor(), false);
                uiObserver.onStateUpdated(session);
            }
        }
    }

    public void resign() {
        if (session == null || context == null || session.status() != SessionStatus.IN_PROGRESS) {
            return;
        }
        if (context.hostRole()) {
            hostSerialExecutor.submit(() -> processResign(context.localColor()));
        } else {
            clientTransport.sendResign(new ResignPacket(session.matchId(), context.localColor()));
        }
    }

    public void closeSession() {
        if (context != null) {
            if (context.hostRole()) {
                hostMatchUseCase.cancelLobby();
            } else {
                joinMatchUseCase.disconnect();
            }
        }
        if (hostSerialExecutor != null) {
            hostSerialExecutor.shutdownNow();
            hostSerialExecutor = null;
        }
        session = null;
        context = null;
    }

    private void processAuthoritativeMove(
            PieceColor playerColor,
            int expectedPly,
            String fromSquare,
            String toSquare,
            PromotionPiece promotion,
            boolean fromRemoteClient
    ) {
        if (session == null || session.status() != SessionStatus.IN_PROGRESS) {
            return;
        }
        var outcome = session.tryPlayMove(playerColor, expectedPly, fromSquare, toSquare, promotion);
        if (!outcome.accepted()) {
            if (fromRemoteClient) {
                hostTransport.sendMoveRejected(new MoveRejectedPacket(session.matchId(), outcome.reasonCode(), outcome.errorMessage()));
            } else {
                uiObserver.onMoveRejected(outcome.errorMessage());
            }
            return;
        }

        MoveRecord move = outcome.moveRecord();
        ChessPositionState nextState = outcome.nextState();
        hostTransport.sendMoveAccepted(new MoveAcceptedPacket(
                session.matchId(),
                move.plyIndex(),
                move.fromSquare(),
                move.toSquare(),
                move.uci(),
                move.san(),
                move.promotionPiece(),
                move.fenAfter(),
                nextState.sideToMove(),
                nextState.inCheck()
        ));
        uiObserver.onStateUpdated(session);

        if (outcome.gameOutcome() != null) {
            concludeAndPersistOnHost(outcome.gameOutcome(), describeOutcome(outcome.gameOutcome()));
        }
    }

    private void processDrawOffer(PieceColor offeredBy, boolean fromRemoteClient) {
        if (session == null || session.status() != SessionStatus.IN_PROGRESS) {
            return;
        }
        var attempt = session.offerDraw(offeredBy);
        if (!attempt.valid()) {
            if (!fromRemoteClient) {
                uiObserver.onMoveRejected(attempt.errorMessage());
            }
            return;
        }
        if (fromRemoteClient) {
            uiObserver.onDrawOfferReceived(offeredBy);
        } else {
            hostTransport.sendDrawOffer(new DrawOfferPacket(session.matchId(), offeredBy, attempt.atPly()));
        }
        uiObserver.onStateUpdated(session);
    }

    private void processDrawResponse(PieceColor respondingColor, boolean accepted, boolean fromRemoteClient) {
        if (session == null || session.status() != SessionStatus.IN_PROGRESS) {
            return;
        }
        var resolution = session.respondDraw(respondingColor, accepted);
        if (!resolution.valid()) {
            if (!fromRemoteClient) {
                uiObserver.onMoveRejected(resolution.errorMessage());
            }
            return;
        }
        if (resolution.agreed()) {
            concludeAndPersistOnHost(resolution.outcome(), "Empate por acordo mútuo.");
        } else {
            if (fromRemoteClient) {
                uiObserver.onDrawDeclined();
            } else {
                hostTransport.sendDrawResponse(new DrawResponsePacket(session.matchId(), false, respondingColor));
            }
            uiObserver.onStateUpdated(session);
        }
    }

    private void processResign(PieceColor resigningColor) {
        if (session == null || session.status() != SessionStatus.IN_PROGRESS) {
            return;
        }
        GameOutcome outcome = session.resign(resigningColor);
        concludeAndPersistOnHost(outcome, describeOutcome(outcome));
    }

    private void processDisconnectOnHost(String reason) {
        if (session == null || session.status() != SessionStatus.IN_PROGRESS) {
            return;
        }
        uiObserver.onConnectionStatusChanged(false, "Desconectado");
        GameOutcome outcome = session.finishByDisconnect(context.localColor());
        persistOnce(null);
        uiObserver.onMatchEnded(session, outcome, "Oponente desconectou: " + reason);
    }

    private void concludeAndPersistOnHost(GameOutcome outcome, String bannerMessage) {
        String pgn = session.buildPgn();
        hostTransport.sendGameEnded(new GameEndedPacket(
                session.matchId(),
                outcome.result(),
                outcome.terminationReason(),
                outcome.winnerColor(),
                pgn,
                session.moveCount(),
                session.endedAt()
        ));
        persistOnce(pgn);
        uiObserver.onMatchEnded(session, outcome, bannerMessage);
    }

    private void persistOnce(String authoritativePgn) {
        if (endedPersisted.compareAndSet(false, true) && session != null && context != null) {
            historyUseCase.saveFinishedMatchIfPlayed(session, context.localColor(), authoritativePgn);
        }
    }

    public static String describeOutcome(GameOutcome outcome) {
        String resultLabel = switch (outcome.result()) {
            case WHITE_WIN -> "Vitória das Brancas (1-0)";
            case BLACK_WIN -> "Vitória das Pretas (0-1)";
            case DRAW -> "Empate (1/2-1/2)";
        };
        String reasonLabel = switch (outcome.terminationReason()) {
            case CHECKMATE -> "Xeque-mate";
            case STALEMATE -> "Afogamento";
            case INSUFFICIENT_MATERIAL -> "Material insuficiente";
            case THREEFOLD_REPETITION -> "Repetição tríplice";
            case FIFTY_MOVE_RULE -> "Regra dos 50 lances";
            case MUTUAL_AGREEMENT -> "Acordo mútuo";
            case RESIGNATION -> "Abandono";
            case DISCONNECT_TIMEOUT -> "Abandonada por desconexão";
        };
        return resultLabel + " — " + reasonLabel;
    }

    private final class HostInboundBridge implements HostEventListener {
        @Override
        public Object onClientHello(ClientHello hello) {
            return new JoinRejectedPacket("ROOM_FULL", "Partida já iniciada.");
        }

        @Override
        public void onMoveRequest(MoveRequestPacket req) {
            if (hostSerialExecutor != null) {
                hostSerialExecutor.submit(() -> processAuthoritativeMove(
                        context.localColor().opposite(),
                        req.expectedPly(),
                        req.fromSquare(),
                        req.toSquare(),
                        req.promotion(),
                        true
                ));
            }
        }

        @Override
        public void onDrawOffer(DrawOfferPacket offer) {
            if (hostSerialExecutor != null) {
                hostSerialExecutor.submit(() -> processDrawOffer(context.localColor().opposite(), true));
            }
        }

        @Override
        public void onDrawResponse(DrawResponsePacket response) {
            if (hostSerialExecutor != null) {
                hostSerialExecutor.submit(() -> processDrawResponse(context.localColor().opposite(), response.accepted(), true));
            }
        }

        @Override
        public void onResign(ResignPacket resign) {
            if (hostSerialExecutor != null) {
                hostSerialExecutor.submit(() -> processResign(context.localColor().opposite()));
            }
        }

        @Override
        public void onClientDisconnected(String reason) {
            if (hostSerialExecutor != null) {
                hostSerialExecutor.submit(() -> processDisconnectOnHost(reason));
            }
        }
    }

    private final class ClientInboundBridge implements ClientEventListener {
        @Override
        public void onWelcome(WelcomePacket welcome) {
        }

        @Override
        public void onJoinRejected(JoinRejectedPacket rejected) {
        }

        @Override
        public void onMoveAccepted(MoveAcceptedPacket p) {
            if (session == null) return;
            MoveRecord move = new MoveRecord(
                    p.plyIndex(), p.uci(), p.san(), p.fromSquare(), p.toSquare(),
                    p.promotion(), p.fenAfter(), p.isCheck(), Instant.now()
            );
            ChessPositionState state = chessEngine.loadFromFen(p.fenAfter());
            session.applyConfirmedRemoteMove(move, state);
            uiObserver.onStateUpdated(session);
        }

        @Override
        public void onMoveRejected(MoveRejectedPacket rejected) {
            uiObserver.onMoveRejected(rejected.message());
        }

        @Override
        public void onDrawOffer(DrawOfferPacket offer) {
            if (session == null) return;
            session.recordRemoteDrawOffer(offer.offeredByColor());
            uiObserver.onDrawOfferReceived(offer.offeredByColor());
            uiObserver.onStateUpdated(session);
        }

        @Override
        public void onDrawResponse(DrawResponsePacket response) {
            if (session == null) return;
            if (!response.accepted()) {
                session.respondDraw(response.respondingColor(), false);
                uiObserver.onDrawDeclined();
                uiObserver.onStateUpdated(session);
            }
        }

        @Override
        public void onGameEnded(GameEndedPacket ended) {
            if (session == null) return;
            GameOutcome outcome = new GameOutcome(ended.result(), ended.terminationReason(), ended.winnerColor());
            session.applyConfirmedEnd(outcome, ended.endedAt());
            persistOnce(ended.pgnText());
            uiObserver.onMatchEnded(session, outcome, describeOutcome(outcome));
        }

        @Override
        public void onConnectionFailed(String message) {
        }

        @Override
        public void onDisconnected(String reason) {
            if (session == null || session.status() == SessionStatus.FINISHED) {
                return;
            }
            uiObserver.onConnectionStatusChanged(false, "Desconectado");
            // F1: Synthesize local DISCONNECT_TIMEOUT so client persists >=1-move games even if host crashed/split-brain
            GameOutcome outcome = session.finishByDisconnect(context.localColor());
            persistOnce(null);
            uiObserver.onMatchEnded(session, outcome, "Conexão perdida com o anfitrião: " + reason);
        }
    }
}
