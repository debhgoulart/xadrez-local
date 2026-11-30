package com.chesslan.application.port;

import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.TerminationReason;
import com.chesslan.domain.model.TimeControl;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Idempotent local persistence boundary for completed matches and offline replay.
 */
public interface MatchRepository {

    void saveIdempotent(com.chesslan.domain.model.StoredMatch match);

    List<MatchSummary> findAllOrderedByDateDesc();

    Optional<com.chesslan.domain.model.StoredMatch> findById(UUID matchId);

    record MatchSummary(
            UUID matchId,
            String matchName,
            PieceColor localPlayerColor,
            String whitePlayerName,
            String blackPlayerName,
            GameResult result,
            TerminationReason terminationReason,
            int moveCount,
            Instant endedAt,
            TimeControl timeControl
    ) {
        public MatchSummary {
            timeControl = timeControl != null ? timeControl : TimeControl.noClock();
        }
    }
}
