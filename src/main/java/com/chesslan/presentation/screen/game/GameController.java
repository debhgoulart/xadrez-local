package com.chesslan.presentation.screen.game;

import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.SessionStatus;
import com.chesslan.domain.model.GameSession;
import com.chesslan.domain.rules.ChessPositionState;
import com.chesslan.presentation.component.ChessBoardView;
import com.chesslan.presentation.component.MoveListPanel;
import com.chesslan.presentation.component.PlayerBar;
import com.chesslan.presentation.navigation.SceneNavigator;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.Objects;
import java.util.Optional;

/**
 * JavaFX controller for GameView.fxml.
 */
public final class GameController {

    private final GameViewModel viewModel;
    private final SceneNavigator navigator;
    private final Runnable onBackHome;
    private final Runnable onOpenHistory;

    @FXML private Label matchTitleLabel;
    @FXML private Label timeControlBadgeLabel;
    @FXML private Label connectionBadgeLabel;
    @FXML private Label turnStatusLabel;
    @FXML private PlayerBar opponentBar;
    @FXML private StackPane boardHostPane;
    @FXML private PlayerBar localPlayerBar;

    @FXML private VBox moveListHostPane;
    @FXML private VBox drawOfferBanner;
    @FXML private Label drawOfferTextLabel;
    @FXML private Label feedbackLabel;
    @FXML private VBox resultCard;
    @FXML private Label resultBannerLabel;

    @FXML private Button offerDrawButton;
    @FXML private Button resignButton;
    @FXML private Button backToMenuButton;

    private ChessBoardView boardView;
    private MoveListPanel moveListPanel;

    public GameController(
            GameViewModel viewModel,
            SceneNavigator navigator,
            Runnable onBackHome,
            Runnable onOpenHistory
    ) {
        this.viewModel = Objects.requireNonNull(viewModel);
        this.navigator = Objects.requireNonNull(navigator);
        this.onBackHome = Objects.requireNonNull(onBackHome);
        this.onOpenHistory = Objects.requireNonNull(onOpenHistory);
    }

    @FXML
    public void initialize() {
        boardView = new ChessBoardView();
        boardView.setPerspective(viewModel.context().localColor());
        boardView.setShowCoordinates(viewModel.showCoordinatesPreference());
        boardView.setLegalMoveProvider(viewModel::legalMovesFrom);
        boardView.setMoveSubmissionListener(viewModel::submitMove);
        boardHostPane.getChildren().setAll(boardView);

        moveListPanel = new MoveListPanel();
        VBox.setVgrow(moveListPanel, Priority.ALWAYS);
        moveListHostPane.getChildren().setAll(moveListPanel);

        matchTitleLabel.textProperty().bind(viewModel.matchTitleProperty());
        timeControlBadgeLabel.textProperty().bind(viewModel.timeControlBadgeProperty());
        connectionBadgeLabel.textProperty().bind(viewModel.connectionStatusTextProperty());
        viewModel.connectedProperty().addListener((obs, oldV, isConn) -> {
            connectionBadgeLabel.getStyleClass().removeAll("badge-active", "badge-danger");
            connectionBadgeLabel.getStyleClass().add(isConn ? "badge-active" : "badge-danger");
        });
        connectionBadgeLabel.getStyleClass().add("badge-active");

        turnStatusLabel.textProperty().bind(viewModel.turnStatusTextProperty());
        feedbackLabel.textProperty().bind(viewModel.feedbackMessageProperty());
        feedbackLabel.visibleProperty().bind(viewModel.feedbackMessageProperty().isNotEmpty());
        feedbackLabel.managedProperty().bind(feedbackLabel.visibleProperty());

        drawOfferBanner.visibleProperty().bind(viewModel.incomingDrawOfferProperty());
        drawOfferBanner.managedProperty().bind(drawOfferBanner.visibleProperty());
        drawOfferTextLabel.textProperty().bind(viewModel.incomingDrawOfferTextProperty());

        resultCard.visibleProperty().bind(viewModel.matchFinishedProperty());
        resultCard.managedProperty().bind(resultCard.visibleProperty());
        resultBannerLabel.textProperty().bind(viewModel.matchResultBannerProperty());

        offerDrawButton.disableProperty().bind(viewModel.matchFinishedProperty());
        resignButton.disableProperty().bind(viewModel.matchFinishedProperty());

        navigator.setCloseConfirmationGuard(this::confirmExitIfActive);

        viewModel.whiteDisplayMsProperty().addListener((obs, o, n) -> renderClocks());
        viewModel.blackDisplayMsProperty().addListener((obs, o, n) -> renderClocks());
        viewModel.runningClockColorProperty().addListener((obs, o, n) -> renderClocks());

        viewModel.start(this::renderSessionState);
        renderClocks();
    }

    private void renderClocks() {
        boolean timed = viewModel.context().timeControl().isTimed();
        PieceColor localColor = viewModel.context().localColor();
        PieceColor oppColor = localColor.opposite();
        PieceColor running = viewModel.runningClockColorProperty().get();

        long whiteMs = viewModel.whiteDisplayMsProperty().get();
        long blackMs = viewModel.blackDisplayMsProperty().get();
        long localMs = localColor == PieceColor.WHITE ? whiteMs : blackMs;
        long oppMs = oppColor == PieceColor.WHITE ? whiteMs : blackMs;

        opponentBar.configureClock(timed, oppMs, running == oppColor);
        localPlayerBar.configureClock(timed, localMs, running == localColor);
    }

    private void renderSessionState(GameSession session) {
        ChessPositionState state = session.currentState();
        PieceColor localColor = viewModel.context().localColor();
        PieceColor oppColor = localColor.opposite();

        boolean active = session.status() == SessionStatus.IN_PROGRESS;
        boolean isMyTurn = active && state.sideToMove() == localColor;
        boolean isOppTurn = active && state.sideToMove() == oppColor;

        String localName = localColor == PieceColor.WHITE
                ? viewModel.context().whitePlayer().displayName()
                : viewModel.context().blackPlayer().displayName();
        String oppName = oppColor == PieceColor.WHITE
                ? viewModel.context().whitePlayer().displayName()
                : viewModel.context().blackPlayer().displayName();

        opponentBar.configure(oppName, oppColor, isOppTurn, "Vez do oponente");
        localPlayerBar.configure(localName + " (Você)", localColor, isMyTurn, "Sua vez");

        boardView.setInteractive(isMyTurn);
        boardView.updatePosition(
                state.fen(),
                localColor,
                GameViewModel.lastFrom(session),
                GameViewModel.lastTo(session),
                state.kingSquareInCheck()
        );
        moveListPanel.updateMoves(session.moves(), session.moveCount());
    }

    private boolean confirmExitIfActive() {
        if (!viewModel.isMatchInProgress()) {
            return true;
        }
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Sair da partida");
        alert.setHeaderText("Há uma partida em andamento");
        alert.setContentText("Se você sair agora, a conexão será encerrada. Deseja realmente sair?");
        Optional<ButtonType> res = alert.showAndWait();
        return res.isPresent() && res.get() == ButtonType.OK;
    }

    @FXML
    private void handleOfferDraw() {
        viewModel.offerDraw();
    }

    @FXML
    private void handleAcceptDraw() {
        viewModel.respondToDrawOffer(true);
    }

    @FXML
    private void handleDeclineDraw() {
        viewModel.respondToDrawOffer(false);
    }

    @FXML
    private void handleResign() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Abandonar Partida");
        alert.setHeaderText("Confirmar abandono");
        alert.setContentText("Tem certeza que deseja abandonar a partida? O oponente será declarado vencedor.");
        alert.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                viewModel.resign();
            }
        });
    }

    @FXML
    private void handleBackHome() {
        if (!confirmExitIfActive()) {
            return;
        }
        navigator.setCloseConfirmationGuard(null);
        viewModel.cleanup();
        onBackHome.run();
    }

    @FXML
    private void handleOpenHistory() {
        navigator.setCloseConfirmationGuard(null);
        viewModel.cleanup();
        onOpenHistory.run();
    }
}
