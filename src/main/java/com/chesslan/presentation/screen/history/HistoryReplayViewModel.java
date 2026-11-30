package com.chesslan.presentation.screen.history;

import com.chesslan.application.port.MatchRepository.MatchSummary;
import com.chesslan.application.usecase.HistoryUseCase;
import com.chesslan.application.usecase.ProfileUseCase;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.MoveRecord;
import com.chesslan.domain.model.StoredMatch;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * MVVM ViewModel for offline match history listing and step-by-step replay.
 */
public final class HistoryReplayViewModel {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

    private final HistoryUseCase historyUseCase;
    private final ProfileUseCase profileUseCase;

    private final ObservableList<MatchSummary> matchSummaries = FXCollections.observableArrayList();
    private final ObjectProperty<MatchSummary> selectedSummary = new SimpleObjectProperty<>();
    private final ObjectProperty<StoredMatch> loadedMatch = new SimpleObjectProperty<>();
    private final IntegerProperty currentPly = new SimpleIntegerProperty(0);
    private final StringProperty headerTitle = new SimpleStringProperty("Selecione uma partida");
    private final StringProperty headerMeta = new SimpleStringProperty("");
    private final StringProperty plyIndicator = new SimpleStringProperty("Lance 0 / 0");

    public HistoryReplayViewModel(HistoryUseCase historyUseCase, ProfileUseCase profileUseCase) {
        this.historyUseCase = Objects.requireNonNull(historyUseCase);
        this.profileUseCase = Objects.requireNonNull(profileUseCase);
        selectedSummary.addListener((obs, oldS, newS) -> {
            if (newS != null) {
                loadMatch(newS);
            }
        });
        refreshMatches();
    }

    public void refreshMatches() {
        matchSummaries.setAll(historyUseCase.listMatches());
        if (!matchSummaries.isEmpty() && selectedSummary.get() == null) {
            selectedSummary.set(matchSummaries.getFirst());
        }
    }

    private void loadMatch(MatchSummary summary) {
        historyUseCase.loadMatchForReplay(summary.matchId()).ifPresent(match -> {
            loadedMatch.set(match);
            headerTitle.set(match.whitePlayerName() + " (Brancas) vs " + match.blackPlayerName() + " (Pretas)");
            headerMeta.set("%s  •  %s  •  Resultado: %s  •  %s  •  %s".formatted(
                    match.matchName(),
                    match.timeControl().label(),
                    match.result().pgnNotation(),
                    translateTermination(match.terminationReason().name()),
                    DATE_FORMAT.format(match.endedAt())
            ));
            goToPly(match.moveCount());
        });
    }

    public void goToStart() {
        goToPly(0);
    }

    public void goPrevious() {
        goToPly(currentPly.get() - 1);
    }

    public void goNext() {
        goToPly(currentPly.get() + 1);
    }

    public void goToEnd() {
        StoredMatch match = loadedMatch.get();
        if (match != null) {
            goToPly(match.moveCount());
        }
    }

    public void goToPly(int ply) {
        StoredMatch match = loadedMatch.get();
        if (match == null) {
            currentPly.set(0);
            plyIndicator.set("Lance 0 / 0");
            return;
        }
        int clamped = Math.max(0, Math.min(ply, match.moveCount()));
        currentPly.set(clamped);
        plyIndicator.set("Lance " + clamped + " / " + match.moveCount());
    }

    public String currentFen() {
        StoredMatch match = loadedMatch.get();
        if (match == null) {
            return com.chesslan.domain.rules.ChessEnginePort.STANDARD_INITIAL_FEN;
        }
        int ply = currentPly.get();
        if (ply == 0) {
            return match.initialFen();
        }
        return match.moves().get(ply - 1).fenAfter();
    }

    public MoveRecord currentMove() {
        StoredMatch match = loadedMatch.get();
        int ply = currentPly.get();
        if (match == null || ply <= 0 || ply > match.moves().size()) {
            return null;
        }
        return match.moves().get(ply - 1);
    }

    public PieceColor boardPerspective() {
        StoredMatch match = loadedMatch.get();
        return match != null ? match.localPlayerColor() : PieceColor.WHITE;
    }

    public boolean showCoordinates() {
        return profileUseCase.loadProfile().showCoordinates();
    }

    public static String formatSummaryLine(MatchSummary s) {
        return "%s  •  %s vs %s  •  %s  •  %s  (%d lances)".formatted(
                DATE_FORMAT.format(s.endedAt()),
                s.whitePlayerName(),
                s.blackPlayerName(),
                s.timeControl().label(),
                s.result().pgnNotation(),
                s.moveCount()
        );
    }

    private static String translateTermination(String reason) {
        return switch (reason) {
            case "CHECKMATE" -> "Xeque-mate";
            case "STALEMATE" -> "Afogamento";
            case "INSUFFICIENT_MATERIAL" -> "Material insuficiente";
            case "THREEFOLD_REPETITION" -> "Repetição tríplice";
            case "FIFTY_MOVE_RULE" -> "Regra dos 50 lances";
            case "MUTUAL_AGREEMENT" -> "Acordo mútuo";
            case "RESIGNATION" -> "Abandono";
            case "DISCONNECT_TIMEOUT" -> "Desconexão";
            case "TIME_OUT" -> "Tempo esgotado";
            case "TIME_OUT_INSUFFICIENT_MATERIAL" -> "Tempo esgotado (material insuficiente)";
            default -> reason;
        };
    }

    public ObservableList<MatchSummary> matchSummaries() { return matchSummaries; }
    public ObjectProperty<MatchSummary> selectedSummaryProperty() { return selectedSummary; }
    public ObjectProperty<StoredMatch> loadedMatchProperty() { return loadedMatch; }
    public IntegerProperty currentPlyProperty() { return currentPly; }
    public StringProperty headerTitleProperty() { return headerTitle; }
    public StringProperty headerMetaProperty() { return headerMeta; }
    public StringProperty plyIndicatorProperty() { return plyIndicator; }
}
