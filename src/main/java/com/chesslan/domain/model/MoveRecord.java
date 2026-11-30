package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.PromotionPiece;

import java.time.Instant;
import java.util.Objects;

/**
 * Single half-move (ply) recorded in an active or stored match.
 */
public record MoveRecord(
        int plyIndex,
        String uci,
        String san,
        String fromSquare,
        String toSquare,
        PromotionPiece promotionPiece,
        String fenAfter,
        boolean isCheck,
        Instant playedAt
) {
    public MoveRecord {
        if (plyIndex < 1) {
            throw new IllegalArgumentException("plyIndex must be >= 1");
        }
        Objects.requireNonNull(uci, "uci must not be null");
        Objects.requireNonNull(san, "san must not be null");
        Objects.requireNonNull(fromSquare, "fromSquare must not be null");
        Objects.requireNonNull(toSquare, "toSquare must not be null");
        Objects.requireNonNull(fenAfter, "fenAfter must not be null");
        playedAt = playedAt != null ? playedAt : Instant.now();
    }
}
