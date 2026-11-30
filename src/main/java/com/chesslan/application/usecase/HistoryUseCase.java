package com.chesslan.application.usecase;

import com.chesslan.application.port.MatchRepository;
import com.chesslan.application.port.MatchRepository.MatchSummary;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.GameSession;
import com.chesslan.domain.model.StoredMatch;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages idempotent match persistence (>= 1 move rule) and offline history/replay retrieval.
 */
public final class HistoryUseCase {

    private final MatchRepository matchRepository;

    public HistoryUseCase(MatchRepository matchRepository) {
        this.matchRepository = Objects.requireNonNull(matchRepository, "matchRepository must not be null");
    }

    public boolean saveFinishedMatchIfPlayed(GameSession session, PieceColor localPlayerColor, String authoritativePgn) {
        Objects.requireNonNull(session, "session must not be null");
        Objects.requireNonNull(localPlayerColor, "localPlayerColor must not be null");

        if (session.moveCount() < 1) {
            return false;
        }
        StoredMatch stored = session.toStoredMatch(localPlayerColor, authoritativePgn);
        if (stored == null) {
            return false;
        }
        matchRepository.saveIdempotent(stored);
        return true;
    }

    public List<MatchSummary> listMatches() {
        return matchRepository.findAllOrderedByDateDesc();
    }

    public Optional<StoredMatch> loadMatchForReplay(UUID matchId) {
        return matchRepository.findById(matchId);
    }
}
