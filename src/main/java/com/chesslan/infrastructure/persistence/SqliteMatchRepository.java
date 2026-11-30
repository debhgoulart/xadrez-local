package com.chesslan.infrastructure.persistence;

import com.chesslan.application.port.MatchRepository;
import com.chesslan.domain.model.DomainEnums.GameResult;
import com.chesslan.domain.model.DomainEnums.PieceColor;
import com.chesslan.domain.model.DomainEnums.PromotionPiece;
import com.chesslan.domain.model.DomainEnums.TerminationReason;
import com.chesslan.domain.model.DomainEnums.TimeControlCategory;
import com.chesslan.domain.model.MoveRecord;
import com.chesslan.domain.model.StoredMatch;
import com.chesslan.domain.model.TimeControl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Idempotent SQLite persistence for completed matches and offline replay.
 */
public final class SqliteMatchRepository implements MatchRepository {

    private final SqliteConnectionFactory connectionFactory;

    public SqliteMatchRepository(SqliteConnectionFactory connectionFactory) {
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory must not be null");
    }

    @Override
    public void saveIdempotent(StoredMatch match) {
        Objects.requireNonNull(match, "match must not be null");
        String insertMatchSql = """
                INSERT OR IGNORE INTO matches (
                    match_id, match_name, local_player_color, white_player_name, black_player_name,
                    result, termination_reason, initial_fen, pgn_text, move_count,
                    started_at, ended_at, saved_at,
                    time_control_category, initial_time_seconds, increment_seconds, time_control_label
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        String insertMoveSql = """
                INSERT OR IGNORE INTO match_moves (
                    match_id, ply_index, uci, san, from_square, to_square,
                    promotion_piece, fen_after, is_check, played_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection conn = connectionFactory.openConnection()) {
            conn.setAutoCommit(false);
            try {
                int inserted;
                try (PreparedStatement ps = conn.prepareStatement(insertMatchSql)) {
                    ps.setString(1, match.matchId().toString());
                    ps.setString(2, match.matchName());
                    ps.setString(3, match.localPlayerColor().name());
                    ps.setString(4, match.whitePlayerName());
                    ps.setString(5, match.blackPlayerName());
                    ps.setString(6, match.result().pgnNotation());
                    ps.setString(7, match.terminationReason().name());
                    ps.setString(8, match.initialFen());
                    ps.setString(9, match.pgnText());
                    ps.setInt(10, match.moveCount());
                    ps.setString(11, match.startedAt().toString());
                    ps.setString(12, match.endedAt().toString());
                    ps.setString(13, Instant.now().toString());
                    ps.setString(14, match.timeControl().category().name());
                    ps.setInt(15, match.timeControl().initialTimeSeconds());
                    ps.setInt(16, match.timeControl().incrementSeconds());
                    ps.setString(17, match.timeControl().label());
                    inserted = ps.executeUpdate();
                }

                if (inserted > 0) {
                    try (PreparedStatement psMove = conn.prepareStatement(insertMoveSql)) {
                        for (MoveRecord move : match.moves()) {
                            psMove.setString(1, match.matchId().toString());
                            psMove.setInt(2, move.plyIndex());
                            psMove.setString(3, move.uci());
                            psMove.setString(4, move.san());
                            psMove.setString(5, move.fromSquare());
                            psMove.setString(6, move.toSquare());
                            psMove.setString(7, move.promotionPiece() != null ? move.promotionPiece().name() : null);
                            psMove.setString(8, move.fenAfter());
                            psMove.setInt(9, move.isCheck() ? 1 : 0);
                            psMove.setString(10, move.playedAt().toString());
                            psMove.addBatch();
                        }
                        psMove.executeBatch();
                    }
                }
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw new IllegalStateException("Failed to persist match " + match.matchId(), e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("SQLite error saving match", e);
        }
    }

    @Override
    public List<MatchSummary> findAllOrderedByDateDesc() {
        String sql = """
                SELECT match_id, match_name, local_player_color, white_player_name, black_player_name,
                       result, termination_reason, move_count, ended_at,
                       time_control_category, initial_time_seconds, increment_seconds, time_control_label
                FROM matches
                ORDER BY ended_at DESC
                """;
        List<MatchSummary> list = new ArrayList<>();
        try (Connection conn = connectionFactory.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new MatchSummary(
                        UUID.fromString(rs.getString("match_id")),
                        rs.getString("match_name"),
                        PieceColor.valueOf(rs.getString("local_player_color")),
                        rs.getString("white_player_name"),
                        rs.getString("black_player_name"),
                        GameResult.fromPgnNotation(rs.getString("result")),
                        TerminationReason.valueOf(rs.getString("termination_reason")),
                        rs.getInt("move_count"),
                        Instant.parse(rs.getString("ended_at")),
                        readTimeControl(rs)
                ));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to list matches", e);
        }
    }

    @Override
    public Optional<StoredMatch> findById(UUID matchId) {
        Objects.requireNonNull(matchId, "matchId must not be null");
        String matchSql = """
                SELECT match_id, match_name, local_player_color, white_player_name, black_player_name,
                       result, termination_reason, initial_fen, pgn_text, move_count, started_at, ended_at,
                       time_control_category, initial_time_seconds, increment_seconds, time_control_label
                FROM matches
                WHERE match_id = ?
                """;
        String movesSql = """
                SELECT ply_index, uci, san, from_square, to_square, promotion_piece, fen_after, is_check, played_at
                FROM match_moves
                WHERE match_id = ?
                ORDER BY ply_index ASC
                """;
        try (Connection conn = connectionFactory.openConnection();
             PreparedStatement psMatch = conn.prepareStatement(matchSql)) {
            psMatch.setString(1, matchId.toString());
            try (ResultSet rs = psMatch.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                List<MoveRecord> moves = new ArrayList<>();
                try (PreparedStatement psMoves = conn.prepareStatement(movesSql)) {
                    psMoves.setString(1, matchId.toString());
                    try (ResultSet rsMoves = psMoves.executeQuery()) {
                        while (rsMoves.next()) {
                            String promo = rsMoves.getString("promotion_piece");
                            moves.add(new MoveRecord(
                                    rsMoves.getInt("ply_index"),
                                    rsMoves.getString("uci"),
                                    rsMoves.getString("san"),
                                    rsMoves.getString("from_square"),
                                    rsMoves.getString("to_square"),
                                    promo != null ? PromotionPiece.valueOf(promo) : null,
                                    rsMoves.getString("fen_after"),
                                    rsMoves.getInt("is_check") == 1,
                                    Instant.parse(rsMoves.getString("played_at"))
                            ));
                        }
                    }
                }
                return Optional.of(new StoredMatch(
                        UUID.fromString(rs.getString("match_id")),
                        rs.getString("match_name"),
                        PieceColor.valueOf(rs.getString("local_player_color")),
                        rs.getString("white_player_name"),
                        rs.getString("black_player_name"),
                        GameResult.fromPgnNotation(rs.getString("result")),
                        TerminationReason.valueOf(rs.getString("termination_reason")),
                        rs.getString("initial_fen"),
                        rs.getString("pgn_text"),
                        rs.getInt("move_count"),
                        Instant.parse(rs.getString("started_at")),
                        Instant.parse(rs.getString("ended_at")),
                        moves,
                        readTimeControl(rs)
                ));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load match " + matchId, e);
        }
    }

    private static TimeControl readTimeControl(ResultSet rs) throws SQLException {
        String categoryRaw = rs.getString("time_control_category");
        if (categoryRaw == null || categoryRaw.isBlank()) {
            return TimeControl.noClock();
        }
        try {
            TimeControlCategory category = TimeControlCategory.valueOf(categoryRaw);
            int initialSeconds = rs.getInt("initial_time_seconds");
            int incrementSeconds = rs.getInt("increment_seconds");
            String label = rs.getString("time_control_label");
            return new TimeControl(category, initialSeconds, incrementSeconds, label);
        } catch (IllegalArgumentException e) {
            return TimeControl.noClock();
        }
    }
}
