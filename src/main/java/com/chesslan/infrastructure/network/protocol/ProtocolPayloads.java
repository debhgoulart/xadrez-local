package com.chesslan.infrastructure.network.protocol;

import com.chesslan.domain.model.DomainEnums.ColorPreference;
import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.model.DomainEnums.TerminationReason;

import java.time.Instant;
import java.util.UUID;

/**
 * Explicit JSON payload DTOs for v1 protocol (no Java native serialization).
 */
public final class ProtocolPayloads {

    private ProtocolPayloads() {
    }

    public record WireParticipant(UUID playerId, String displayName) {
    }

    public record HelloPayload(UUID playerId, String displayName, String clientAppVersion) {
    }

    public record WelcomePayload(
            UUID matchId,
            String matchName,
            WireParticipant whitePlayer,
            WireParticipant blackPlayer,
            String initialFen,
            String timeControl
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
            boolean isCheck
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
            Instant endedAt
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
            String timeControl,
            String advertisedIp,
            int tcpPort
    ) {
    }
}
