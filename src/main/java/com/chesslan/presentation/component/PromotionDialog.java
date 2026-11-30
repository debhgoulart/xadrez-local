package com.chesslan.presentation.component;

import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.InputStream;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Modal pawn promotion selector dialog.
 */
public final class PromotionDialog {

    private PromotionDialog() {
    }

    public static PromotionPiece choose(Window owner, PieceColor color) {
        AtomicReference<PromotionPiece> choice = new AtomicReference<>(null);
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle("Promoção de Peão");
        dialog.setResizable(false);

        Label title = new Label("Escolha a peça de promoção");
        title.getStyleClass().add("title-section");

        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER);

        String prefix = color == PieceColor.WHITE ? "w" : "b";
        row.getChildren().addAll(
                createPieceButton(dialog, choice, PromotionPiece.QUEEN, prefix + "q", "Dama"),
                createPieceButton(dialog, choice, PromotionPiece.ROOK, prefix + "r", "Torre"),
                createPieceButton(dialog, choice, PromotionPiece.BISHOP, prefix + "b", "Bispo"),
                createPieceButton(dialog, choice, PromotionPiece.KNIGHT, prefix + "n", "Cavalo")
        );

        VBox root = new VBox(16, title, row);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(20));
        root.getStyleClass().add("card");

        Scene scene = new Scene(root);
        if (owner != null && owner.getScene() != null) {
            scene.getStylesheets().setAll(owner.getScene().getStylesheets());
        }
        dialog.setScene(scene);
        dialog.showAndWait();
        return choice.get();
    }

    private static Button createPieceButton(
            Stage dialog,
            AtomicReference<PromotionPiece> choice,
            PromotionPiece piece,
            String assetName,
            String tooltipText
    ) {
        Button btn = new Button();
        btn.setPrefSize(76, 76);
        try (InputStream is = PromotionDialog.class.getResourceAsStream("/assets/pieces/" + assetName + ".png")) {
            if (is != null) {
                ImageView iv = new ImageView(new Image(is));
                iv.setFitWidth(52);
                iv.setFitHeight(52);
                iv.setPreserveRatio(true);
                btn.setGraphic(iv);
            } else {
                btn.setText(tooltipText);
            }
        } catch (Exception e) {
            btn.setText(tooltipText);
        }
        btn.setOnAction(e -> {
            choice.set(piece);
            dialog.close();
        });
        return btn;
    }
}
