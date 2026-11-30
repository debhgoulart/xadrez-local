package com.chesslan.domain.rules;

import com.chesslan.domain.model.DomainEnums.PromotionPiece;

import java.util.Objects;

/**
 * Legal destination option from a source square.
 */
public record LegalMoveOption(
        String fromSquare,
        String toSquare,
        PromotionPiece promotionPiece,
        boolean isCapture,
        boolean isPromotion
) {
    public LegalMoveOption {
        Objects.requireNonNull(fromSquare, "fromSquare must not be null");
        Objects.requireNonNull(toSquare, "toSquare must not be null");
    }
}
