package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.SessionStatus;
import com.chesslan.domain.model.DomainEnums.TerminationReason;
import com.chesslan.domain.rules.ChessEnginePort;
import com.chesslan.infrastructure.chess.ChessLibEngineAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class GameSessionTest {

    private GameSession session;

    @BeforeEach
    void setUp() {
        ChessEnginePort engine = new ChessLibEngineAdapter();
        session = new GameSession(
                UUID.randomUUID(),
                "Sessão Teste",
                new ParticipantInfo(UUID.randomUUID(), "Brancas"),
                new ParticipantInfo(UUID.randomUUID(), "Pretas"),
                ChessEnginePort.STANDARD_INITIAL_FEN,
                Instant.now(),
                engine
        );
    }

    @Test
    void enforcesTurnOwnershipAndStalePly() {
        var wrongTurn = session.tryPlayMove(PieceColor.BLACK, 0, "e7", "e5", null);
        assertFalse(wrongTurn.accepted());
        assertEquals("NOT_YOUR_TURN", wrongTurn.reasonCode());

        var ok = session.tryPlayMove(PieceColor.WHITE, 0, "e2", "e4", null);
        assertTrue(ok.accepted());

        var stale = session.tryPlayMove(PieceColor.BLACK, 0, "e7", "e5", null);
        assertFalse(stale.accepted());
        assertEquals("STALE_PLY", stale.reasonCode());
    }

    @Test
    void managesDrawOfferCooldownAndMutualAgreement() {
        assertTrue(session.offerDraw(PieceColor.WHITE).valid());
        assertFalse(session.offerDraw(PieceColor.BLACK).valid());

        // Black declines
        var declined = session.respondDraw(PieceColor.BLACK, false);
        assertTrue(declined.valid());
        assertFalse(declined.agreed());
        assertEquals(SessionStatus.IN_PROGRESS, session.status());

        // Cannot re-offer on same ply
        assertFalse(session.offerDraw(PieceColor.WHITE).valid());

        // After a move, draw can be offered again and accepted
        assertTrue(session.tryPlayMove(PieceColor.WHITE, 0, "e2", "e4", null).accepted());
        assertTrue(session.offerDraw(PieceColor.BLACK).valid());
        var agreed = session.respondDraw(PieceColor.WHITE, true);
        assertTrue(agreed.valid());
        assertTrue(agreed.agreed());
        assertEquals(SessionStatus.FINISHED, session.status());
        assertEquals(GameResult.DRAW, session.outcome().result());
        assertEquals(TerminationReason.MUTUAL_AGREEMENT, session.outcome().terminationReason());
    }

    @Test
    void checkmatePreventsSubsequentResignFromChangingOutcome() {
        session.tryPlayMove(PieceColor.WHITE, 0, "f2", "f3", null);
        session.tryPlayMove(PieceColor.BLACK, 1, "e7", "e5", null);
        session.tryPlayMove(PieceColor.WHITE, 2, "g2", "g4", null);
        var mate = session.tryPlayMove(PieceColor.BLACK, 3, "d8", "h4", null);

        assertTrue(mate.accepted());
        assertNotNull(mate.gameOutcome());
        assertEquals(TerminationReason.CHECKMATE, mate.gameOutcome().terminationReason());

        GameOutcome afterResign = session.resign(PieceColor.WHITE);
        assertEquals(TerminationReason.CHECKMATE, afterResign.terminationReason());
        assertEquals(GameResult.BLACK_WIN, afterResign.result());
    }

    @Test
    void returnsNullStoredMatchWhenZeroMovesPlayed() {
        session.finishByDisconnect(PieceColor.WHITE);
        assertNull(session.toStoredMatch(PieceColor.WHITE, null));
    }

    @Test
    void detectsTimeoutConcludesMatchAndRejectsLateMoves() {
        AtomicLong nanos = new AtomicLong(0L);
        ChessEnginePort engine = new ChessLibEngineAdapter();
        GameSession timed = new GameSession(
                UUID.randomUUID(),
                "Bullet 1+2",
                new ParticipantInfo(UUID.randomUUID(), "Brancas"),
                new ParticipantInfo(UUID.randomUUID(), "Pretas"),
                ChessEnginePort.STANDARD_INITIAL_FEN,
                Instant.now(),
                engine,
                TimeControl.bullet(1, 2),
                nanos::get
        );

        assertTrue(timed.tryPlayMove(PieceColor.WHITE, 0, "e2", "e4", null).accepted());
        nanos.addAndGet(61_000_000_000L);

        // Late move by Black after clock hit zero must be rejected and end game by TIME_OUT
        var lateMove = timed.tryPlayMove(PieceColor.BLACK, 1, "e7", "e5", null);
        assertFalse(lateMove.accepted());
        assertEquals("TIME_OUT", lateMove.reasonCode());
        assertEquals(SessionStatus.FINISHED, timed.status());
        assertEquals(GameResult.WHITE_WIN, timed.outcome().result());
        assertEquals(TerminationReason.TIME_OUT, timed.outcome().terminationReason());
    }

    @Test
    void awardsDrawWhenTimeoutOccursAgainstBareKingInsufficientMaterial() {
        AtomicLong nanos = new AtomicLong(0L);
        ChessEnginePort engine = new ChessLibEngineAdapter();
        // White has K+Q, Black has bare King
        String kqVsK = "4k3/8/8/8/8/8/3Q4/4K3 w - - 0 1";
        GameSession timed = new GameSession(
                UUID.randomUUID(),
                "Endgame Timeout",
                new ParticipantInfo(UUID.randomUUID(), "Brancas"),
                new ParticipantInfo(UUID.randomUUID(), "Pretas"),
                kqVsK,
                Instant.now(),
                engine,
                TimeControl.bullet(1, 0),
                nanos::get
        );

        // White moves -> starts Black clock -> Black moves -> starts White clock -> White flags
        assertTrue(timed.tryPlayMove(PieceColor.WHITE, 0, "d2", "d3", null).accepted());
        assertTrue(timed.tryPlayMove(PieceColor.BLACK, 1, "e8", "f8", null).accepted());
        nanos.addAndGet(61_000_000_000L);

        GameOutcome outcome = timed.checkClockTimeout();
        assertNotNull(outcome);
        assertEquals(GameResult.DRAW, outcome.result());
        assertEquals(TerminationReason.TIME_OUT_INSUFFICIENT_MATERIAL, outcome.terminationReason());
        assertNull(outcome.winnerColor());
    }
}
