package com.chesslan.application.usecase;

import com.chesslan.application.port.MatchRepository;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.GameSession;
import com.chesslan.domain.model.ParticipantInfo;
import com.chesslan.domain.rules.ChessEnginePort;
import com.chesslan.infrastructure.chess.ChessLibEngineAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HistoryUseCaseTest {

    @Mock
    private MatchRepository matchRepository;

    private HistoryUseCase useCase;
    private ChessEnginePort engine;

    @BeforeEach
    void setUp() {
        useCase = new HistoryUseCase(matchRepository);
        engine = new ChessLibEngineAdapter();
    }

    @Test
    void skipsSavingWhenZeroMovesPlayed() {
        GameSession emptySession = new GameSession(
                UUID.randomUUID(),
                "Sala Vazia",
                new ParticipantInfo(UUID.randomUUID(), "Brancas"),
                new ParticipantInfo(UUID.randomUUID(), "Pretas"),
                ChessEnginePort.STANDARD_INITIAL_FEN,
                Instant.now(),
                engine
        );
        emptySession.resign(PieceColor.WHITE);

        assertFalse(useCase.saveFinishedMatchIfPlayed(emptySession, PieceColor.WHITE, null));
        verify(matchRepository, never()).saveIdempotent(any());
    }

    @Test
    void savesFinishedMatchWhenAtLeastOneMovePlayed() {
        GameSession session = new GameSession(
                UUID.randomUUID(),
                "Sala Rápida",
                new ParticipantInfo(UUID.randomUUID(), "Brancas"),
                new ParticipantInfo(UUID.randomUUID(), "Pretas"),
                ChessEnginePort.STANDARD_INITIAL_FEN,
                Instant.now(),
                engine
        );
        assertTrue(session.tryPlayMove(PieceColor.WHITE, 0, "e2", "e4", null).accepted());
        session.resign(PieceColor.BLACK);

        assertTrue(useCase.saveFinishedMatchIfPlayed(session, PieceColor.BLACK, null));
        verify(matchRepository).saveIdempotent(any());
    }
}
