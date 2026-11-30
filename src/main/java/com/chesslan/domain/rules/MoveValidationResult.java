package com.chesslan.domain.rules;

import com.chesslan.domain.model.DomainEnums.PromotionPiece;

import java.util.Objects;

/**
 * Outcome of validating and applying a move against official FIDE rules.
 */
public record MoveValidationResult(
        boolean legal,
        String errorMessage,
        String uci,
        String san,
        String fromSquare,
        String toSquare,
        PromotionPiece promotionPiece,
        ChessPositionState nextState
) {
    public static MoveValidationResult rejected(String errorMessage) {
        return new MoveValidationResult(false, Objects.requireNonNull(errorMessage), null, null, null, null, null, null);
    }

    public static MoveValidationResult accepted(
            String uci,
            String san,
            String fromSquare,
            String toSquare,
            PromotionPiece promotionPiece,
            ChessPositionState nextState
    ) {
        return new MoveValidationResult(true, null, uci, san, fromSquare, toSquare, promotionPiece, nextState);
    }
}
