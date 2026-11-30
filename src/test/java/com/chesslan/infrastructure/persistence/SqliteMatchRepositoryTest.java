package com.chesslan.infrastructure.persistence;

import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.TerminationReason;
import com.chesslan.domain.model.MoveRecord;
import com.chesslan.domain.model.StoredMatch;
import com.chesslan.domain.model.TimeControl;
import com.chesslan.domain.rules.ChessEnginePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SqliteMatchRepositoryTest {

    private SqliteMatchRepository repository;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        SqliteConnectionFactory factory = new SqliteConnectionFactory(tempDir.resolve("chesslan.db"));
        new SqliteSchemaMigrator(factory).migrate();
        repository = new SqliteMatchRepository(factory);
    }

    @Test
    void savesMatchIdempotentlyAndLoadsOfflineReplayMoves() {
        UUID matchId = UUID.randomUUID();
        Instant start = Instant.parse("2026-11-29T18:00:00Z");
        Instant end = Instant.parse("2026-11-29T18:10:00Z");
        List<MoveRecord> moves = List.of(
                new MoveRecord(1, "e2e4", "e4", "e2", "e4", null, "fen1", false, start.plusSeconds(5)),
                new MoveRecord(2, "e7e5", "e5", "e7", "e5", null, "fen2", false, start.plusSeconds(10))
        );

        StoredMatch match = new StoredMatch(
                matchId,
                "Amistoso LAN",
                PieceColor.WHITE,
                "Carlos",
                "Ana",
                GameResult.DRAW,
                TerminationReason.MUTUAL_AGREEMENT,
                ChessEnginePort.STANDARD_INITIAL_FEN,
                "[Event \"Amistoso LAN\"]\n\n1. e4 e5 1/2-1/2\n",
                2,
                start,
                end,
                moves
        );

        repository.saveIdempotent(match);
        // Repeat save with identical match_id -> must be ignored without error or duplicate
        repository.saveIdempotent(match);

        var summaries = repository.findAllOrderedByDateDesc();
        assertEquals(1, summaries.size());
        assertEquals(matchId, summaries.getFirst().matchId());
        assertEquals(GameResult.DRAW, summaries.getFirst().result());

        var reloaded = repository.findById(matchId);
        assertTrue(reloaded.isPresent());
        assertEquals(2, reloaded.get().moves().size());
        assertEquals("e4", reloaded.get().moves().get(0).san());
        assertEquals("e5", reloaded.get().moves().get(1).san());
        assertEquals(PieceColor.WHITE, reloaded.get().localPlayerColor());
        assertEquals(TimeControl.noClock(), reloaded.get().timeControl());
    }

    @Test
    void persistsAndReloadsTimedMatchAndTimeOutTerminationReason() {
        UUID matchId = UUID.randomUUID();
        Instant start = Instant.parse("2026-11-29T19:00:00Z");
        Instant end = Instant.parse("2026-11-29T19:04:00Z");
        TimeControl blitz = TimeControl.blitz(3, 2);
        List<MoveRecord> moves = List.of(
                new MoveRecord(1, "e2e4", "e4", "e2", "e4", null, "fen1", false, start.plusSeconds(3))
        );

        StoredMatch timedMatch = new StoredMatch(
                matchId,
                "Blitz Valendo",
                PieceColor.BLACK,
                "Alice",
                "Bob",
                GameResult.BLACK_WIN,
                TerminationReason.TIME_OUT,
                ChessEnginePort.STANDARD_INITIAL_FEN,
                "[Event \"Blitz Valendo\"]\n[TimeControl \"180+2\"]\n[Termination \"time forfeit\"]\n\n1. e4 0-1\n",
                1,
                start,
                end,
                moves,
                blitz
        );

        repository.saveIdempotent(timedMatch);

        var summaries = repository.findAllOrderedByDateDesc();
        assertEquals(1, summaries.size());
        assertEquals(blitz, summaries.getFirst().timeControl());
        assertEquals(TerminationReason.TIME_OUT, summaries.getFirst().terminationReason());

        var reloaded = repository.findById(matchId).orElseThrow();
        assertEquals(blitz, reloaded.timeControl());
        assertEquals(TerminationReason.TIME_OUT, reloaded.terminationReason());
    }
}
