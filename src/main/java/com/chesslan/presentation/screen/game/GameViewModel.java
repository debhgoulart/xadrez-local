package com.chesslan.presentation.screen.game;

import com.chesslan.application.usecase.ActiveMatchUseCase;
import com.chesslan.application.usecase.ActiveMatchUseCase.SessionUiObserver;
import com.chesslan.application.usecase.PairedMatchContext;
import com.chesslan.application.usecase.ProfileUseCase;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.model.DomainEnums.SessionStatus;
import com.chesslan.domain.model.GameOutcome;
import com.chesslan.domain.model.GameSession;
import com.chesslan.domain.model.MoveRecord;
import com.chesslan.domain.rules.ChessPositionState;
import com.chesslan.domain.rules.LegalMoveOption;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * MVVM ViewModel for the active multiplayer game screen.
 */
public final class GameViewModel implements SessionUiObserver {

    private final ActiveMatchUseCase activeMatchUseCase;
    private final ProfileUseCase profileUseCase;
    private final PairedMatchContext context;

    private final StringProperty matchTitle = new SimpleStringProperty();
    private final StringProperty connectionStatusText = new SimpleStringProperty("Conectado");
    private final BooleanProperty connected = new SimpleBooleanProperty(true);
    private final StringProperty turnStatusText = new SimpleStringProperty("");
    private final StringProperty feedbackMessage = new SimpleStringProperty("");
    private final BooleanProperty incomingDrawOffer = new SimpleBooleanProperty(false);
    private final StringProperty incomingDrawOfferText = new SimpleStringProperty("");
    private final BooleanProperty matchFinished = new SimpleBooleanProperty(false);
    private final StringProperty matchResultBanner = new SimpleStringProperty("");

    private final ObjectProperty<GameSession> latestSession = new SimpleObjectProperty<>();
    private Consumer<GameSession> stateRenderHook;

    public GameViewModel(
            ActiveMatchUseCase activeMatchUseCase,
            ProfileUseCase profileUseCase,
            PairedMatchContext context
    ) {
        this.activeMatchUseCase = Objects.requireNonNull(activeMatchUseCase);
        this.profileUseCase = Objects.requireNonNull(profileUseCase);
        this.context = Objects.requireNonNull(context);
        this.matchTitle.set(context.matchName());
    }

    public void start(Consumer<GameSession> stateRenderHook) {
        this.stateRenderHook = stateRenderHook;
        activeMatchUseCase.startSession(context, this);
    }

    public List<LegalMoveOption> legalMovesFrom(String fromSquare) {
        return activeMatchUseCase.legalMovesForLocalSquare(fromSquare);
    }

    public void submitMove(String fromSquare, String toSquare, PromotionPiece promotion) {
        feedbackMessage.set("");
        activeMatchUseCase.submitMove(fromSquare, toSquare, promotion);
    }

    public void offerDraw() {
        feedbackMessage.set("");
        activeMatchUseCase.offerDraw();
        feedbackMessage.set("Proposta de empate enviada ao oponente.");
    }

    public void respondToDrawOffer(boolean accept) {
        incomingDrawOffer.set(false);
        activeMatchUseCase.respondToDrawOffer(accept);
    }

    public void resign() {
        activeMatchUseCase.resign();
    }

    public void cleanup() {
        activeMatchUseCase.closeSession();
    }

    public boolean isMatchInProgress() {
        GameSession session = latestSession.get();
        return session != null && session.status() == SessionStatus.IN_PROGRESS;
    }

    public boolean showCoordinatesPreference() {
        return profileUseCase.loadProfile().showCoordinates();
    }

    public PairedMatchContext context() {
        return context;
    }

    @Override
    public void onStateUpdated(GameSession session) {
        Platform.runLater(() -> {
            latestSession.set(session);
            ChessPositionState state = session.currentState();
            boolean myTurn = session.status() == SessionStatus.IN_PROGRESS && state.sideToMove() == context.localColor();
            if (session.status() == SessionStatus.FINISHED) {
                turnStatusText.set("Partida encerrada");
            } else {
                turnStatusText.set(myTurn ? "Sua vez de jogar" : "Aguardando jogada do oponente");
            }
            if (stateRenderHook != null) {
                stateRenderHook.accept(session);
            }
        });
    }

    @Override
    public void onMoveRejected(String reason) {
        Platform.runLater(() -> feedbackMessage.set(reason));
    }

    @Override
    public void onDrawOfferReceived(PieceColor offeredBy) {
        Platform.runLater(() -> {
            String who = offeredBy == PieceColor.WHITE ? context.whitePlayer().displayName() : context.blackPlayer().displayName();
            incomingDrawOfferText.set(who + " propôs empate. Deseja aceitar?");
            incomingDrawOffer.set(true);
        });
    }

    @Override
    public void onDrawDeclined() {
        Platform.runLater(() -> feedbackMessage.set("O oponente recusou a proposta de empate."));
    }

    @Override
    public void onMatchEnded(GameSession session, GameOutcome outcome, String bannerMessage) {
        Platform.runLater(() -> {
            latestSession.set(session);
            incomingDrawOffer.set(false);
            matchFinished.set(true);
            matchResultBanner.set(bannerMessage);
            turnStatusText.set("Partida encerrada");
            if (stateRenderHook != null) {
                stateRenderHook.accept(session);
            }
        });
    }

    @Override
    public void onConnectionStatusChanged(boolean isConnected, String statusMessage) {
        Platform.runLater(() -> {
            connected.set(isConnected);
            connectionStatusText.set(statusMessage);
        });
    }

    public static String lastFrom(GameSession session) {
        List<MoveRecord> moves = session.moves();
        return moves.isEmpty() ? null : moves.getLast().fromSquare();
    }

    public static String lastTo(GameSession session) {
        List<MoveRecord> moves = session.moves();
        return moves.isEmpty() ? null : moves.getLast().toSquare();
    }

    public StringProperty matchTitleProperty() { return matchTitle; }
    public StringProperty connectionStatusTextProperty() { return connectionStatusText; }
    public BooleanProperty connectedProperty() { return connected; }
    public StringProperty turnStatusTextProperty() { return turnStatusText; }
    public StringProperty feedbackMessageProperty() { return feedbackMessage; }
    public BooleanProperty incomingDrawOfferProperty() { return incomingDrawOffer; }
    public StringProperty incomingDrawOfferTextProperty() { return incomingDrawOfferText; }
    public BooleanProperty matchFinishedProperty() { return matchFinished; }
    public StringProperty matchResultBannerProperty() { return matchResultBanner; }
}
