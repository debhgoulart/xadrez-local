package com.chesslan.infrastructure.network.protocol;

import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.infrastructure.network.protocol.ProtocolPayloads.ClockSyncPayload;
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
    void roundTripsFramedEnvelopeWithProtocolV2AndClockSync() throws IOException {
        HelloPayload hello = new HelloPayload(UUID.randomUUID(), "Ana", "0.1.0");
        MessageEnvelope envelope = codec.wrap(MessageType.HELLO, hello);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        codec.writeFrame(out, envelope);

        MessageEnvelope decoded = codec.readFrame(new ByteArrayInputStream(out.toByteArray()));
        assertEquals(2, decoded.protocolVersion());
        assertEquals(MessageType.HELLO, decoded.type());
        HelloPayload decodedPayload = codec.unwrap(decoded, HelloPayload.class);
        assertEquals("Ana", decodedPayload.displayName());
        assertEquals(hello.playerId(), decodedPayload.playerId());

        UUID matchId = UUID.randomUUID();
        ClockSyncPayload sync = new ClockSyncPayload(matchId, 175_200L, 180_000L, PieceColor.WHITE, true, true, 4L);
        MessageEnvelope syncEnv = codec.wrap(MessageType.CLOCK_SYNC, sync);
        validator.validateEnvelope(syncEnv, ProtocolValidator.SenderRole.HOST);

        ByteArrayOutputStream syncOut = new ByteArrayOutputStream();
        codec.writeFrame(syncOut, syncEnv);
        MessageEnvelope decodedSync = codec.readFrame(new ByteArrayInputStream(syncOut.toByteArray()));
        ClockSyncPayload decodedSyncPayload = codec.unwrap(decodedSync, ClockSyncPayload.class);
        assertEquals(175_200L, decodedSyncPayload.whiteRemainingMs());
        assertEquals(PieceColor.WHITE, decodedSyncPayload.runningColor());
        assertEquals(4L, decodedSyncPayload.seq());
        validator.validateClockSync(decodedSyncPayload);
    }

    @Test
    void enforcesHostOnlyPermissionForClockSyncAndRejectsNegativeBalances() {
        MessageEnvelope syncEnv = codec.wrap(
                MessageType.CLOCK_SYNC,
                new ClockSyncPayload(UUID.randomUUID(), 1000L, 1000L, PieceColor.WHITE, true, true, 1L)
        );
        ProtocolException ex = assertThrows(ProtocolException.class,
                () -> validator.validateEnvelope(syncEnv, ProtocolValidator.SenderRole.CLIENT));
        assertEquals("UNAUTHORIZED", ex.errorCode());

        ClockSyncPayload invalid = new ClockSyncPayload(UUID.randomUUID(), -1L, 1000L, PieceColor.WHITE, true, true, 1L);
        assertThrows(ProtocolException.class, () -> validator.validateClockSync(invalid));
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
    void rejectsLegacyV1ProtocolVersionAndInvalidSquares() throws IOException {
        String v1Json = """
                {"protocolVersion":1,"type":"HELLO","messageId":"%s","timestamp":"2026-11-29T20:00:00Z","payload":{}}
                """.formatted(UUID.randomUUID());
        byte[] bytes = v1Json.getBytes(StandardCharsets.UTF_8);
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
