ALTER TABLE balls
    ADD COLUMN commentary_attempts INT NOT NULL DEFAULT 0,
    ADD COLUMN commentary_claimed_at TIMESTAMPTZ,
    ADD COLUMN commentary_updated_at TIMESTAMPTZ;

ALTER TABLE balls
    ADD CONSTRAINT chk_balls_commentary_attempts CHECK (commentary_attempts >= 0);

CREATE INDEX idx_balls_commentary_pending
    ON balls (commentary_status, seq ASC)
    WHERE commentary_status = 'PENDING';
