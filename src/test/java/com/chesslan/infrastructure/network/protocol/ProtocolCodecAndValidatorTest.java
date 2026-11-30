package com.chesslan.infrastructure.network.protocol;

import com.chesslan.infrastructure.network.protocol.ProtocolPayloads.HelloPayload;
import com.chesslan.infrastructure.network.protocol.ProtocolPayloads.MoveRequestPayload;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProtocolCodecAndValidatorTest {

    private final JsonFrameCodec codec = new JsonFrameCodec();
    private final ProtocolValidator validator = new ProtocolValidator();

    @Test
    void roundTripsFramedEnvelope() throws IOException {
        HelloPayload hello = new HelloPayload(UUID.randomUUID(), "Ana", "0.1.0");
        MessageEnvelope envelope = codec.wrap(MessageType.HELLO, hello);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        codec.writeFrame(out, envelope);

        MessageEnvelope decoded = codec.readFrame(new ByteArrayInputStream(out.toByteArray()));
        assertEquals(1, decoded.protocolVersion());
        assertEquals(MessageType.HELLO, decoded.type());
        HelloPayload decodedPayload = codec.unwrap(decoded, HelloPayload.class);
        assertEquals("Ana", decodedPayload.displayName());
        assertEquals(hello.playerId(), decodedPayload.playerId());
    }

    @Test
    void rejectsOversizedFrameBeforeAllocatingPayload() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(out);
        dos.writeInt(JsonFrameCodec.MAX_FRAME_BYTES + 1);
        dos.writeBytes("{}");

        assertThrows(ProtocolException.class,
                () -> codec.readFrame(new ByteArrayInputStream(out.toByteArray())));
    }

    @Test
    void rejectsIncompatibleProtocolVersionAndInvalidSquares() throws IOException {
        String badJson = """
                {"protocolVersion":2,"type":"HELLO","messageId":"%s","timestamp":"2026-11-29T20:00:00Z","payload":{}}
                """.formatted(UUID.randomUUID());
        byte[] bytes = badJson.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(out);
        dos.writeInt(bytes.length);
        dos.write(bytes);

        MessageEnvelope envelope = codec.readFrame(new ByteArrayInputStream(out.toByteArray()));
        ProtocolException ex = assertThrows(ProtocolException.class,
                () -> validator.validateEnvelope(envelope, ProtocolValidator.SenderRole.CLIENT));
        assertEquals("PROTOCOL_MISMATCH", ex.errorCode());

        MoveRequestPayload invalidSquareMove = new MoveRequestPayload(UUID.randomUUID(), 0, "z9", "e4", null);
        assertThrows(ProtocolException.class, () -> validator.validateMoveRequest(invalidSquareMove));
    }
}
