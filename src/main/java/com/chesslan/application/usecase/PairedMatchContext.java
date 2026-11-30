package com.chesslan.application.usecase;

import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.ParticipantInfo;
import com.chesslan.domain.model.TimeControl;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable pairing context handed to ActiveMatchUseCase once host and client handshake completes.
 */
public record PairedMatchContext(
        UUID matchId,
        String matchName,
        boolean hostRole,
        PieceColor localColor,
        ParticipantInfo whitePlayer,
        ParticipantInfo blackPlayer,
        String initialFen,
        TimeControl timeControl
) {
    public PairedMatchContext {
        Objects.requireNonNull(matchId, "matchId must not be null");
        Objects.requireNonNull(matchName, "matchName must not be null");
        Objects.requireNonNull(localColor, "localColor must not be null");
        Objects.requireNonNull(whitePlayer, "whitePlayer must not be null");
        Objects.requireNonNull(blackPlayer, "blackPlayer must not be null");
        Objects.requireNonNull(initialFen, "initialFen must not be null");
        timeControl = timeControl != null ? timeControl : TimeControl.noClock();
    }
}
