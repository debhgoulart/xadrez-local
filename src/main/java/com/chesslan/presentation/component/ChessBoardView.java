package com.chesslan.presentation.component;

import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.rules.ChessEnginePort;
import com.chesslan.domain.rules.LegalMoveOption;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Interactive and read-only 8x8 JavaFX chess board supporting click-to-move,
 * drag-and-drop, orientation flip, coordinates, legal target markers, last move, and check highlight.
 */
public final class ChessBoardView extends StackPane {

    @FunctionalInterface
    public interface MoveSubmissionListener {
        void onMoveChosen(String fromSquare, String toSquare, PromotionPiece promotion);
    }

    private static final Map<Character, Image> PIECE_IMAGES = loadPieceImages();

    private final GridPane grid = new GridPane();
    private final Pane dragOverlay = new Pane();
    private final SquareCell[][] cells = new SquareCell[8][8];

    private boolean interactive = true;
    private boolean showCoordinates = true;
    private PieceColor perspective = PieceColor.WHITE;
    private PieceColor activePlayerColor = PieceColor.WHITE;
    private String currentFen = ChessEnginePort.STANDARD_INITIAL_FEN;
    private String lastFrom;
    private String lastTo;
    private String kingInCheckSquare;

    private String selectedSquare;
    private Map<String, List<LegalMoveOption>> legalTargetsByDest = Map.of();

    private Function<String, List<LegalMoveOption>> legalMoveProvider = sq -> List.of();
    private MoveSubmissionListener moveListener;

    // Drag tracking
    private String dragSourceSquare;
    private ImageView dragGhost;
    private double pressX;
    private double pressY;
    private boolean dragging;

    public ChessBoardView() {
        getStyleClass().add("board-frame");
        setAlignment(Pos.CENTER);

        dragOverlay.setMouseTransparent(true);
        dragOverlay.setPickOnBounds(false);

        buildGrid();
        getChildren().addAll(grid, dragOverlay);

        // Maintain square aspect ratio inside responsive parent container
        widthProperty().addListener((obs, o, n) -> resizeBoard());
        heightProperty().addListener((obs, o, n) -> resizeBoard());

        addEventFilter(MouseEvent.MOUSE_DRAGGED, this::handleMouseDragged);
        addEventFilter(MouseEvent.MOUSE_RELEASED, this::handleMouseReleased);
    }

    private void buildGrid() {
        grid.getChildren().clear();
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                SquareCell cell = new SquareCell(row, col);
                cells[row][col] = cell;
                grid.add(cell, col, row);
            }
        }
    }

    private void resizeBoard() {
        double size = Math.max(240, Math.min(getWidth(), getHeight()) - 8);
        grid.setMaxSize(size, size);
        grid.setPrefSize(size, size);
        dragOverlay.setMaxSize(size, size);
        dragOverlay.setPrefSize(size, size);
        double sq = size / 8.0;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                cells[r][c].resizeSquare(sq);
            }
        }
    }

    public void setLegalMoveProvider(Function<String, List<LegalMoveOption>> provider) {
        this.legalMoveProvider = Objects.requireNonNull(provider);
    }

    public void setMoveSubmissionListener(MoveSubmissionListener listener) {
        this.moveListener = listener;
    }

    public void setInteractive(boolean interactive) {
        this.interactive = interactive;
        if (!interactive) {
            clearSelection();
        }
    }

    public void setPerspective(PieceColor perspective) {
        this.perspective = perspective != null ? perspective : PieceColor.WHITE;
        renderBoard();
    }

    public void setShowCoordinates(boolean showCoordinates) {
        this.showCoordinates = showCoordinates;
        renderBoard();
    }

    public void updatePosition(
            String fen,
            PieceColor activePlayerColor,
            String lastFrom,
            String lastTo,
            String kingInCheckSquare
    ) {
        this.currentFen = Objects.requireNonNull(fen);
        this.activePlayerColor = activePlayerColor;
        this.lastFrom = lastFrom;
        this.lastTo = lastTo;
        this.kingInCheckSquare = kingInCheckSquare;
        clearSelection();
        renderBoard();
    }

    private void renderBoard() {
        Map<String, Character> pieceMap = parseFenPieces(currentFen);
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                String squareName = toSquareName(row, col);
                boolean isLight = isLightSquare(row, col);
                Character piece = pieceMap.get(squareName);

                String fileCoord = (showCoordinates && row == 7) ? String.valueOf(squareName.charAt(0)) : null;
                String rankCoord = (showCoordinates && col == 0) ? String.valueOf(squareName.charAt(1)) : null;

                boolean selected = squareName.equals(selectedSquare);
                boolean isLast = squareName.equals(lastFrom) || squareName.equals(lastTo);
                boolean inCheck = squareName.equals(kingInCheckSquare);
                List<LegalMoveOption> legalOpts = legalTargetsByDest.get(squareName);
                boolean isLegalTarget = legalOpts != null && !legalOpts.isEmpty();
                boolean isCaptureTarget = isLegalTarget && legalOpts.stream().anyMatch(LegalMoveOption::isCapture);

                cells[row][col].render(
                        squareName, isLight, piece, fileCoord, rankCoord,
                        selected, isLast, inCheck, isLegalTarget, isCaptureTarget
                );
            }
        }
    }

    private void onSquarePressed(SquareCell cell, MouseEvent event) {
        if (!interactive || event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        String sq = cell.squareName;
        // Clicking a legal target completes a click-to-move action
        if (selectedSquare != null && legalTargetsByDest.containsKey(sq)) {
            submitTargetMove(selectedSquare, sq);
            event.consume();
            return;
        }

        if (cell.pieceSymbol != null && isOwnedByActiveColor(cell.pieceSymbol)) {
            selectSquare(sq);
            this.dragSourceSquare = sq;
            this.pressX = event.getSceneX();
            this.pressY = event.getSceneY();
            this.dragging = false;
        } else {
            clearSelection();
            renderBoard();
        }
    }

    private void handleMouseDragged(MouseEvent event) {
        if (!interactive || dragSourceSquare == null) {
            return;
        }
        double dist = Math.hypot(event.getSceneX() - pressX, event.getSceneY() - pressY);
        if (!dragging && dist > 6.0) {
            dragging = true;
            Character sym = parseFenPieces(currentFen).get(dragSourceSquare);
            if (sym != null) {
                startDragGhost(sym, event);
                SquareCell srcCell = findCell(dragSourceSquare);
                if (srcCell != null) {
                    srcCell.setPieceHidden(true);
                }
            }
        }
        if (dragging && dragGhost != null) {
            var localPt = dragOverlay.sceneToLocal(event.getSceneX(), event.getSceneY());
            double sqSize = dragOverlay.getWidth() / 8.0;
            dragGhost.setLayoutX(localPt.getX() - sqSize * 0.45);
            dragGhost.setLayoutY(localPt.getY() - sqSize * 0.45);
        }
    }

    private void handleMouseReleased(MouseEvent event) {
        if (dragSourceSquare == null) {
            return;
        }
        String src = dragSourceSquare;
        boolean wasDragging = dragging;
        stopDragGhost();
        dragSourceSquare = null;
        dragging = false;

        if (wasDragging) {
            var localPt = grid.sceneToLocal(event.getSceneX(), event.getSceneY());
            double sqSize = grid.getWidth() / 8.0;
            int col = (int) Math.floor(localPt.getX() / sqSize);
            int row = (int) Math.floor(localPt.getY() / sqSize);
            if (row >= 0 && row < 8 && col >= 0 && col < 8) {
                String targetSq = toSquareName(row, col);
                if (!targetSq.equals(src) && legalTargetsByDest.containsKey(targetSq)) {
                    submitTargetMove(src, targetSq);
                    return;
                }
            }
            renderBoard();
        }
    }

    private void submitTargetMove(String fromSq, String toSq) {
        List<LegalMoveOption> options = legalTargetsByDest.get(toSq);
        if (options == null || options.isEmpty()) {
            return;
        }
        PromotionPiece promo = null;
        if (options.stream().anyMatch(LegalMoveOption::isPromotion)) {
            promo = PromotionDialog.choose(getScene() != null ? getScene().getWindow() : null, activePlayerColor);
            if (promo == null) {
                clearSelection();
                renderBoard();
                return;
            }
        }
        clearSelection();
        renderBoard();
        if (moveListener != null) {
            moveListener.onMoveChosen(fromSq, toSq, promo);
        }
    }

    private void selectSquare(String sq) {
        this.selectedSquare = sq;
        List<LegalMoveOption> options = legalMoveProvider.apply(sq);
        Map<String, List<LegalMoveOption>> grouped = new HashMap<>();
        for (LegalMoveOption opt : options) {
            grouped.computeIfAbsent(opt.toSquare(), k -> new java.util.ArrayList<>()).add(opt);
        }
        this.legalTargetsByDest = grouped;
        renderBoard();
    }

    private void clearSelection() {
        this.selectedSquare = null;
        this.legalTargetsByDest = Map.of();
    }

    private void startDragGhost(Character pieceSymbol, MouseEvent event) {
        Image img = PIECE_IMAGES.get(pieceSymbol);
        if (img == null) return;
        double sqSize = dragOverlay.getWidth() / 8.0;
        dragGhost = new ImageView(img);
        dragGhost.setFitWidth(sqSize * 0.9);
        dragGhost.setFitHeight(sqSize * 0.9);
        dragGhost.setPreserveRatio(true);
        var localPt = dragOverlay.sceneToLocal(event.getSceneX(), event.getSceneY());
        dragGhost.setLayoutX(localPt.getX() - sqSize * 0.45);
        dragGhost.setLayoutY(localPt.getY() - sqSize * 0.45);
        dragOverlay.getChildren().setAll(dragGhost);
    }

    private void stopDragGhost() {
        dragOverlay.getChildren().clear();
        dragGhost = null;
    }

    private SquareCell findCell(String sq) {
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (sq.equals(cells[r][c].squareName)) {
                    return cells[r][c];
                }
            }
        }
        return null;
    }

    private boolean isOwnedByActiveColor(char symbol) {
        boolean isWhitePiece = Character.isUpperCase(symbol);
        return activePlayerColor == PieceColor.WHITE ? isWhitePiece : !isWhitePiece;
    }

    private String toSquareName(int gridRow, int gridCol) {
        int fileIdx = perspective == PieceColor.WHITE ? gridCol : 7 - gridCol;
        int rankIdx = perspective == PieceColor.WHITE ? 7 - gridRow : gridRow;
        char fileChar = (char) ('a' + fileIdx);
        char rankChar = (char) ('1' + rankIdx);
        return "" + fileChar + rankChar;
    }

    private boolean isLightSquare(int gridRow, int gridCol) {
        int fileIdx = perspective == PieceColor.WHITE ? gridCol : 7 - gridCol;
        int rankIdx = perspective == PieceColor.WHITE ? 7 - gridRow : gridRow;
        return ((fileIdx + rankIdx) % 2) != 0;
    }

    private static Map<String, Character> parseFenPieces(String fen) {
        Map<String, Character> map = new HashMap<>();
        String boardPart = fen.split(" ")[0];
        String[] ranks = boardPart.split("/");
        for (int r = 0; r < Math.min(8, ranks.length); r++) {
            int file = 0;
            for (char ch : ranks[r].toCharArray()) {
                if (Character.isDigit(ch)) {
                    file += (ch - '0');
                } else {
                    String sq = "" + (char) ('a' + file) + (8 - r);
                    map.put(sq, ch);
                    file++;
                }
            }
        }
        return map;
    }

    private static Map<Character, Image> loadPieceImages() {
        Map<Character, Image> map = new HashMap<>();
        String[][] entries = {
                {"K", "wk"}, {"Q", "wq"}, {"R", "wr"}, {"B", "wb"}, {"N", "wn"}, {"P", "wp"},
                {"k", "bk"}, {"q", "bq"}, {"r", "br"}, {"b", "bb"}, {"n", "bn"}, {"p", "bp"}
        };
        for (String[] entry : entries) {
            String path = "/assets/pieces/" + entry[1] + ".png";
            try (InputStream is = ChessBoardView.class.getResourceAsStream(path)) {
                if (is != null) {
                    map.put(entry[0].charAt(0), new Image(is));
                }
            } catch (Exception ignored) {
            }
        }
        return Map.copyOf(map);
    }

    private final class SquareCell extends StackPane {
        private final Rectangle bg = new Rectangle();
        private final Rectangle highlight = new Rectangle();
        private final Circle checkGlow = new Circle();
        private final Circle legalDot = new Circle();
        private final Circle captureRing = new Circle();
        private final ImageView pieceView = new ImageView();
        private final Label fileLabel = new Label();
        private final Label rankLabel = new Label();

        private String squareName;
        private Character pieceSymbol;

        SquareCell(int row, int col) {
            setPickOnBounds(true);

            highlight.setFill(Color.TRANSPARENT);
            checkGlow.setVisible(false);
            legalDot.setVisible(false);
            legalDot.setFill(Color.rgb(20, 24, 28, 0.28));
            captureRing.setVisible(false);
            captureRing.setFill(Color.TRANSPARENT);
            captureRing.setStroke(Color.rgb(20, 24, 28, 0.30));

            pieceView.setPreserveRatio(true);
            pieceView.setSmooth(true);

            fileLabel.setStyle("-fx-font-size: 11px; -fx-font-weight: bold;");
            rankLabel.setStyle("-fx-font-size: 11px; -fx-font-weight: bold;");
            StackPane.setAlignment(fileLabel, Pos.BOTTOM_RIGHT);
            StackPane.setMargin(fileLabel, new Insets(0, 4, 2, 0));
            StackPane.setAlignment(rankLabel, Pos.TOP_LEFT);
            StackPane.setMargin(rankLabel, new Insets(2, 0, 0, 4));

            getChildren().addAll(bg, highlight, checkGlow, pieceView, legalDot, captureRing, rankLabel, fileLabel);
            setOnMousePressed(e -> onSquarePressed(this, e));
        }

        void resizeSquare(double size) {
            setPrefSize(size, size);
            setMinSize(size, size);
            setMaxSize(size, size);
            bg.setWidth(size);
            bg.setHeight(size);
            highlight.setWidth(size);
            highlight.setHeight(size);

            checkGlow.setRadius(size * 0.46);
            checkGlow.setFill(new RadialGradient(
                    0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.rgb(224, 71, 71, 0.90)),
                    new Stop(1, Color.rgb(224, 71, 71, 0.0))
            ));

            legalDot.setRadius(size * 0.16);
            captureRing.setRadius(size * 0.42);
            captureRing.setStrokeWidth(Math.max(3.0, size * 0.08));

            pieceView.setFitWidth(size * 0.84);
            pieceView.setFitHeight(size * 0.84);
        }

        void render(
                String squareName,
                boolean isLight,
                Character piece,
                String fileCoord,
                String rankCoord,
                boolean selected,
                boolean lastMove,
                boolean inCheck,
                boolean legalTarget,
                boolean captureTarget
        ) {
            this.squareName = squareName;
            this.pieceSymbol = piece;

            bg.setFill(isLight ? Color.web("#E6DEC8") : Color.web("#5F7F63"));

            if (selected) {
                highlight.setFill(Color.rgb(246, 206, 70, 0.58));
            } else if (lastMove) {
                highlight.setFill(Color.rgb(170, 204, 68, 0.46));
            } else {
                highlight.setFill(Color.TRANSPARENT);
            }

            checkGlow.setVisible(inCheck);

            if (piece != null && PIECE_IMAGES.containsKey(piece)) {
                pieceView.setImage(PIECE_IMAGES.get(piece));
                pieceView.setVisible(true);
            } else {
                pieceView.setImage(null);
                pieceView.setVisible(false);
            }

            legalDot.setVisible(legalTarget && !captureTarget);
            captureRing.setVisible(legalTarget && captureTarget);

            String coordColor = isLight ? "#5F7F63" : "#E6DEC8";
            if (fileCoord != null) {
                fileLabel.setText(fileCoord);
                fileLabel.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: " + coordColor + ";");
                fileLabel.setVisible(true);
            } else {
                fileLabel.setVisible(false);
            }
            if (rankCoord != null) {
                rankLabel.setText(rankCoord);
                rankLabel.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: " + coordColor + ";");
                rankLabel.setVisible(true);
            } else {
                rankLabel.setVisible(false);
            }
        }

        void setPieceHidden(boolean hidden) {
            if (pieceSymbol != null) {
                pieceView.setVisible(!hidden);
            }
        }
    }
}
