package com.chesslan.presentation.component;

import com.chesslan.domain.model.MoveRecord;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.control.Label;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * Reusable algebraic move history list formatted in two-column chess move pairs.
 */
public final class MoveListPanel extends ListView<MoveListPanel.MoveRow> {

    public record MoveRow(int moveNumber, MoveRecord whiteMove, MoveRecord blackMove) {
    }

    private final ObservableList<MoveRow> rows = FXCollections.observableArrayList();
    private int highlightedPly = 0;
    private IntConsumer onPlySelected;

    public MoveListPanel() {
        setItems(rows);
        setPlaceholder(new Label("Aguardando primeiro lance..."));
        setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(MoveRow item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label numLabel = new Label(item.moveNumber() + ".");
                numLabel.getStyleClass().add("text-caption");
                numLabel.setMinWidth(32);

                Label whiteLabel = createMoveLabel(item.whiteMove());
                Label blackLabel = createMoveLabel(item.blackMove());

                HBox box = new HBox(8, numLabel, whiteLabel, blackLabel);
                HBox.setHgrow(whiteLabel, Priority.ALWAYS);
                HBox.setHgrow(blackLabel, Priority.ALWAYS);
                setGraphic(box);
                setText(null);
            }
        });
    }

    private Label createMoveLabel(MoveRecord move) {
        if (move == null) {
            Label empty = new Label("");
            empty.setMaxWidth(Double.MAX_VALUE);
            return empty;
        }
        Label label = new Label(move.san());
        label.setMaxWidth(Double.MAX_VALUE);
        label.getStyleClass().add("text-mono");
        if (move.plyIndex() == highlightedPly) {
            label.setStyle("-fx-font-weight: bold; -fx-background-color: -cl-accent-primary; -fx-text-fill: white; -fx-background-radius: 4px; -fx-padding: 2 6 2 6;");
        } else {
            label.setStyle("-fx-padding: 2 6 2 6;");
        }
        if (onPlySelected != null) {
            label.setOnMouseClicked(e -> onPlySelected.accept(move.plyIndex()));
        }
        return label;
    }

    public void setOnPlySelected(IntConsumer listener) {
        this.onPlySelected = listener;
    }

    public void updateMoves(List<MoveRecord> moves, int activePly) {
        this.highlightedPly = activePly;
        rows.clear();
        for (int i = 0; i < moves.size(); i += 2) {
            int moveNumber = (i / 2) + 1;
            MoveRecord white = moves.get(i);
            MoveRecord black = (i + 1 < moves.size()) ? moves.get(i + 1) : null;
            rows.add(new MoveRow(moveNumber, white, black));
        }
        if (!rows.isEmpty()) {
            int targetRow = Math.max(0, (activePly - 1) / 2);
            scrollTo(Math.min(targetRow, rows.size() - 1));
        }
        refresh();
    }
}
