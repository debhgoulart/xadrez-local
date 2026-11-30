package com.chesslan.app;

import com.chesslan.application.usecase.PairedMatchContext;
import com.chesslan.domain.model.PlayerProfile;
import com.chesslan.presentation.navigation.SceneNavigator;
import com.chesslan.presentation.navigation.SceneNavigator.Screen;
import com.chesslan.presentation.screen.creatematch.CreateMatchController;
import com.chesslan.presentation.screen.creatematch.CreateMatchViewModel;
import com.chesslan.presentation.screen.findmatch.FindMatchController;
import com.chesslan.presentation.screen.findmatch.FindMatchViewModel;
import com.chesslan.presentation.screen.game.GameController;
import com.chesslan.presentation.screen.game.GameViewModel;
import com.chesslan.presentation.screen.history.HistoryReplayController;
import com.chesslan.presentation.screen.history.HistoryReplayViewModel;
import com.chesslan.presentation.screen.home.HomeController;
import com.chesslan.presentation.screen.home.HomeViewModel;
import com.chesslan.presentation.screen.settings.SettingsController;
import com.chesslan.presentation.screen.settings.SettingsViewModel;
import com.chesslan.presentation.theme.ThemeManager;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;

/**
 * JavaFX application entrypoint managing primary stage, theme startup, navigation, and global cleanup.
 */
public final class ChessLanApp extends Application {

    private static final Logger log = LoggerFactory.getLogger(ChessLanApp.class);

    private AppContext context;
    private SceneNavigator navigator;
    private ThemeManager themeManager;

    public static void launchApp(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        this.context = new AppContext();
        this.themeManager = new ThemeManager();
        this.navigator = new SceneNavigator(primaryStage, themeManager);

        if (!context.profileUseCase().isFirstRunOnboardingRequired()) {
            PlayerProfile profile = context.profileUseCase().loadProfile();
            themeManager.applyTheme(profile.themeMode());
        }

        primaryStage.setTitle("ChessLAN");
        try (InputStream iconStream = getClass().getResourceAsStream("/assets/icon.png")) {
            if (iconStream != null) {
                primaryStage.getIcons().add(new Image(iconStream));
            }
        } catch (Exception e) {
            log.warn("Unable to load app icon", e);
        }

        primaryStage.setOnCloseRequest(event -> {
            if (!navigator.canCloseWindow()) {
                event.consume();
                return;
            }
            navigator.runCurrentScreenCleanup();
            context.shutdown();
        });

        showHomeInitial();
    }

    private void showHomeInitial() {
        HomeViewModel vm = new HomeViewModel(context.profileUseCase());
        var loaded = navigator.loadFxml(Screen.HOME, () -> new HomeController(
                vm,
                this::openCreateMatch,
                this::openFindMatch,
                this::openHistory,
                this::openSettings,
                this::exitApplication
        ));
        navigator.showInitial(loaded.root());
    }

    public void openHome() {
        navigator.setCloseConfirmationGuard(null);
        HomeViewModel vm = new HomeViewModel(context.profileUseCase());
        var loaded = navigator.loadFxml(Screen.HOME, () -> new HomeController(
                vm,
                this::openCreateMatch,
                this::openFindMatch,
                this::openHistory,
                this::openSettings,
                this::exitApplication
        ));
        navigator.setRoot(loaded.root());
    }

    private void openCreateMatch() {
        CreateMatchViewModel vm = new CreateMatchViewModel(
                context.hostMatchUseCase(),
                context.profileUseCase(),
                this::openGame
        );
        var loaded = navigator.loadFxml(Screen.CREATE_MATCH, () -> new CreateMatchController(vm, this::openHome));
        navigator.setRoot(loaded.root(), () -> {
            // Only cancel lobby if not transitioning into active Game screen
            if (vm.waitingForPlayerProperty().get()) {
                vm.cancelHosting();
            }
        });
    }

    private void openFindMatch() {
        FindMatchViewModel vm = new FindMatchViewModel(
                context.joinMatchUseCase(),
                context.profileUseCase(),
                this::openGame
        );
        var loaded = navigator.loadFxml(Screen.FIND_MATCH, () -> new FindMatchController(vm, this::openHome));
        navigator.setRoot(loaded.root(), vm::stopDiscovery);
    }

    private void openGame(PairedMatchContext pairedContext) {
        GameViewModel vm = new GameViewModel(
                context.activeMatchUseCase(),
                context.profileUseCase(),
                pairedContext
        );
        var loaded = navigator.loadFxml(Screen.GAME, () -> new GameController(
                vm,
                navigator,
                this::openHome,
                this::openHistory
        ));
        navigator.setRoot(loaded.root(), () -> {
            navigator.setCloseConfirmationGuard(null);
            vm.cleanup();
        });
    }

    private void openHistory() {
        HistoryReplayViewModel vm = new HistoryReplayViewModel(
                context.historyUseCase(),
                context.profileUseCase()
        );
        var loaded = navigator.loadFxml(Screen.HISTORY, () -> new HistoryReplayController(vm, this::openHome));
        navigator.setRoot(loaded.root());
    }

    private void openSettings() {
        SettingsViewModel vm = new SettingsViewModel(
                context.profileUseCase(),
                context.hostMatchUseCase(),
                themeManager
        );
        var loaded = navigator.loadFxml(Screen.SETTINGS, () -> new SettingsController(vm, () -> {
            // Restore persisted theme if user previewed without saving
            if (!context.profileUseCase().isFirstRunOnboardingRequired()) {
                themeManager.applyTheme(context.profileUseCase().loadProfile().themeMode());
            }
            openHome();
        }));
        navigator.setRoot(loaded.root());
    }

    private void exitApplication() {
        if (!navigator.canCloseWindow()) {
            return;
        }
        navigator.runCurrentScreenCleanup();
        context.shutdown();
        Platform.exit();
    }

    @Override
    public void stop() {
        if (navigator != null) {
            navigator.runCurrentScreenCleanup();
        }
        if (context != null) {
            context.shutdown();
        }
    }
}
