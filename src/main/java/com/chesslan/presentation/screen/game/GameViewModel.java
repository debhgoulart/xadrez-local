package com.chesslan.presentation.screen.game;

import com.chesslan.application.usecase.ActiveMatchUseCase;
import com.chesslan.application.usecase.ActiveMatchUseCase.SessionUiObserver;
import com.chesslan.application.usecase.PairedMatchContext;
import com.chesslan.application.usecase.ProfileUseCase;
import com.chesslan.domain.model.ChessClock.ClockSnapshot;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.model.DomainEnums.SessionStatus;
import com.chesslan.domain.model.GameOutcome;
import com.chesslan.domain.model.GameSession;
import com.chesslan.domain.model.MoveRecord;
import com.chesslan.domain.rules.ChessPositionState;
import com.chesslan.domain.rules.LegalMoveOption;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.LongProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.util.Duration;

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
    private final StringProperty timeControlBadge = new SimpleStringProperty();
    private final StringProperty connectionStatusText = new SimpleStringProperty("Conectado");
    private final BooleanProperty connected = new SimpleBooleanProperty(true);
    private final StringProperty turnStatusText = new SimpleStringProperty("");
    private final StringProperty feedbackMessage = new SimpleStringProperty("");
    private final BooleanProperty incomingDrawOffer = new SimpleBooleanProperty(false);
    private final StringProperty incomingDrawOfferText = new SimpleStringProperty("");
    private final BooleanProperty matchFinished = new SimpleBooleanProperty(false);
    private final StringProperty matchResultBanner = new SimpleStringProperty("");

    private final LongProperty whiteDisplayMs = new SimpleLongProperty(0L);
    private final LongProperty blackDisplayMs = new SimpleLongProperty(0L);
    private final ObjectProperty<PieceColor> runningClockColor = new SimpleObjectProperty<>();

    private final ObjectProperty<GameSession> latestSession = new SimpleObjectProperty<>();
    private Consumer<GameSession> stateRenderHook;
    private Timeline visualClockTimeline;
    private long lastClockSyncNanos;
    private long syncedWhiteMs;
    private long syncedBlackMs;
    private PieceColor syncedRunningColor;

    public GameViewModel(
            ActiveMatchUseCase activeMatchUseCase,
            ProfileUseCase profileUseCase,
            PairedMatchContext context
    ) {
        this.activeMatchUseCase = Objects.requireNonNull(activeMatchUseCase);
        this.profileUseCase = Objects.requireNonNull(profileUseCase);
        this.context = Objects.requireNonNull(context);
        this.matchTitle.set(context.matchName());
        this.timeControlBadge.set(context.timeControl().label());
    }

    public void start(Consumer<GameSession> stateRenderHook) {
        this.stateRenderHook = stateRenderHook;
        if (context.timeControl().isTimed()) {
            syncedWhiteMs = context.timeControl().initialTimeMillis();
            syncedBlackMs = context.timeControl().initialTimeMillis();
            whiteDisplayMs.set(syncedWhiteMs);
            blackDisplayMs.set(syncedBlackMs);
            startVisualClockTimeline();
        }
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
        stopVisualClockTimeline();
        activeMatchUseCase.closeSession();
    }

    private void startVisualClockTimeline() {
        stopVisualClockTimeline();
        visualClockTimeline = new Timeline(new KeyFrame(Duration.millis(100), e -> updateInterpolatedClockDisplay()));
        visualClockTimeline.setCycleCount(Animation.INDEFINITE);
        visualClockTimeline.play();
    }

    private void stopVisualClockTimeline() {
        if (visualClockTimeline != null) {
            visualClockTimeline.stop();
            visualClockTimeline = null;
        }
    }

    private void updateInterpolatedClockDisplay() {
        if (matchFinished.get() || syncedRunningColor == null) {
            return;
        }
        long elapsedMs = Math.max(0L, (System.nanoTime() - lastClockSyncNanos) / 1_000_000L);
        if (syncedRunningColor == PieceColor.WHITE) {
            whiteDisplayMs.set(Math.max(0L, syncedWhiteMs - elapsedMs));
            blackDisplayMs.set(syncedBlackMs);
        } else {
            whiteDisplayMs.set(syncedWhiteMs);
            blackDisplayMs.set(Math.max(0L, syncedBlackMs - elapsedMs));
        }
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
    public void onClockUpdated(ClockSnapshot snapshot) {
        Platform.runLater(() -> {
            syncedWhiteMs = snapshot.whiteRemainingMs();
            syncedBlackMs = snapshot.blackRemainingMs();
            syncedRunningColor = matchFinished.get() ? null : snapshot.runningColor();
            lastClockSyncNanos = System.nanoTime();
            whiteDisplayMs.set(syncedWhiteMs);
            blackDisplayMs.set(syncedBlackMs);
            runningClockColor.set(syncedRunningColor);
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
            stopVisualClockTimeline();
            syncedRunningColor = null;
            runningClockColor.set(null);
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
    public StringProperty timeControlBadgeProperty() { return timeControlBadge; }
    public StringProperty connectionStatusTextProperty() { return connectionStatusText; }
    public BooleanProperty connectedProperty() { return connected; }
    public StringProperty turnStatusTextProperty() { return turnStatusText; }
    public StringProperty feedbackMessageProperty() { return feedbackMessage; }
    public BooleanProperty incomingDrawOfferProperty() { return incomingDrawOffer; }
    public StringProperty incomingDrawOfferTextProperty() { return incomingDrawOfferText; }
    public BooleanProperty matchFinishedProperty() { return matchFinished; }
    public StringProperty matchResultBannerProperty() { return matchResultBanner; }
    public LongProperty whiteDisplayMsProperty() { return whiteDisplayMs; }
    public LongProperty blackDisplayMsProperty() { return blackDisplayMs; }
    public ObjectProperty<PieceColor> runningClockColorProperty() { return runningClockColor; }
}
