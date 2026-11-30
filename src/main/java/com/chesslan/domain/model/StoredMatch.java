package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.TerminationReason;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Local independent persisted copy of a finished match (with >= 1 move played).
 */
public record StoredMatch(
        UUID matchId,
        String matchName,
        PieceColor localPlayerColor,
        String whitePlayerName,
        String blackPlayerName,
        GameResult result,
        TerminationReason terminationReason,
        String initialFen,
        String pgnText,
        int moveCount,
        Instant startedAt,
        Instant endedAt,
        List<MoveRecord> moves,
        TimeControl timeControl
) {
    public StoredMatch(
            UUID matchId,
            String matchName,
            PieceColor localPlayerColor,
            String whitePlayerName,
            String blackPlayerName,
            GameResult result,
            TerminationReason terminationReason,
            String initialFen,
            String pgnText,
            int moveCount,
            Instant startedAt,
            Instant endedAt,
            List<MoveRecord> moves
    ) {
        this(matchId, matchName, localPlayerColor, whitePlayerName, blackPlayerName,
                result, terminationReason, initialFen, pgnText, moveCount, startedAt, endedAt,
                moves, TimeControl.noClock());
    }

    public StoredMatch {
        Objects.requireNonNull(matchId, "matchId must not be null");
        Objects.requireNonNull(matchName, "matchName must not be null");
        Objects.requireNonNull(localPlayerColor, "localPlayerColor must not be null");
        Objects.requireNonNull(whitePlayerName, "whitePlayerName must not be null");
        Objects.requireNonNull(blackPlayerName, "blackPlayerName must not be null");
        Objects.requireNonNull(result, "result must not be null");
        Objects.requireNonNull(terminationReason, "terminationReason must not be null");
        Objects.requireNonNull(initialFen, "initialFen must not be null");
        Objects.requireNonNull(pgnText, "pgnText must not be null");
        Objects.requireNonNull(startedAt, "startedAt must not be null");
        Objects.requireNonNull(endedAt, "endedAt must not be null");
        moves = List.copyOf(Objects.requireNonNull(moves, "moves must not be null"));
        timeControl = timeControl != null ? timeControl : TimeControl.noClock();
        if (moves.isEmpty() || moveCount < 1) {
            throw new IllegalArgumentException("StoredMatch requires at least 1 move");
        }
    }
}
