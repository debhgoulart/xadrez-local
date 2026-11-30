package com.chesslan.infrastructure.network.protocol;

import com.chesslan.domain.model.PlayerProfile;
import com.chesslan.infrastructure.network.protocol.ProtocolPayloads.ClockSyncPayload;
import com.chesslan.infrastructure.network.protocol.ProtocolPayloads.HelloPayload;
import com.chesslan.infrastructure.network.protocol.ProtocolPayloads.MoveRequestPayload;

import java.util.EnumSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validates protocol version, sender permissions, and payload structure.
 */
public final class ProtocolValidator {

    public enum SenderRole {
        HOST,
        CLIENT
    }

    private static final Pattern SQUARE_PATTERN = Pattern.compile("^[a-h][1-8]$");

    private static final Set<MessageType> CLIENT_ALLOWED = EnumSet.of(
            MessageType.HELLO,
            MessageType.MOVE_REQUEST,
            MessageType.DRAW_OFFER,
            MessageType.DRAW_RESPONSE,
            MessageType.RESIGN,
            MessageType.PING,
            MessageType.PONG
    );

    private static final Set<MessageType> HOST_ALLOWED = EnumSet.of(
            MessageType.WELCOME,
            MessageType.JOIN_REJECTED,
            MessageType.MOVE_ACCEPTED,
            MessageType.MOVE_REJECTED,
            MessageType.CLOCK_SYNC,
            MessageType.DRAW_OFFER,
            MessageType.DRAW_RESPONSE,
            MessageType.GAME_ENDED,
            MessageType.PING,
            MessageType.PONG,
            MessageType.ERROR
    );

    public void validateEnvelope(MessageEnvelope envelope, SenderRole expectedSender) {
        if (envelope == null || envelope.type() == null) {
            throw new ProtocolException("INVALID_FORMAT", "Envelope inválido.");
        }
        if (envelope.protocolVersion() != MessageEnvelope.CURRENT_PROTOCOL_VERSION) {
            throw new ProtocolException("PROTOCOL_MISMATCH",
                    "Versão de protocolo incompatível: " + envelope.protocolVersion());
        }
        Set<MessageType> allowed = expectedSender == SenderRole.CLIENT ? CLIENT_ALLOWED : HOST_ALLOWED;
        if (!allowed.contains(envelope.type())) {
            throw new ProtocolException("UNAUTHORIZED",
                    "Tipo de mensagem não permitido para " + expectedSender + ": " + envelope.type());
        }
    }

    public void validateHello(HelloPayload hello) {
        if (hello == null || hello.playerId() == null) {
            throw new ProtocolException("INVALID_HELLO", "Identificação do jogador ausente.");
        }
        try {
            PlayerProfile.validateAndNormalizeDisplayName(hello.displayName());
        } catch (IllegalArgumentException e) {
            throw new ProtocolException("INVALID_HELLO", e.getMessage(), e);
        }
    }

    public void validateMoveRequest(MoveRequestPayload req) {
        if (req == null || req.matchId() == null || req.expectedPly() < 0) {
            throw new ProtocolException("INVALID_FORMAT", "Solicitação de movimento incompleta.");
        }
        if (req.from() == null || !SQUARE_PATTERN.matcher(req.from()).matches()
                || req.to() == null || !SQUARE_PATTERN.matcher(req.to()).matches()) {
            throw new ProtocolException("INVALID_FORMAT", "Coordenadas de tabuleiro inválidas.");
        }
    }

    public void validateClockSync(ClockSyncPayload payload) {
        if (payload == null || payload.matchId() == null
                || payload.whiteRemainingMs() < 0L || payload.blackRemainingMs() < 0L) {
            throw new ProtocolException("INVALID_FORMAT", "Sincronização de relógio inválida.");
        }
    }
}
