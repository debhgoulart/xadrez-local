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
}
