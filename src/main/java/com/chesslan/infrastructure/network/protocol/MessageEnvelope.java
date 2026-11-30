package com.chesslan.infrastructure.network.protocol;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * Versioned wire envelope for all TCP messages.
 */
public record MessageEnvelope(
        int protocolVersion,
        MessageType type,
        UUID messageId,
        Instant timestamp,
        JsonNode payload
) {
    public static final int CURRENT_PROTOCOL_VERSION = 2;
}
