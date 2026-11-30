package com.chesslan.presentation.screen.history;

import com.chesslan.application.port.MatchRepository.MatchSummary;
import com.chesslan.domain.model.MoveRecord;
import com.chesslan.domain.model.StoredMatch;
import com.chesslan.presentation.component.ChessBoardView;
import com.chesslan.presentation.component.MoveListPanel;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.Objects;

/**
 * JavaFX controller for HistoryReplayView.fxml.
 */
public final class HistoryReplayController {

    private final HistoryReplayViewModel viewModel;
    private final Runnable onBackHome;

    @FXML private ListView<MatchSummary> matchListView;
    @FXML private Label headerTitleLabel;
    @FXML private Label headerMetaLabel;
    @FXML private StackPane boardHostPane;
    @FXML private VBox moveListHostPane;
    @FXML private Label plyIndicatorLabel;

    private ChessBoardView boardView;
    private MoveListPanel moveListPanel;

    public HistoryReplayController(HistoryReplayViewModel viewModel, Runnable onBackHome) {
        this.viewModel = Objects.requireNonNull(viewModel);
        this.onBackHome = Objects.requireNonNull(onBackHome);
    }

    @FXML
    public void initialize() {
        boardView = new ChessBoardView();
        boardView.setInteractive(false);
        boardView.setShowCoordinates(viewModel.showCoordinates());
        boardHostPane.getChildren().setAll(boardView);

        moveListPanel = new MoveListPanel();
        moveListPanel.setOnPlySelected(viewModel::goToPly);
        VBox.setVgrow(moveListPanel, Priority.ALWAYS);
        moveListHostPane.getChildren().setAll(moveListPanel);

        matchListView.setItems(viewModel.matchSummaries());
        matchListView.setPlaceholder(new Label("Nenhuma partida registrada ainda."));
        matchListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(MatchSummary item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : HistoryReplayViewModel.formatSummaryLine(item));
            }
        });
        matchListView.getSelectionModel().selectedItemProperty().addListener((obs, o, n) ->
                viewModel.selectedSummaryProperty().set(n));

        headerTitleLabel.textProperty().bind(viewModel.headerTitleProperty());
        headerMetaLabel.textProperty().bind(viewModel.headerMetaProperty());
        plyIndicatorLabel.textProperty().bind(viewModel.plyIndicatorProperty());

        viewModel.loadedMatchProperty().addListener((obs, o, match) -> renderReplay());
        viewModel.currentPlyProperty().addListener((obs, o, n) -> renderReplay());

        boardHostPane.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                newScene.setOnKeyPressed(evt -> {
                    if (evt.getCode() == KeyCode.LEFT) {
                        viewModel.goPrevious();
                    } else if (evt.getCode() == KeyCode.RIGHT) {
                        viewModel.goNext();
                    }
                });
            }
        });

        if (!viewModel.matchSummaries().isEmpty()) {
            matchListView.getSelectionModel().selectFirst();
        } else {
            renderReplay();
        }
    }

    private void renderReplay() {
        StoredMatch match = viewModel.loadedMatchProperty().get();
        boardView.setPerspective(viewModel.boardPerspective());
        MoveRecord move = viewModel.currentMove();
        boardView.updatePosition(
                viewModel.currentFen(),
                null,
                move != null ? move.fromSquare() : null,
                move != null ? move.toSquare() : null,
                null
        );
        if (match != null) {
            moveListPanel.updateMoves(match.moves(), viewModel.currentPlyProperty().get());
        } else {
            moveListPanel.updateMoves(java.util.List.of(), 0);
        }
    }

    @FXML private void handleFirst() { viewModel.goToStart(); }
    @FXML private void handlePrev() { viewModel.goPrevious(); }
    @FXML private void handleNext() { viewModel.goNext(); }
    @FXML private void handleLast() { viewModel.goToEnd(); }
    @FXML private void handleBackHome() { onBackHome.run(); }
}
