package com.chesslan.application.port;

import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.model.DomainEnums.TerminationReason;
import com.chesslan.domain.model.ParticipantInfo;
import com.chesslan.domain.model.TimeControl;

import java.time.Instant;
import java.util.UUID;

/**
 * Application-level transport messages decouple use cases from wire DTOs and Jackson.
 */
public final class TransportSignals {

    private TransportSignals() {
    }

    public record ClientHello(UUID playerId, String displayName, String clientAppVersion) {
    }

    public record WelcomePacket(
            UUID matchId,
            String matchName,
            ParticipantInfo whitePlayer,
            ParticipantInfo blackPlayer,
            String initialFen,
            TimeControl timeControl
    ) {
    }

    public record JoinRejectedPacket(String code, String reason) {
    }

    public record MoveRequestPacket(
            UUID matchId,
            int expectedPly,
            String fromSquare,
            String toSquare,
            PromotionPiece promotion
    ) {
    }

    public record MoveAcceptedPacket(
            UUID matchId,
            int plyIndex,
            String fromSquare,
            String toSquare,
            String uci,
            String san,
            PromotionPiece promotion,
            String fenAfter,
            PieceColor sideToMove,
            boolean isCheck,
            long whiteRemainingMs,
            long blackRemainingMs,
            boolean whiteClockStarted,
            boolean blackClockStarted
    ) {
    }

    public record ClockSyncPacket(
            UUID matchId,
            long whiteRemainingMs,
            long blackRemainingMs,
            PieceColor runningColor,
            boolean whiteClockStarted,
            boolean blackClockStarted,
            long seq
    ) {
    }

    public record MoveRejectedPacket(UUID matchId, String reasonCode, String message) {
    }

    public record DrawOfferPacket(UUID matchId, PieceColor offeredByColor, int atPly) {
    }

    public record DrawResponsePacket(UUID matchId, boolean accepted, PieceColor respondingColor) {
    }

    public record ResignPacket(UUID matchId, PieceColor resigningColor) {
    }

    public record GameEndedPacket(
            UUID matchId,
            GameResult result,
            TerminationReason terminationReason,
            PieceColor winnerColor,
            String pgnText,
            int moveCount,
            Instant endedAt,
            long whiteRemainingMs,
            long blackRemainingMs
    ) {
    }
}
