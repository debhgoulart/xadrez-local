package com.chesslan.infrastructure.chess;

import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.model.DomainEnums.TerminationReason;
import com.chesslan.domain.model.MoveRecord;
import com.chesslan.domain.model.TimeControl;
import com.chesslan.domain.rules.ChessEnginePort;
import com.chesslan.domain.rules.ChessPositionState;
import com.chesslan.domain.rules.LegalMoveOption;
import com.chesslan.domain.rules.MoveValidationResult;
import com.chesslan.domain.rules.PgnMetadata;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChessLibEngineAdapterTest {

    private ChessLibEngineAdapter engine;

    @BeforeEach
    void setUp() {
        engine = new ChessLibEngineAdapter();
    }

    @Test
    void createsInitialStateAndLegalMovesFromE2() {
        ChessPositionState initial = engine.createInitialState();
        assertEquals(ChessEnginePort.STANDARD_INITIAL_FEN, initial.fen());
        assertEquals(PieceColor.WHITE, initial.sideToMove());
        assertFalse(initial.inCheck());
        assertFalse(initial.isGameOver());

        List<LegalMoveOption> e2Moves = engine.legalMovesFrom(initial.fen(), "e2");
        assertEquals(2, e2Moves.size());
        assertTrue(e2Moves.stream().anyMatch(m -> m.toSquare().equals("e3")));
        assertTrue(e2Moves.stream().anyMatch(m -> m.toSquare().equals("e4")));
    }

    @Test
    void rejectsIllegalMove() {
        MoveValidationResult res = engine.applyMove(ChessEnginePort.STANDARD_INITIAL_FEN, "e2", "e5", null, List.of());
        assertFalse(res.legal());
        assertNotNull(res.errorMessage());
    }

    @Test
    void supportsCastlingShortAndLong() {
        // White can castle kingside and queenside
        String fen = "r3k2r/pppppppp/8/8/8/8/PPPPPPPP/R3K2R w KQkq - 0 1";
        MoveValidationResult kingside = engine.applyMove(fen, "e1", "g1", null, List.of());
        assertTrue(kingside.legal());
        assertEquals("O-O", kingside.san());
        assertEquals(Character.valueOf('R'), engine.pieceSymbolAt(kingside.nextState().fen(), "f1"));

        MoveValidationResult queenside = engine.applyMove(fen, "e1", "c1", null, List.of());
        assertTrue(queenside.legal());
        assertEquals("O-O-O", queenside.san());
        assertEquals(Character.valueOf('R'), engine.pieceSymbolAt(queenside.nextState().fen(), "d1"));
    }

    @Test
    void supportsEnPassantCapture() {
        String fen = "rnbqkbnr/ppp1pppp/8/3pP3/8/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 3";
        MoveValidationResult res = engine.applyMove(fen, "e5", "d6", null, List.of());
        assertTrue(res.legal());
        assertEquals("exd6", res.san());
        assertNull(engine.pieceSymbolAt(res.nextState().fen(), "d5"));
        assertEquals(Character.valueOf('P'), engine.pieceSymbolAt(res.nextState().fen(), "d6"));
    }

    @Test
    void supportsPawnPromotionWithExplicitPiece() {
        String fen = "4k3/P7/8/8/8/8/8/4K3 w - - 0 1";
        MoveValidationResult res = engine.applyMove(fen, "a7", "a8", PromotionPiece.KNIGHT, List.of());
        assertTrue(res.legal());
        assertEquals("a7a8n", res.uci());
        assertTrue(res.san().startsWith("a8=N"));
        assertEquals(Character.valueOf('N'), engine.pieceSymbolAt(res.nextState().fen(), "a8"));
    }

    @Test
    void detectsFoolsMateCheckAndCheckmate() {
        List<String> history = new ArrayList<>();
        String fen = ChessEnginePort.STANDARD_INITIAL_FEN;

        MoveValidationResult m1 = engine.applyMove(fen, "f2", "f3", null, history);
        assertTrue(m1.legal());
        history.add(m1.uci());
        fen = m1.nextState().fen();

        MoveValidationResult m2 = engine.applyMove(fen, "e7", "e5", null, history);
        assertTrue(m2.legal());
        history.add(m2.uci());
        fen = m2.nextState().fen();

        MoveValidationResult m3 = engine.applyMove(fen, "g2", "g4", null, history);
        assertTrue(m3.legal());
        history.add(m3.uci());
        fen = m3.nextState().fen();

        MoveValidationResult m4 = engine.applyMove(fen, "d8", "h4", null, history);
        assertTrue(m4.legal());
        assertTrue(m4.nextState().inCheck());
        assertEquals("e1", m4.nextState().kingSquareInCheck());
        assertTrue(m4.nextState().checkmate());
        assertTrue(m4.nextState().isGameOver());
    }

    @Test
    void detectsStalemateAndInsufficientMaterial() {
        // Black king trapped on h8 by White Queen f7 & King g6
        String stalemateFen = "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1";
        ChessPositionState stalemateState = engine.loadFromFen(stalemateFen);
        assertTrue(stalemateState.stalemate());
        assertFalse(stalemateState.checkmate());
        assertTrue(stalemateState.isGameOver());

        // K+B vs K
        String insuffFen = "8/8/8/4k3/8/8/3B4/4K3 w - - 0 1";
        ChessPositionState insuffState = engine.loadFromFen(insuffFen);
        assertTrue(insuffState.insufficientMaterial());
        assertTrue(insuffState.isGameOver());
    }

    @Test
    void detectsThreefoldRepetitionAndFiftyMoveRule() {
        List<String> history = new ArrayList<>();
        String fen = ChessEnginePort.STANDARD_INITIAL_FEN;
        String[][] cycle = {
                {"g1", "f3"}, {"g8", "f6"},
                {"f3", "g1"}, {"f6", "g8"},
                {"g1", "f3"}, {"g8", "f6"},
                {"f3", "g1"}, {"f6", "g8"}
        };
        ChessPositionState lastState = null;
        for (String[] mv : cycle) {
            MoveValidationResult res = engine.applyMove(fen, mv[0], mv[1], null, history);
            assertTrue(res.legal());
            history.add(res.uci());
            fen = res.nextState().fen();
            lastState = res.nextState();
        }
        assertNotNull(lastState);
        assertTrue(lastState.threefoldRepetition());
        assertTrue(lastState.isGameOver());

        // 50-move rule (halfmove clock = 100)
        String fiftyFen = "8/8/8/8/4k3/8/4R3/4K3 w - - 100 80";
        ChessPositionState fiftyState = engine.loadFromFen(fiftyFen);
        assertTrue(fiftyState.fiftyMoveRule());
        assertTrue(fiftyState.isGameOver());
    }

    @Test
    void buildsValidPgnWithTagsAndMoves() {
        List<MoveRecord> moves = List.of(
                new MoveRecord(1, "e2e4", "e4", "e2", "e4", null, "fen1", false, Instant.now()),
                new MoveRecord(2, "e7e5", "e5", "e7", "e5", null, "fen2", false, Instant.now()),
                new MoveRecord(3, "g1f3", "Nf3", "g1", "f3", null, "fen3", false, Instant.now())
        );
        PgnMetadata metadata = new PgnMetadata(
                "Partida Teste",
                "ChessLAN",
                Instant.parse("2026-11-29T20:00:00Z"),
                "Alice",
                "Bob",
                GameResult.WHITE_WIN,
                TerminationReason.RESIGNATION,
                ChessEnginePort.STANDARD_INITIAL_FEN
        );
        String pgn = engine.buildPgn(metadata, moves);
        assertTrue(pgn.contains("[Event \"Partida Teste\"]"));
        assertTrue(pgn.contains("[White \"Alice\"]"));
        assertTrue(pgn.contains("[Black \"Bob\"]"));
        assertTrue(pgn.contains("[Result \"1-0\"]"));
        assertTrue(pgn.contains("[TimeControl \"-\"]"));
        assertTrue(pgn.contains("[Termination \"normal\"]"));
        assertTrue(pgn.contains("1. e4 e5 2. Nf3 1-0"));

        PgnMetadata blitzMeta = new PgnMetadata(
                "Partida Blitz",
                "ChessLAN",
                Instant.parse("2026-11-29T20:00:00Z"),
                "Alice",
                "Bob",
                GameResult.WHITE_WIN,
                TerminationReason.TIME_OUT,
                ChessEnginePort.STANDARD_INITIAL_FEN,
                TimeControl.blitz(3, 2)
        );
        String blitzPgn = engine.buildPgn(blitzMeta, moves);
        assertTrue(blitzPgn.contains("[TimeControl \"180+2\"]"));
        assertTrue(blitzPgn.contains("[Termination \"time forfeit\"]"));
    }

    @Test
    void checksSingleSideFideMatingMaterialAccurately() {
        // Bare King vs King+Queen
        String kVsKq = "4k3/8/8/8/8/8/3Q4/4K3 w - - 0 1";
        assertFalse(engine.hasSufficientMatingMaterial(kVsKq, PieceColor.BLACK));
        assertTrue(engine.hasSufficientMatingMaterial(kVsKq, PieceColor.WHITE));

        // K+B vs K and K+N vs K -> false
        assertFalse(engine.hasSufficientMatingMaterial("4k3/8/8/8/8/8/3B4/4K3 w - - 0 1", PieceColor.WHITE));
        assertFalse(engine.hasSufficientMatingMaterial("4k3/8/8/8/8/8/3N4/4K3 w - - 0 1", PieceColor.WHITE));

        // K+P, K+R, K+B+N -> true
        assertTrue(engine.hasSufficientMatingMaterial("4k3/8/8/8/8/8/3P4/4K3 w - - 0 1", PieceColor.WHITE));
        assertTrue(engine.hasSufficientMatingMaterial("4k3/8/8/8/8/8/3R4/4K3 w - - 0 1", PieceColor.WHITE));
        assertTrue(engine.hasSufficientMatingMaterial("4k3/8/8/8/8/8/2BN4/4K3 w - - 0 1", PieceColor.WHITE));
    }
}
