package com.chesslan.infrastructure.chess;

import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.model.DomainEnums.TerminationReason;
import com.chesslan.domain.model.MoveRecord;
import com.chesslan.domain.rules.ChessEnginePort;
import com.chesslan.domain.rules.ChessPositionState;
import com.chesslan.domain.rules.LegalMoveOption;
import com.chesslan.domain.rules.MoveValidationResult;
import com.chesslan.domain.rules.PgnMetadata;
import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.move.Move;
import com.github.bhlangonijr.chesslib.move.MoveConversionException;
import com.github.bhlangonijr.chesslib.move.MoveList;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * ChessEnginePort implementation backed by bhlangonijr/chesslib.
 */
public final class ChessLibEngineAdapter implements ChessEnginePort {

    private static final DateTimeFormatter PGN_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy.MM.dd").withZone(ZoneOffset.UTC);

    @Override
    public ChessPositionState createInitialState() {
        Board board = new Board();
        board.loadFromFen(STANDARD_INITIAL_FEN);
        return snapshot(board);
    }

    @Override
    public ChessPositionState loadFromFen(String fen) {
        Board board = new Board();
        board.loadFromFen(Objects.requireNonNull(fen, "fen must not be null"));
        return snapshot(board);
    }

    @Override
    public List<LegalMoveOption> legalMovesFrom(String fen, String fromSquare) {
        Board board = new Board();
        board.loadFromFen(Objects.requireNonNull(fen, "fen must not be null"));
        Square targetFrom = parseSquare(fromSquare);
        if (targetFrom == null) {
            return List.of();
        }
        return board.legalMoves().stream()
                .filter(m -> m.getFrom() == targetFrom)
                .map(m -> {
                    boolean isCapture = board.getPiece(m.getTo()) != Piece.NONE
                            || (board.getPiece(m.getFrom()).getPieceType() == PieceType.PAWN
                            && m.getFrom().getFile() != m.getTo().getFile()
                            && board.getPiece(m.getTo()) == Piece.NONE);
                    PromotionPiece promo = toDomainPromotion(m.getPromotion());
                    return new LegalMoveOption(
                            squareName(m.getFrom()),
                            squareName(m.getTo()),
                            promo,
                            isCapture,
                            promo != null
                    );
                })
                .toList();
    }

    @Override
    public MoveValidationResult applyMove(
            String currentFen,
            String fromSquare,
            String toSquare,
            PromotionPiece promotion,
            List<String> uciHistory
    ) {
        Square from = parseSquare(fromSquare);
        Square to = parseSquare(toSquare);
        if (from == null || to == null) {
            return MoveValidationResult.rejected("Casa de origem ou destino inválida.");
        }

        Board board = new Board();
        boolean replayed = false;
        if (uciHistory != null && !uciHistory.isEmpty() && currentFen != null) {
            board.loadFromFen(STANDARD_INITIAL_FEN);
            replayed = true;
            for (String uci : uciHistory) {
                Move historicalMove = new Move(uci, board.getSideToMove());
                if (!board.doMove(historicalMove, true)) {
                    replayed = false;
                    break;
                }
            }
            if (replayed && !samePlacement(board.getFen(), currentFen)) {
                replayed = false;
            }
        }
        if (!replayed) {
            board.loadFromFen(Objects.requireNonNull(currentFen, "currentFen must not be null"));
        }

        String fenBefore = board.getFen();
        Side activeSide = board.getSideToMove();
        Piece promoPiece = toChessLibPromotion(activeSide, promotion);

        Move matchedLegalMove = board.legalMoves().stream()
                .filter(m -> m.getFrom() == from && m.getTo() == to)
                .filter(m -> {
                    if (m.getPromotion() == Piece.NONE) {
                        return promoPiece == Piece.NONE;
                    }
                    return promoPiece == Piece.NONE
                            ? m.getPromotion().getPieceType() == PieceType.QUEEN
                            : m.getPromotion() == promoPiece;
                })
                .findFirst()
                .orElse(null);

        if (matchedLegalMove == null) {
            return MoveValidationResult.rejected("Movimento ilegal pelas regras do xadrez.");
        }

        String san;
        try {
            MoveList sanList = new MoveList(fenBefore);
            sanList.add(matchedLegalMove);
            String[] encoded = sanList.toSanArray();
            san = encoded.length > 0 ? encoded[0] : matchedLegalMove.toString();
        } catch (MoveConversionException e) {
            san = matchedLegalMove.toString();
        }

        if (!board.doMove(matchedLegalMove, true)) {
            return MoveValidationResult.rejected("Falha ao aplicar movimento.");
        }

        PromotionPiece appliedPromo = toDomainPromotion(matchedLegalMove.getPromotion());
        return MoveValidationResult.accepted(
                matchedLegalMove.toString().toLowerCase(Locale.ROOT),
                san,
                squareName(matchedLegalMove.getFrom()),
                squareName(matchedLegalMove.getTo()),
                appliedPromo,
                snapshot(board)
        );
    }

    @Override
    public Character pieceSymbolAt(String fen, String square) {
        Square sq = parseSquare(square);
        if (sq == null) {
            return null;
        }
        Board board = new Board();
        board.loadFromFen(Objects.requireNonNull(fen, "fen must not be null"));
        Piece piece = board.getPiece(sq);
        if (piece == Piece.NONE) {
            return null;
        }
        String sym = piece.getFenSymbol();
        return sym != null && !sym.isEmpty() ? sym.charAt(0) : null;
    }

    @Override
    public PieceColor sideToMove(String fen) {
        Board board = new Board();
        board.loadFromFen(Objects.requireNonNull(fen, "fen must not be null"));
        return board.getSideToMove() == Side.WHITE ? PieceColor.WHITE : PieceColor.BLACK;
    }

    @Override
    public boolean hasSufficientMatingMaterial(String fen, PieceColor side) {
        Board board = new Board();
        board.loadFromFen(Objects.requireNonNull(fen, "fen must not be null"));
        Side targetSide = Objects.requireNonNull(side, "side must not be null") == PieceColor.WHITE
                ? Side.WHITE
                : Side.BLACK;

        int knights = 0;
        boolean hasLightBishop = false;
        boolean hasDarkBishop = false;
        for (Square sq : Square.values()) {
            if (sq == Square.NONE) {
                continue;
            }
            Piece piece = board.getPiece(sq);
            if (piece == Piece.NONE || piece.getPieceSide() != targetSide) {
                continue;
            }
            PieceType type = piece.getPieceType();
            if (type == PieceType.PAWN || type == PieceType.ROOK || type == PieceType.QUEEN) {
                return true;
            }
            if (type == PieceType.KNIGHT) {
                knights++;
            } else if (type == PieceType.BISHOP) {
                boolean isLight = (sq.getRank().ordinal() + sq.getFile().ordinal()) % 2 == 1;
                if (isLight) {
                    hasLightBishop = true;
                } else {
                    hasDarkBishop = true;
                }
            }
        }
        boolean hasAnyBishop = hasLightBishop || hasDarkBishop;
        if (hasAnyBishop && knights >= 1) {
            return true;
        }
        if (hasLightBishop && hasDarkBishop) {
            return true;
        }
        return knights >= 2;
    }

    @Override
    public String buildPgn(PgnMetadata metadata, List<MoveRecord> moves) {
        Objects.requireNonNull(metadata, "metadata must not be null");
        Objects.requireNonNull(moves, "moves must not be null");

        StringBuilder sb = new StringBuilder();
        appendTag(sb, "Event", metadata.eventName());
        appendTag(sb, "Site", metadata.siteName());
        appendTag(sb, "Date", PGN_DATE_FORMAT.format(metadata.matchDate()));
        appendTag(sb, "Round", "-");
        appendTag(sb, "White", metadata.whitePlayerName());
        appendTag(sb, "Black", metadata.blackPlayerName());
        appendTag(sb, "Result", metadata.result().pgnNotation());
        appendTag(sb, "TimeControl", metadata.timeControl().toPgnTagValue());
        appendTag(sb, "Termination", pgnTerminationValue(metadata.terminationReason()));
        if (metadata.initialFen() != null && !STANDARD_INITIAL_FEN.equals(metadata.initialFen())) {
            appendTag(sb, "SetUp", "1");
            appendTag(sb, "FEN", metadata.initialFen());
        }
        sb.append('\n');

        for (int i = 0; i < moves.size(); i++) {
            MoveRecord move = moves.get(i);
            if (i % 2 == 0) {
                sb.append((i / 2) + 1).append(". ");
            }
            sb.append(move.san()).append(' ');
        }
        sb.append(metadata.result().pgnNotation()).append('\n');
        return sb.toString();
    }

    private static String pgnTerminationValue(TerminationReason reason) {
        return switch (reason) {
            case TIME_OUT, TIME_OUT_INSUFFICIENT_MATERIAL -> "time forfeit";
            case DISCONNECT_TIMEOUT -> "abandoned";
            default -> "normal";
        };
    }

    private static void appendTag(StringBuilder sb, String key, String value) {
        String escaped = value.replace("\\", "\\\\").replace("\"", "\\\"");
        sb.append('[').append(key).append(" \"").append(escaped).append("\"]\n");
    }

    private static ChessPositionState snapshot(Board board) {
        PieceColor side = board.getSideToMove() == Side.WHITE ? PieceColor.WHITE : PieceColor.BLACK;
        boolean inCheck = board.isKingAttacked();
        String kingSquare = inCheck ? squareName(board.getKingSquare(board.getSideToMove())) : null;
        boolean checkmate = board.isMated();
        boolean stalemate = board.isStaleMate();
        boolean insufficient = board.isInsufficientMaterial();
        boolean threefold = board.isRepetition();
        boolean fiftyMove = board.getHalfMoveCounter() != null && board.getHalfMoveCounter() >= 100;
        return new ChessPositionState(
                board.getFen(),
                side,
                inCheck,
                kingSquare,
                checkmate,
                stalemate,
                insufficient,
                threefold,
                fiftyMove
        );
    }

    private static boolean samePlacement(String fenA, String fenB) {
        if (fenA == null || fenB == null) {
            return false;
        }
        String placementA = fenA.split(" ")[0];
        String placementB = fenB.split(" ")[0];
        return placementA.equals(placementB);
    }

    private static Square parseSquare(String sq) {
        if (sq == null || sq.length() != 2) {
            return null;
        }
        try {
            return Square.valueOf(sq.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String squareName(Square sq) {
        return sq.value().toLowerCase(Locale.ROOT);
    }

    private static Piece toChessLibPromotion(Side side, PromotionPiece promo) {
        if (promo == null) {
            return Piece.NONE;
        }
        PieceType type = switch (promo) {
            case QUEEN -> PieceType.QUEEN;
            case ROOK -> PieceType.ROOK;
            case BISHOP -> PieceType.BISHOP;
            case KNIGHT -> PieceType.KNIGHT;
        };
        return Piece.make(side, type);
    }

    private static PromotionPiece toDomainPromotion(Piece piece) {
        if (piece == null || piece == Piece.NONE) {
            return null;
        }
        return switch (piece.getPieceType()) {
            case QUEEN -> PromotionPiece.QUEEN;
            case ROOK -> PromotionPiece.ROOK;
            case BISHOP -> PromotionPiece.BISHOP;
            case KNIGHT -> PromotionPiece.KNIGHT;
            default -> null;
        };
    }
}
