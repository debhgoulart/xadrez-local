package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.model.DomainEnums.SessionStatus;
import com.chesslan.domain.model.DomainEnums.TerminationReason;
import com.chesslan.domain.rules.ChessEnginePort;
import com.chesslan.domain.rules.ChessPositionState;
import com.chesslan.domain.rules.MoveValidationResult;
import com.chesslan.domain.rules.PgnMetadata;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Authoritative domain aggregate for a single active chess match.
 */
public final class GameSession {

    private final UUID matchId;
    private final String matchName;
    private final ParticipantInfo whitePlayer;
    private final ParticipantInfo blackPlayer;
    private final String initialFen;
    private final Instant startedAt;
    private final ChessEnginePort chessEngine;
    private final TimeControl timeControl;
    private final ChessClock clock;

    private final List<MoveRecord> moves = new ArrayList<>();
    private final List<String> uciHistory = new ArrayList<>();

    private ChessPositionState currentState;
    private PieceColor pendingDrawOfferBy;
    private int drawOfferCooldownPly = -1;
    private SessionStatus status = SessionStatus.IN_PROGRESS;
    private GameOutcome outcome;
    private Instant endedAt;

    public GameSession(
            UUID matchId,
            String matchName,
            ParticipantInfo whitePlayer,
            ParticipantInfo blackPlayer,
            String initialFen,
            Instant startedAt,
            ChessEnginePort chessEngine
    ) {
        this(matchId, matchName, whitePlayer, blackPlayer, initialFen, startedAt,
                chessEngine, TimeControl.noClock(), System::nanoTime);
    }

    public GameSession(
            UUID matchId,
            String matchName,
            ParticipantInfo whitePlayer,
            ParticipantInfo blackPlayer,
            String initialFen,
            Instant startedAt,
            ChessEnginePort chessEngine,
            TimeControl timeControl
    ) {
        this(matchId, matchName, whitePlayer, blackPlayer, initialFen, startedAt,
                chessEngine, timeControl, System::nanoTime);
    }

    public GameSession(
            UUID matchId,
            String matchName,
            ParticipantInfo whitePlayer,
            ParticipantInfo blackPlayer,
            String initialFen,
            Instant startedAt,
            ChessEnginePort chessEngine,
            TimeControl timeControl,
            LongSupplier nanoTimeSource
    ) {
        this.matchId = Objects.requireNonNull(matchId);
        this.matchName = Objects.requireNonNull(matchName);
        this.whitePlayer = Objects.requireNonNull(whitePlayer);
        this.blackPlayer = Objects.requireNonNull(blackPlayer);
        this.initialFen = Objects.requireNonNull(initialFen);
        this.startedAt = startedAt != null ? startedAt : Instant.now();
        this.chessEngine = Objects.requireNonNull(chessEngine);
        this.timeControl = timeControl != null ? timeControl : TimeControl.noClock();
        this.clock = new ChessClock(this.timeControl, Objects.requireNonNull(nanoTimeSource));
        this.currentState = chessEngine.loadFromFen(initialFen);
    }

    public synchronized MoveOutcome tryPlayMove(
            PieceColor playerColor,
            int expectedPly,
            String fromSquare,
            String toSquare,
            PromotionPiece promotion
    ) {
        if (status != SessionStatus.IN_PROGRESS) {
            return MoveOutcome.rejected("GAME_FINISHED", "A partida já foi encerrada.");
        }
        GameOutcome preMoveTimeout = checkClockTimeout();
        if (preMoveTimeout != null) {
            return MoveOutcome.rejected("TIME_OUT", "Tempo esgotado.", preMoveTimeout);
        }
        if (currentState.sideToMove() != playerColor) {
            return MoveOutcome.rejected("NOT_YOUR_TURN", "Não é a sua vez de jogar.");
        }
        if (expectedPly != moves.size()) {
            return MoveOutcome.rejected("STALE_PLY", "Estado da jogada desatualizado.");
        }

        MoveValidationResult validation = chessEngine.applyMove(
                currentState.fen(),
                fromSquare,
                toSquare,
                promotion,
                uciHistory
        );
        if (!validation.legal()) {
            return MoveOutcome.rejected("ILLEGAL_MOVE", validation.errorMessage());
        }

        PieceColor flaggedDuringCommit = clock.onMoveCommitted(playerColor);
        if (flaggedDuringCommit != null) {
            GameOutcome timeoutOutcome = concludeTimeout(flaggedDuringCommit);
            return MoveOutcome.rejected("TIME_OUT", "Tempo esgotado.", timeoutOutcome);
        }

        int nextPly = moves.size() + 1;
        MoveRecord record = new MoveRecord(
                nextPly,
                validation.uci(),
                validation.san(),
                validation.fromSquare(),
                validation.toSquare(),
                validation.promotionPiece(),
                validation.nextState().fen(),
                validation.nextState().inCheck(),
                Instant.now()
        );
        moves.add(record);
        uciHistory.add(validation.uci());
        currentState = validation.nextState();

        // Moving automatically clears any unaccepted draw offer from prior turn
        pendingDrawOfferBy = null;

        GameOutcome autoOutcome = evaluateBoardEnd(currentState, playerColor);
        if (autoOutcome != null) {
            conclude(autoOutcome);
        }
        return MoveOutcome.accepted(record, currentState, outcome);
    }

    /**
     * Checks the authoritative host clock and concludes the match if active side ran out of time.
     */
    public synchronized GameOutcome checkClockTimeout() {
        if (status != SessionStatus.IN_PROGRESS || !timeControl.isTimed()) {
            return null;
        }
        PieceColor flagged = clock.advanceAndCheckTimeout();
        if (flagged == null) {
            return null;
        }
        return concludeTimeout(flagged);
    }

    /**
     * Applies an authoritative MoveAccepted update on a client projection without re-deciding rules.
     */
    public synchronized void applyConfirmedRemoteMove(MoveRecord move, ChessPositionState nextState) {
        applyConfirmedRemoteMove(
                move,
                nextState,
                clock.snapshot().whiteRemainingMs(),
                clock.snapshot().blackRemainingMs(),
                clock.snapshot().whiteClockStarted(),
                clock.snapshot().blackClockStarted()
        );
    }

    /**
     * Applies an authoritative MoveAccepted update and host clock balances on a client projection.
     */
    public synchronized void applyConfirmedRemoteMove(
            MoveRecord move,
            ChessPositionState nextState,
            long whiteRemainingMs,
            long blackRemainingMs,
            boolean whiteClockStarted,
            boolean blackClockStarted
    ) {
        if (status != SessionStatus.IN_PROGRESS) {
            return;
        }
        if (move.plyIndex() != moves.size() + 1) {
            return;
        }
        moves.add(move);
        uciHistory.add(move.uci());
        currentState = nextState;
        pendingDrawOfferBy = null;
        if (timeControl.isTimed()) {
            PieceColor running = nextState.isGameOver() ? null : nextState.sideToMove();
            clock.applyAuthoritativeSync(
                    whiteRemainingMs,
                    blackRemainingMs,
                    running,
                    whiteClockStarted,
                    blackClockStarted
            );
        }
    }

    /**
     * Applies periodic CLOCK_SYNC snapshot received from the authoritative host.
     */
    public synchronized void applyAuthoritativeClockSync(
            long whiteRemainingMs,
            long blackRemainingMs,
            PieceColor runningColor,
            boolean whiteClockStarted,
            boolean blackClockStarted
    ) {
        if (status != SessionStatus.IN_PROGRESS) {
            return;
        }
        clock.applyAuthoritativeSync(
                whiteRemainingMs,
                blackRemainingMs,
                runningColor,
                whiteClockStarted,
                blackClockStarted
        );
    }

    public synchronized DrawOfferAttempt offerDraw(PieceColor byColor) {
        if (status != SessionStatus.IN_PROGRESS) {
            return DrawOfferAttempt.rejected("A partida já foi encerrada.");
        }
        if (pendingDrawOfferBy != null) {
            return DrawOfferAttempt.rejected("Já existe uma proposta de empate aguardando resposta.");
        }
        if (drawOfferCooldownPly == moves.size()) {
            return DrawOfferAttempt.rejected("Aguarde um novo lance antes de propor empate novamente.");
        }
        pendingDrawOfferBy = byColor;
        return DrawOfferAttempt.accepted(byColor, moves.size());
    }

    public synchronized void recordRemoteDrawOffer(PieceColor byColor) {
        if (status == SessionStatus.IN_PROGRESS) {
            this.pendingDrawOfferBy = byColor;
        }
    }

    public synchronized DrawResolution respondDraw(PieceColor respondingColor, boolean accepted) {
        if (status != SessionStatus.IN_PROGRESS) {
            return DrawResolution.invalid("A partida já foi encerrada.");
        }
        if (pendingDrawOfferBy == null || pendingDrawOfferBy == respondingColor) {
            return DrawResolution.invalid("Não há proposta de empate pendente para você.");
        }
        pendingDrawOfferBy = null;
        if (accepted) {
            GameOutcome drawOutcome = new GameOutcome(GameResult.DRAW, TerminationReason.MUTUAL_AGREEMENT, null);
            conclude(drawOutcome);
            return DrawResolution.agreed(drawOutcome);
        } else {
            drawOfferCooldownPly = moves.size();
            return DrawResolution.declined();
        }
    }

    public synchronized GameOutcome resign(PieceColor resigningColor) {
        if (status != SessionStatus.IN_PROGRESS) {
            return outcome;
        }
        PieceColor winner = resigningColor.opposite();
        GameResult result = winner == PieceColor.WHITE ? GameResult.WHITE_WIN : GameResult.BLACK_WIN;
        GameOutcome resignOutcome = new GameOutcome(result, TerminationReason.RESIGNATION, winner);
        conclude(resignOutcome);
        return resignOutcome;
    }

    public synchronized GameOutcome finishByDisconnect(PieceColor survivingColor) {
        if (status != SessionStatus.IN_PROGRESS) {
            return outcome;
        }
        GameResult result = survivingColor == PieceColor.WHITE ? GameResult.WHITE_WIN : GameResult.BLACK_WIN;
        GameOutcome disconnectOutcome = new GameOutcome(result, TerminationReason.DISCONNECT_TIMEOUT, survivingColor);
        conclude(disconnectOutcome);
        return disconnectOutcome;
    }

    public synchronized void applyConfirmedEnd(GameOutcome confirmedOutcome, Instant confirmedEndedAt) {
        if (status == SessionStatus.FINISHED) {
            return;
        }
        clock.stop();
        this.status = SessionStatus.FINISHED;
        this.outcome = confirmedOutcome;
        this.endedAt = confirmedEndedAt != null ? confirmedEndedAt : Instant.now();
        this.pendingDrawOfferBy = null;
    }

    public synchronized void applyConfirmedEnd(
            GameOutcome confirmedOutcome,
            Instant confirmedEndedAt,
            long whiteRemainingMs,
            long blackRemainingMs
    ) {
        if (status == SessionStatus.FINISHED) {
            return;
        }
        if (timeControl.isTimed() && (whiteRemainingMs > 0 || blackRemainingMs > 0)) {
            ChessClock.ClockSnapshot prev = clock.snapshot();
            clock.applyAuthoritativeSync(
                    whiteRemainingMs,
                    blackRemainingMs,
                    null,
                    prev.whiteClockStarted(),
                    prev.blackClockStarted()
            );
        } else if (confirmedOutcome.terminationReason() == TerminationReason.TIME_OUT
                || confirmedOutcome.terminationReason() == TerminationReason.TIME_OUT_INSUFFICIENT_MATERIAL) {
            ChessClock.ClockSnapshot prev = clock.snapshot();
            clock.applyAuthoritativeSync(
                    whiteRemainingMs,
                    blackRemainingMs,
                    null,
                    prev.whiteClockStarted(),
                    prev.blackClockStarted()
            );
        }
        applyConfirmedEnd(confirmedOutcome, confirmedEndedAt);
    }

    public synchronized StoredMatch toStoredMatch(PieceColor localPlayerColor, String overridePgn) {
        if (status != SessionStatus.FINISHED || outcome == null || moves.isEmpty()) {
            return null;
        }
        String pgn = (overridePgn != null && !overridePgn.isBlank())
                ? overridePgn
                : chessEngine.buildPgn(
                        new PgnMetadata(
                                matchName,
                                "ChessLAN",
                                startedAt,
                                whitePlayer.displayName(),
                                blackPlayer.displayName(),
                                outcome.result(),
                                outcome.terminationReason(),
                                initialFen,
                                timeControl
                        ),
                        moves
                );
        return new StoredMatch(
                matchId,
                matchName,
                localPlayerColor,
                whitePlayer.displayName(),
                blackPlayer.displayName(),
                outcome.result(),
                outcome.terminationReason(),
                initialFen,
                pgn,
                moves.size(),
                startedAt,
                endedAt,
                List.copyOf(moves),
                timeControl
        );
    }

    public synchronized String buildPgn() {
        if (outcome == null) {
            return "";
        }
        return chessEngine.buildPgn(
                new PgnMetadata(
                        matchName,
                        "ChessLAN",
                        startedAt,
                        whitePlayer.displayName(),
                        blackPlayer.displayName(),
                        outcome.result(),
                        outcome.terminationReason(),
                        initialFen,
                        timeControl
                ),
                moves
        );
    }

    private GameOutcome concludeTimeout(PieceColor flaggedColor) {
        PieceColor opponent = flaggedColor.opposite();
        boolean opponentHasMate = chessEngine.hasSufficientMatingMaterial(currentState.fen(), opponent);
        GameOutcome timeoutOutcome;
        if (opponentHasMate) {
            GameResult result = opponent == PieceColor.WHITE ? GameResult.WHITE_WIN : GameResult.BLACK_WIN;
            timeoutOutcome = new GameOutcome(result, TerminationReason.TIME_OUT, opponent);
        } else {
            timeoutOutcome = new GameOutcome(GameResult.DRAW, TerminationReason.TIME_OUT_INSUFFICIENT_MATERIAL, null);
        }
        conclude(timeoutOutcome);
        return timeoutOutcome;
    }

    private void conclude(GameOutcome finalOutcome) {
        clock.stop();
        this.status = SessionStatus.FINISHED;
        this.outcome = finalOutcome;
        this.endedAt = Instant.now();
        this.pendingDrawOfferBy = null;
    }

    private static GameOutcome evaluateBoardEnd(ChessPositionState state, PieceColor moverColor) {
        if (state.checkmate()) {
            GameResult result = moverColor == PieceColor.WHITE ? GameResult.WHITE_WIN : GameResult.BLACK_WIN;
            return new GameOutcome(result, TerminationReason.CHECKMATE, moverColor);
        }
        if (state.stalemate()) {
            return new GameOutcome(GameResult.DRAW, TerminationReason.STALEMATE, null);
        }
        if (state.insufficientMaterial()) {
            return new GameOutcome(GameResult.DRAW, TerminationReason.INSUFFICIENT_MATERIAL, null);
        }
        if (state.threefoldRepetition()) {
            return new GameOutcome(GameResult.DRAW, TerminationReason.THREEFOLD_REPETITION, null);
        }
        if (state.fiftyMoveRule()) {
            return new GameOutcome(GameResult.DRAW, TerminationReason.FIFTY_MOVE_RULE, null);
        }
        return null;
    }

    public UUID matchId() { return matchId; }
    public String matchName() { return matchName; }
    public ParticipantInfo whitePlayer() { return whitePlayer; }
    public ParticipantInfo blackPlayer() { return blackPlayer; }
    public String initialFen() { return initialFen; }
    public TimeControl timeControl() { return timeControl; }
    public synchronized ChessClock.ClockSnapshot clockSnapshot() { return clock.snapshot(); }
    public synchronized ChessPositionState currentState() { return currentState; }
    public synchronized List<MoveRecord> moves() { return List.copyOf(moves); }
    public synchronized int moveCount() { return moves.size(); }
    public synchronized PieceColor pendingDrawOfferBy() { return pendingDrawOfferBy; }
    public synchronized SessionStatus status() { return status; }
    public synchronized GameOutcome outcome() { return outcome; }
    public synchronized Instant endedAt() { return endedAt; }

    public record MoveOutcome(
            boolean accepted,
            String reasonCode,
            String errorMessage,
            MoveRecord moveRecord,
            ChessPositionState nextState,
            GameOutcome gameOutcome
    ) {
        static MoveOutcome accepted(MoveRecord move, ChessPositionState state, GameOutcome outcome) {
            return new MoveOutcome(true, null, null, move, state, outcome);
        }

        static MoveOutcome rejected(String code, String message) {
            return new MoveOutcome(false, code, message, null, null, null);
        }

        static MoveOutcome rejected(String code, String message, GameOutcome timeoutOutcome) {
            return new MoveOutcome(false, code, message, null, null, timeoutOutcome);
        }
    }

    public record DrawOfferAttempt(boolean valid, PieceColor offeredBy, int atPly, String errorMessage) {
        static DrawOfferAttempt accepted(PieceColor by, int ply) {
            return new DrawOfferAttempt(true, by, ply, null);
        }

        static DrawOfferAttempt rejected(String message) {
            return new DrawOfferAttempt(false, null, -1, message);
        }
    }

    public record DrawResolution(boolean valid, boolean agreed, GameOutcome outcome, String errorMessage) {
        static DrawResolution agreed(GameOutcome outcome) {
            return new DrawResolution(true, true, outcome, null);
        }

        static DrawResolution declined() {
            return new DrawResolution(true, false, null, null);
        }

        static DrawResolution invalid(String message) {
            return new DrawResolution(false, false, null, message);
        }
    }
}
