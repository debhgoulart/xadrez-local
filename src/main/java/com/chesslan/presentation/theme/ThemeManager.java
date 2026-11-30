package com.chesslan.presentation.theme;

import com.chesslan.domain.model.DomainEnums.ThemeMode;
import javafx.scene.Scene;

import java.util.Objects;

/**
 * Applies and switches ChessLAN Dark and Light Design System stylesheets at runtime.
 */
public final class ThemeManager {

    private static final String DARK_TOKENS = "/css/tokens-dark.css";
    private static final String LIGHT_TOKENS = "/css/tokens-light.css";
    private static final String APP_CSS = "/css/app.css";

    private ThemeMode currentTheme = ThemeMode.DARK;
    private Scene activeScene;

    public void attachScene(Scene scene) {
        this.activeScene = Objects.requireNonNull(scene, "scene must not be null");
        applyTheme(currentTheme);
    }

    public void applyTheme(ThemeMode theme) {
        this.currentTheme = theme != null ? theme : ThemeMode.DARK;
        if (activeScene == null) {
            return;
        }
        String tokenResource = this.currentTheme == ThemeMode.LIGHT ? LIGHT_TOKENS : DARK_TOKENS;
        String tokenUrl = Objects.requireNonNull(getClass().getResource(tokenResource),
                "Missing stylesheet: " + tokenResource).toExternalForm();
        String appUrl = Objects.requireNonNull(getClass().getResource(APP_CSS),
                "Missing stylesheet: " + APP_CSS).toExternalForm();

        activeScene.getStylesheets().setAll(tokenUrl, appUrl);
    }

    public ThemeMode currentTheme() {
        return currentTheme;
    }
}
