package com.chesslan.presentation.navigation;

import com.chesslan.presentation.theme.ThemeManager;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Manages JavaFX scene navigation and active screen lifecycle cleanup.
 */
public final class SceneNavigator {

    public enum Screen {
        HOME("/fxml/HomeView.fxml"),
        CREATE_MATCH("/fxml/CreateMatchView.fxml"),
        FIND_MATCH("/fxml/FindMatchView.fxml"),
        GAME("/fxml/GameView.fxml"),
        HISTORY("/fxml/HistoryReplayView.fxml"),
        SETTINGS("/fxml/SettingsView.fxml");

        private final String fxmlPath;

        Screen(String fxmlPath) {
            this.fxmlPath = fxmlPath;
        }

        public String fxmlPath() {
            return fxmlPath;
        }
    }

    private final Stage stage;
    private final ThemeManager themeManager;
    private Scene scene;
    private Runnable onLeaveCurrentScreen;
    private Supplier<Boolean> closeConfirmationGuard;

    public SceneNavigator(Stage stage, ThemeManager themeManager) {
        this.stage = Objects.requireNonNull(stage, "stage must not be null");
        this.themeManager = Objects.requireNonNull(themeManager, "themeManager must not be null");
    }

    public void showInitial(Parent root) {
        this.scene = new Scene(root, 1140, 740);
        this.themeManager.attachScene(scene);
        this.stage.setMinWidth(1024);
        this.stage.setMinHeight(680);
        this.stage.setScene(scene);
        this.stage.show();
    }

    public void setRoot(Parent root) {
        setRoot(root, null);
    }

    public void setRoot(Parent root, Runnable cleanupOnLeave) {
        if (onLeaveCurrentScreen != null) {
            try {
                onLeaveCurrentScreen.run();
            } catch (Exception ignored) {
                // Cleanup hooks must not block navigation
            }
        }
        this.onLeaveCurrentScreen = cleanupOnLeave;
        if (scene == null) {
            showInitial(root);
        } else {
            scene.setRoot(root);
        }
    }

    public <T> LoadedView<T> loadFxml(Screen screen, Supplier<T> controllerFactory) {
        var url = Objects.requireNonNull(getClass().getResource(screen.fxmlPath()),
                "FXML not found: " + screen.fxmlPath());
        FXMLLoader loader = new FXMLLoader(url);
        loader.setControllerFactory(type -> controllerFactory.get());
        try {
            Parent root = loader.load();
            T controller = loader.getController();
            return new LoadedView<>(root, controller);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load FXML: " + screen.fxmlPath(), e);
        }
    }

    public void setCloseConfirmationGuard(Supplier<Boolean> guard) {
        this.closeConfirmationGuard = guard;
    }

    public boolean canCloseWindow() {
        return closeConfirmationGuard == null || Boolean.TRUE.equals(closeConfirmationGuard.get());
    }

    public void runCurrentScreenCleanup() {
        if (onLeaveCurrentScreen != null) {
            try {
                onLeaveCurrentScreen.run();
            } catch (Exception ignored) {
            }
            onLeaveCurrentScreen = null;
        }
    }

    public Stage stage() {
        return stage;
    }

    public ThemeManager themeManager() {
        return themeManager;
    }

    public record LoadedView<T>(Parent root, T controller) {
    }
}
