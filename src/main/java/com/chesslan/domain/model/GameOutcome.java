package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.TerminationReason;

import java.util.Objects;

/**
 * Final outcome of a concluded match.
 */
public record GameOutcome(
        GameResult result,
        TerminationReason terminationReason,
        PieceColor winnerColor
) {
    public GameOutcome {
        Objects.requireNonNull(result, "result must not be null");
        Objects.requireNonNull(terminationReason, "terminationReason must not be null");
        if (result == GameResult.DRAW && winnerColor != null) {
            throw new IllegalArgumentException("Draw outcome must not have a winnerColor");
        }
        if (result != GameResult.DRAW && winnerColor == null) {
            throw new IllegalArgumentException("Decisive outcome must specify winnerColor");
        }
    }
}
