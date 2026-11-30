---
name: "chess-domain-logic"
description: "Chess rules delegation via ChessEnginePort (chesslib), SAN/FEN/PGN handling, special moves, and deterministic offline replay."
---

# Chess Domain Logic — ChessLAN

## Library-First Rules Delegation

- All official FIDE rules (legal move generation, castling, en passant, promotion, check, checkmate, stalemate, insufficient material, threefold repetition, 50-move rule), FEN parsing/export, and PGN formatting are delegated to `ChessLibEngineAdapter` implementing `ChessEnginePort`.
- Do NOT duplicate chess move legality rules inside UI components or network handlers.

## Determinism & Replay

- Every `MoveRecord` stores `plyIndex`, `uci`, `san`, `fromSquare`, `toSquare`, `promotionPiece`, `fenAfter`, `isCheck`, and `playedAt`.
- Replay navigates `[initialFen, move_1.fenAfter, ..., move_n.fenAfter]` deterministically without requiring network connectivity or re-simulating rules on every step.
- PGN tags MUST include `[Event]`, `[Site]`, `[Date]`, `[White]`, `[Black]`, `[Result]`, and `[Termination]`.
