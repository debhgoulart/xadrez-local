package com.chesslan.presentation.component;

import com.chesslan.domain.model.DomainEnums.PieceColor;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

/**
 * Compact player identification bar showing color swatch, name, turn badge, and synchronized chess clock.
 */
public final class PlayerBar extends HBox {

    public static final long LOW_TIME_THRESHOLD_MS = 20_000L;
    private static final long ONE_HOUR_MS = 3_600_000L;

    private final Rectangle colorSwatch = new Rectangle(16, 16);
    private final Label nameLabel = new Label();
    private final Label turnBadge = new Label("Sua vez");
    private final HBox clockBox = new HBox();
    private final Label clockLabel = new Label("00:00");

    public PlayerBar() {
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(10);
        getStyleClass().add("card-compact");

        colorSwatch.setArcWidth(4);
        colorSwatch.setArcHeight(4);
        colorSwatch.setStroke(Color.web("#748192"));

        nameLabel.getStyleClass().add("title-section");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        turnBadge.getStyleClass().addAll("badge", "badge-active");
        turnBadge.setVisible(false);

        clockLabel.getStyleClass().add("clock-label");
        clockBox.getStyleClass().add("clock-box");
        clockBox.getChildren().add(clockLabel);
        clockBox.setVisible(false);
        clockBox.setManaged(false);

        getChildren().addAll(colorSwatch, nameLabel, spacer, turnBadge, clockBox);
    }

    public void configure(String displayName, PieceColor color, boolean activeTurn, String turnLabelText) {
        nameLabel.setText(displayName);
        colorSwatch.setFill(color == PieceColor.WHITE ? Color.web("#FFFFFF") : Color.web("#232931"));
        turnBadge.setText(turnLabelText);
        turnBadge.setVisible(activeTurn);
    }

    public void configureClock(boolean timed, long remainingMs, boolean running) {
        clockBox.setVisible(timed);
        clockBox.setManaged(timed);
        if (!timed) {
            clockBox.getStyleClass().removeAll("clock-active", "clock-low");
            return;
        }
        clockLabel.setText(formatClockMs(remainingMs));
        clockBox.getStyleClass().removeAll("clock-active", "clock-low");
        if (remainingMs < LOW_TIME_THRESHOLD_MS) {
            clockBox.getStyleClass().add("clock-low");
        } else if (running) {
            clockBox.getStyleClass().add("clock-active");
        }
    }

    public static String formatClockMs(long remainingMs) {
        long safeMs = Math.max(0L, remainingMs);
        if (safeMs >= ONE_HOUR_MS) {
            long hours = safeMs / ONE_HOUR_MS;
            long minutes = (safeMs % ONE_HOUR_MS) / 60_000L;
            long seconds = (safeMs % 60_000L) / 1_000L;
            return "%d:%02d:%02d".formatted(hours, minutes, seconds);
        }
        if (safeMs < LOW_TIME_THRESHOLD_MS) {
            long minutes = safeMs / 60_000L;
            long seconds = (safeMs % 60_000L) / 1_000L;
            long tenths = (safeMs % 1_000L) / 100L;
            return "%d:%02d.%d".formatted(minutes, seconds, tenths);
        }
        long minutes = safeMs / 60_000L;
        long seconds = (safeMs % 60_000L) / 1_000L;
        return "%02d:%02d".formatted(minutes, seconds);
    }
}
