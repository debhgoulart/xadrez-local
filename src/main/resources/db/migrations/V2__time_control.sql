ALTER TABLE matches ADD COLUMN time_control_category TEXT NOT NULL DEFAULT 'NO_CLOCK';
ALTER TABLE matches ADD COLUMN initial_time_seconds INTEGER NOT NULL DEFAULT 0;
ALTER TABLE matches ADD COLUMN increment_seconds INTEGER NOT NULL DEFAULT 0;
ALTER TABLE matches ADD COLUMN time_control_label TEXT NOT NULL DEFAULT 'Sem relógio';
