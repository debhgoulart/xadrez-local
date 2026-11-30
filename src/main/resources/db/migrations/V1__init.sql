CREATE TABLE IF NOT EXISTS schema_migrations (
    version INTEGER PRIMARY KEY,
    applied_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS player_profile (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    player_id TEXT NOT NULL,
    display_name TEXT NOT NULL,
    theme_mode TEXT NOT NULL DEFAULT 'DARK',
    show_coordinates INTEGER NOT NULL DEFAULT 1,
    preferred_interface TEXT,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS matches (
    match_id TEXT PRIMARY KEY,
    match_name TEXT NOT NULL,
    local_player_color TEXT NOT NULL,
    white_player_name TEXT NOT NULL,
    black_player_name TEXT NOT NULL,
    result TEXT NOT NULL,
    termination_reason TEXT NOT NULL,
    initial_fen TEXT NOT NULL,
    pgn_text TEXT NOT NULL,
    move_count INTEGER NOT NULL,
    started_at TEXT NOT NULL,
    ended_at TEXT NOT NULL,
    saved_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_matches_ended_at ON matches(ended_at DESC);
CREATE INDEX IF NOT EXISTS idx_matches_players ON matches(white_player_name, black_player_name);

CREATE TABLE IF NOT EXISTS match_moves (
    match_id TEXT NOT NULL,
    ply_index INTEGER NOT NULL,
    uci TEXT NOT NULL,
    san TEXT NOT NULL,
    from_square TEXT NOT NULL,
    to_square TEXT NOT NULL,
    promotion_piece TEXT,
    fen_after TEXT NOT NULL,
    is_check INTEGER NOT NULL DEFAULT 0,
    played_at TEXT NOT NULL,
    PRIMARY KEY (match_id, ply_index),
    FOREIGN KEY (match_id) REFERENCES matches(match_id) ON DELETE CASCADE
);
