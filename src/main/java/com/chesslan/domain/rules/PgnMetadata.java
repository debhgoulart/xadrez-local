package com.chesslan.domain.rules;

import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.TerminationReason;
import com.chesslan.domain.model.TimeControl;

import java.time.Instant;
import java.util.Objects;

/**
 * Metadata tags required to build standard PGN output.
 */
public record PgnMetadata(
        String eventName,
        String siteName,
        Instant matchDate,
        String whitePlayerName,
        String blackPlayerName,
        GameResult result,
        TerminationReason terminationReason,
        String initialFen,
        TimeControl timeControl
) {
    public PgnMetadata(
            String eventName,
            String siteName,
            Instant matchDate,
            String whitePlayerName,
            String blackPlayerName,
            GameResult result,
            TerminationReason terminationReason,
            String initialFen
    ) {
        this(eventName, siteName, matchDate, whitePlayerName, blackPlayerName,
                result, terminationReason, initialFen, TimeControl.noClock());
    }

    public PgnMetadata {
        Objects.requireNonNull(eventName, "eventName must not be null");
        Objects.requireNonNull(siteName, "siteName must not be null");
        Objects.requireNonNull(matchDate, "matchDate must not be null");
        Objects.requireNonNull(whitePlayerName, "whitePlayerName must not be null");
        Objects.requireNonNull(blackPlayerName, "blackPlayerName must not be null");
        Objects.requireNonNull(result, "result must not be null");
        Objects.requireNonNull(terminationReason, "terminationReason must not be null");
        timeControl = timeControl != null ? timeControl : TimeControl.noClock();
    }
}
