package com.chesslan.domain.rules;

import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.model.MoveRecord;

import java.util.List;

/**
 * Domain boundary over official chess rules, FEN, and PGN generation.
 */
public interface ChessEnginePort {

    String STANDARD_INITIAL_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    ChessPositionState createInitialState();

    ChessPositionState loadFromFen(String fen);

    List<LegalMoveOption> legalMovesFrom(String fen, String fromSquare);

    MoveValidationResult applyMove(
            String currentFen,
            String fromSquare,
            String toSquare,
            PromotionPiece promotion,
            List<String> uciHistory
    );

    /**
     * Parses a single board square piece symbol for UI rendering:
     * e.g. 'P','N','B','R','Q','K' for White, 'p','n','b','r','q','k' for Black, or null if empty.
     */
    Character pieceSymbolAt(String fen, String square);

    PieceColor sideToMove(String fen);

    boolean hasSufficientMatingMaterial(String fen, PieceColor side);

    String buildPgn(PgnMetadata metadata, List<MoveRecord> moves);
}
