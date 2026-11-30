package com.chesslan.infrastructure.network.protocol;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * 4-byte big-endian length-prefixed UTF-8 JSON framing codec (max 64 KiB per frame).
 */
public final class JsonFrameCodec {

    public static final int MAX_FRAME_BYTES = 65_536;
    private final ObjectMapper mapper;

    public JsonFrameCodec() {
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    public MessageEnvelope wrap(MessageType type, Object payload) {
        JsonNode payloadNode = mapper.valueToTree(payload);
        return new MessageEnvelope(
                MessageEnvelope.CURRENT_PROTOCOL_VERSION,
                Objects.requireNonNull(type, "type must not be null"),
                UUID.randomUUID(),
                Instant.now(),
                payloadNode
        );
    }

    public <T> T unwrap(MessageEnvelope envelope, Class<T> payloadType) {
        try {
            if (envelope.payload() == null || envelope.payload().isNull()) {
                throw new ProtocolException("INVALID_FORMAT", "Payload ausente para mensagem " + envelope.type());
            }
            return mapper.treeToValue(envelope.payload(), payloadType);
        } catch (ProtocolException e) {
            throw e;
        } catch (Exception e) {
            throw new ProtocolException("INVALID_FORMAT", "Payload inválido para " + envelope.type(), e);
        }
    }

    public void writeFrame(OutputStream out, MessageEnvelope envelope) throws IOException {
        byte[] jsonBytes = mapper.writeValueAsBytes(envelope);
        if (jsonBytes.length > MAX_FRAME_BYTES) {
            throw new ProtocolException("PAYLOAD_TOO_LARGE", "Frame excede limite de " + MAX_FRAME_BYTES + " bytes");
        }
        DataOutputStream dos = new DataOutputStream(out);
        dos.writeInt(jsonBytes.length);
        dos.write(jsonBytes);
        dos.flush();
    }

    public MessageEnvelope readFrame(InputStream in) throws IOException {
        DataInputStream dis = new DataInputStream(in);
        int length;
        try {
            length = dis.readInt();
        } catch (EOFException e) {
            return null;
        }
        if (length <= 0 || length > MAX_FRAME_BYTES) {
            throw new ProtocolException("PAYLOAD_TOO_LARGE", "Tamanho de frame inválido: " + length);
        }
        byte[] buffer = dis.readNBytes(length);
        if (buffer.length < length) {
            throw new EOFException("Stream encerrado antes de completar o frame");
        }
        try {
            MessageEnvelope envelope = mapper.readValue(new String(buffer, StandardCharsets.UTF_8), MessageEnvelope.class);
            if (envelope == null || envelope.type() == null) {
                throw new ProtocolException("INVALID_FORMAT", "Envelope JSON sem tipo");
            }
            return envelope;
        } catch (ProtocolException e) {
            throw e;
        } catch (Exception e) {
            throw new ProtocolException("INVALID_FORMAT", "JSON malformado na rede", e);
        }
    }

    public byte[] serializeBeacon(ProtocolPayloads.LobbyBeaconPayload beacon) throws IOException {
        return mapper.writeValueAsBytes(beacon);
    }

    public ProtocolPayloads.LobbyBeaconPayload deserializeBeacon(byte[] data, int length) throws IOException {
        return mapper.readValue(data, 0, length, ProtocolPayloads.LobbyBeaconPayload.class);
    }
}
