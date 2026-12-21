-- V4: Persist innings player/over state for restart recovery, cycle result summary, and query indexes.

ALTER TABLE innings
    ADD COLUMN next_batter_index INT NOT NULL DEFAULT 2,
    ADD COLUMN previous_bowler_id UUID REFERENCES players(id) ON DELETE SET NULL,
    ADD COLUMN current_over_deliveries INT NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_innings_next_batter_index CHECK (next_batter_index >= 2 AND next_batter_index <= 11),
    ADD CONSTRAINT chk_innings_current_over_deliveries CHECK (current_over_deliveries >= 0);

ALTER TABLE match_cycles
    ADD COLUMN result_summary VARCHAR(200);

CREATE INDEX idx_match_cycles_match_status ON match_cycles (match_id, status);
CREATE INDEX idx_innings_cycle_status ON innings (match_cycle_id, status);
CREATE INDEX idx_balls_innings_batter ON balls (innings_id, batter_id);
CREATE INDEX idx_balls_innings_bowler ON balls (innings_id, bowler_id);
