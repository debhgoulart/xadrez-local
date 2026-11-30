package com.chesslan.infrastructure.network.protocol;

import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.model.DomainEnums.TerminationReason;
import com.chesslan.domain.model.DomainEnums.TimeControlCategory;
import com.chesslan.domain.model.TimeControl;

import java.time.Instant;
import java.util.UUID;

/**
 * Explicit JSON payload DTOs for v2 protocol (no Java native serialization).
 */
public final class ProtocolPayloads {

    private ProtocolPayloads() {
    }

    public record WireParticipant(UUID playerId, String displayName) {
    }

    public record WireTimeControl(
            TimeControlCategory category,
            int initialTimeSeconds,
            int incrementSeconds,
            String label
    ) {
        public static WireTimeControl fromDomain(TimeControl tc) {
            TimeControl safe = tc != null ? tc : TimeControl.noClock();
            return new WireTimeControl(
                    safe.category(),
                    safe.initialTimeSeconds(),
                    safe.incrementSeconds(),
                    safe.label());
        }

        public TimeControl toDomain() {
            if (category == null) {
                return TimeControl.noClock();
            }
            return new TimeControl(category, initialTimeSeconds, incrementSeconds, label);
        }
    }

    public record HelloPayload(UUID playerId, String displayName, String clientAppVersion) {
    }

    public record WelcomePayload(
            UUID matchId,
            String matchName,
            WireParticipant whitePlayer,
            WireParticipant blackPlayer,
            String initialFen,
            WireTimeControl timeControl
    ) {
    }

    public record JoinRejectedPayload(String code, String reason) {
    }

    public record MoveRequestPayload(
            UUID matchId,
            int expectedPly,
            String from,
            String to,
            PromotionPiece promotion
    ) {
    }

    public record MoveAcceptedPayload(
            UUID matchId,
            int plyIndex,
            String from,
            String to,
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

    public record ClockSyncPayload(
            UUID matchId,
            long whiteRemainingMs,
            long blackRemainingMs,
            PieceColor runningColor,
            boolean whiteClockStarted,
            boolean blackClockStarted,
            long seq
    ) {
    }

    public record MoveRejectedPayload(UUID matchId, String reasonCode, String message) {
    }

    public record DrawOfferPayload(UUID matchId, PieceColor offeredByColor, int atPly) {
    }

    public record DrawResponsePayload(UUID matchId, boolean accepted, PieceColor respondingColor) {
    }

    public record ResignPayload(UUID matchId, PieceColor resigningColor) {
    }

    public record GameEndedPayload(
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

    public record PingPongPayload(long seq) {
    }

    public record ErrorPayload(String code, String message) {
    }

    public record LobbyBeaconPayload(
            int protocolVersion,
            MessageType type,
            UUID lobbyId,
            String matchName,
            String hostName,
            ColorPreference hostColorPreference,
            WireTimeControl timeControl,
            String advertisedIp,
            int tcpPort
    ) {
    }
}
