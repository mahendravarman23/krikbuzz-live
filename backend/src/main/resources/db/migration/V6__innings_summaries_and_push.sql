CREATE TABLE innings_summaries (
    id UUID PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    match_cycle_id UUID NOT NULL REFERENCES match_cycles(id) ON DELETE CASCADE,
    innings_id UUID NOT NULL REFERENCES innings(id) ON DELETE CASCADE,
    cycle_number INT NOT NULL,
    innings_number INT NOT NULL,
    batting_team_short VARCHAR(16) NOT NULL,
    total_runs INT NOT NULL,
    wickets INT NOT NULL,
    overs_display VARCHAR(16) NOT NULL,
    highlights_json TEXT NOT NULL,
    source VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_innings_summaries_innings UNIQUE (innings_id),
    CONSTRAINT chk_innings_summaries_source CHECK (source IN ('AI', 'FALLBACK')),
    CONSTRAINT chk_innings_summaries_status CHECK (status IN ('PENDING', 'READY', 'FAILED'))
);

CREATE INDEX idx_innings_summaries_match_created
    ON innings_summaries (match_id, cycle_number DESC, innings_number DESC);
