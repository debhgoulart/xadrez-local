package com.chesslan.domain.model;

/**
 * Core domain enumerations for ChessLAN.
 */
public final class DomainEnums {

    private DomainEnums() {
    }

    public enum PieceColor {
        WHITE,
        BLACK;

        public PieceColor opposite() {
            return this == WHITE ? BLACK : WHITE;
        }
    }

    public enum ColorPreference {
        WHITE,
        BLACK,
        RANDOM
    }

    public enum ThemeMode {
        DARK,
        LIGHT
    }

    public enum SessionStatus {
        IN_PROGRESS,
        FINISHED
    }

    public enum LobbyStatus {
        WAITING_FOR_PLAYER,
        IN_PROGRESS,
        CLOSED
    }

    public enum AdapterKind {
        PHYSICAL_LAN,
        VIRTUAL_VPN,
        OTHER
    }

    public enum PromotionPiece {
        QUEEN('q'),
        ROOK('r'),
        BISHOP('b'),
        KNIGHT('n');

        private final char uciChar;

        PromotionPiece(char uciChar) {
            this.uciChar = uciChar;
        }

        public char uciChar() {
            return uciChar;
        }

        public static PromotionPiece fromUciChar(char c) {
            char lower = Character.toLowerCase(c);
            for (PromotionPiece piece : values()) {
                if (piece.uciChar == lower) {
                    return piece;
                }
            }
            throw new IllegalArgumentException("Invalid promotion piece character: " + c);
        }
    }

    public enum GameResult {
        WHITE_WIN("1-0"),
        BLACK_WIN("0-1"),
        DRAW("1/2-1/2");

        private final String pgnNotation;

        GameResult(String pgnNotation) {
            this.pgnNotation = pgnNotation;
        }

        public String pgnNotation() {
            return pgnNotation;
        }

        public static GameResult fromPgnNotation(String notation) {
            for (GameResult result : values()) {
                if (result.pgnNotation.equals(notation)) {
                    return result;
                }
            }
            throw new IllegalArgumentException("Unknown PGN result: " + notation);
        }
    }

    public enum TimeControlCategory {
        NO_CLOCK,
        BULLET,
        BLITZ,
        RAPID,
        CLASSICAL,
        CUSTOM
    }

    public enum TerminationReason {
        CHECKMATE,
        STALEMATE,
        INSUFFICIENT_MATERIAL,
        THREEFOLD_REPETITION,
        FIFTY_MOVE_RULE,
        MUTUAL_AGREEMENT,
        RESIGNATION,
        DISCONNECT_TIMEOUT,
        TIME_OUT,
        TIME_OUT_INSUFFICIENT_MATERIAL
    }
}
