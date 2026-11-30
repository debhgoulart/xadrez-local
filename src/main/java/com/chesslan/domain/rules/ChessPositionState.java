package com.chesslan.domain.rules;

import com.chesslan.domain.model.DomainEnums.PieceColor;

import java.util.Objects;

/**
 * Snapshot of a chess position for domain/UI evaluation without exposing chesslib internals.
 */
public record ChessPositionState(
        String fen,
        PieceColor sideToMove,
        boolean inCheck,
        String kingSquareInCheck,
        boolean checkmate,
        boolean stalemate,
        boolean insufficientMaterial,
        boolean threefoldRepetition,
        boolean fiftyMoveRule
) {
    public ChessPositionState {
        Objects.requireNonNull(fen, "fen must not be null");
        Objects.requireNonNull(sideToMove, "sideToMove must not be null");
    }

    public boolean isGameOver() {
        return checkmate || stalemate || insufficientMaterial || threefoldRepetition || fiftyMoveRule;
    }
}
