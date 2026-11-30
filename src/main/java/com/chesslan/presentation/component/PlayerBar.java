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
 * Compact player identification bar showing color swatch, name, and active turn badge.
 */
public final class PlayerBar extends HBox {

    private final Rectangle colorSwatch = new Rectangle(16, 16);
    private final Label nameLabel = new Label();
    private final Label turnBadge = new Label("Sua vez");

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

        getChildren().addAll(colorSwatch, nameLabel, spacer, turnBadge);
    }

    public void configure(String displayName, PieceColor color, boolean activeTurn, String turnLabelText) {
        nameLabel.setText(displayName);
        colorSwatch.setFill(color == PieceColor.WHITE ? Color.web("#FFFFFF") : Color.web("#232931"));
        turnBadge.setText(turnLabelText);
        turnBadge.setVisible(activeTurn);
    }
}
