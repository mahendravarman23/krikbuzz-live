-- V2: Core domain schema for Krikbuzz Live
-- Tables: users, teams, players, matches, match_cycles, innings, balls, predictions, leaderboard, chat_messages

CREATE TABLE users (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_users_role CHECK (role IN ('FAN', 'ADMIN'))
);

CREATE UNIQUE INDEX uq_users_email_lower ON users (LOWER(email));

CREATE TABLE teams (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    short_name VARCHAR(10) NOT NULL,
    CONSTRAINT uq_teams_name UNIQUE (name),
    CONSTRAINT uq_teams_short_name UNIQUE (short_name)
);

CREATE TABLE players (
    id UUID PRIMARY KEY,
    team_id UUID NOT NULL REFERENCES teams(id) ON DELETE RESTRICT,
    name VARCHAR(120) NOT NULL,
    playing_role VARCHAR(30) NOT NULL,
    CONSTRAINT chk_players_role CHECK (playing_role IN ('BATTER', 'BOWLER', 'ALL_ROUNDER', 'WICKET_KEEPER'))
);

CREATE INDEX idx_players_team_id ON players (team_id);

CREATE TABLE matches (
    id VARCHAR(64) PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    team_a_id UUID NOT NULL REFERENCES teams(id) ON DELETE RESTRICT,
    team_b_id UUID NOT NULL REFERENCES teams(id) ON DELETE RESTRICT,
    status VARCHAR(30) NOT NULL,
    current_cycle INT NOT NULL DEFAULT 1,
    last_seq BIGINT NOT NULL DEFAULT 0,
    overs_per_innings INT NOT NULL DEFAULT 10,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_matches_different_teams CHECK (team_a_id <> team_b_id),
    CONSTRAINT chk_matches_status CHECK (status IN ('SCHEDULED', 'LIVE', 'COMPLETED')),
    CONSTRAINT chk_matches_current_cycle CHECK (current_cycle >= 1),
    CONSTRAINT chk_matches_last_seq CHECK (last_seq >= 0),
    CONSTRAINT chk_matches_overs CHECK (overs_per_innings > 0 AND overs_per_innings <= 50)
);

CREATE TABLE match_cycles (
    id UUID PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    cycle_number INT NOT NULL,
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ,
    status VARCHAR(30) NOT NULL,
    winner_team_id UUID REFERENCES teams(id) ON DELETE SET NULL,
    CONSTRAINT uq_match_cycles_match_cycle UNIQUE (match_id, cycle_number),
    CONSTRAINT chk_match_cycles_number CHECK (cycle_number >= 1),
    CONSTRAINT chk_match_cycles_status CHECK (status IN ('LIVE', 'COMPLETED'))
);

CREATE INDEX idx_match_cycles_match_id ON match_cycles (match_id);

CREATE TABLE innings (
    id UUID PRIMARY KEY,
    match_cycle_id UUID NOT NULL REFERENCES match_cycles(id) ON DELETE CASCADE,
    innings_number INT NOT NULL,
    batting_team_id UUID NOT NULL REFERENCES teams(id) ON DELETE RESTRICT,
    bowling_team_id UUID NOT NULL REFERENCES teams(id) ON DELETE RESTRICT,
    total_runs INT NOT NULL DEFAULT 0,
    wickets INT NOT NULL DEFAULT 0,
    legal_balls INT NOT NULL DEFAULT 0,
    striker_id UUID REFERENCES players(id) ON DELETE SET NULL,
    non_striker_id UUID REFERENCES players(id) ON DELETE SET NULL,
    current_bowler_id UUID REFERENCES players(id) ON DELETE SET NULL,
    target_runs INT,
    status VARCHAR(30) NOT NULL,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    CONSTRAINT uq_innings_cycle_number UNIQUE (match_cycle_id, innings_number),
    CONSTRAINT chk_innings_number CHECK (innings_number IN (1, 2)),
    CONSTRAINT chk_innings_different_teams CHECK (batting_team_id <> bowling_team_id),
    CONSTRAINT chk_innings_total_runs CHECK (total_runs >= 0),
    CONSTRAINT chk_innings_wickets CHECK (wickets >= 0 AND wickets <= 10),
    CONSTRAINT chk_innings_legal_balls CHECK (legal_balls >= 0),
    CONSTRAINT chk_innings_target_runs CHECK (target_runs IS NULL OR target_runs > 0),
    CONSTRAINT chk_innings_status CHECK (status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED'))
);

CREATE TABLE balls (
    id UUID PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    match_cycle_id UUID NOT NULL REFERENCES match_cycles(id) ON DELETE CASCADE,
    innings_id UUID NOT NULL REFERENCES innings(id) ON DELETE CASCADE,
    seq BIGINT NOT NULL,
    over_number INT NOT NULL,
    delivery_number INT NOT NULL,
    batter_id UUID NOT NULL REFERENCES players(id) ON DELETE RESTRICT,
    non_striker_id UUID NOT NULL REFERENCES players(id) ON DELETE RESTRICT,
    bowler_id UUID NOT NULL REFERENCES players(id) ON DELETE RESTRICT,
    batter_runs INT NOT NULL DEFAULT 0,
    extra_runs INT NOT NULL DEFAULT 0,
    extra_type VARCHAR(20) NOT NULL DEFAULT 'NONE',
    total_runs INT NOT NULL DEFAULT 0,
    is_legal BOOLEAN NOT NULL,
    is_wicket BOOLEAN NOT NULL DEFAULT FALSE,
    wicket_type VARCHAR(30),
    dismissed_player_id UUID REFERENCES players(id) ON DELETE SET NULL,
    score_after INT NOT NULL,
    wickets_after INT NOT NULL,
    legal_balls_after INT NOT NULL,
    commentary TEXT,
    commentary_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_balls_match_seq UNIQUE (match_id, seq),
    CONSTRAINT chk_balls_seq CHECK (seq > 0),
    CONSTRAINT chk_balls_over CHECK (over_number >= 1),
    CONSTRAINT chk_balls_delivery CHECK (delivery_number >= 1),
    CONSTRAINT chk_balls_batter_runs CHECK (batter_runs >= 0),
    CONSTRAINT chk_balls_extra_runs CHECK (extra_runs >= 0),
    CONSTRAINT chk_balls_extra_type CHECK (extra_type IN ('NONE', 'WIDE', 'NO_BALL', 'BYE', 'LEG_BYE')),
    CONSTRAINT chk_balls_total_runs CHECK (total_runs >= 0 AND total_runs = batter_runs + extra_runs),
    CONSTRAINT chk_balls_wicket_consistency CHECK (
        (is_wicket = FALSE AND wicket_type IS NULL AND dismissed_player_id IS NULL)
        OR (is_wicket = TRUE AND wicket_type IS NOT NULL)
    ),
    CONSTRAINT chk_balls_wicket_type CHECK (
        wicket_type IS NULL OR wicket_type IN ('BOWLED', 'CAUGHT', 'LBW', 'RUN_OUT', 'STUMPED', 'HIT_WICKET')
    ),
    CONSTRAINT chk_balls_score_after CHECK (score_after >= 0),
    CONSTRAINT chk_balls_wickets_after CHECK (wickets_after >= 0 AND wickets_after <= 10),
    CONSTRAINT chk_balls_legal_balls_after CHECK (legal_balls_after >= 0),
    CONSTRAINT chk_balls_commentary_status CHECK (commentary_status IN ('PENDING', 'READY', 'FAILED'))
);

CREATE INDEX idx_balls_match_seq ON balls (match_id, seq ASC);
CREATE INDEX idx_balls_innings_over ON balls (innings_id, over_number, seq ASC);

CREATE TABLE predictions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    match_id VARCHAR(64) NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    match_cycle_id UUID NOT NULL REFERENCES match_cycles(id) ON DELETE CASCADE,
    innings_id UUID NOT NULL REFERENCES innings(id) ON DELETE CASCADE,
    over_number INT NOT NULL,
    bucket VARCHAR(10) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    actual_runs INT,
    awarded_points INT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    locked_at TIMESTAMPTZ,
    scored_at TIMESTAMPTZ,
    CONSTRAINT uq_predictions_user_innings_over UNIQUE (user_id, innings_id, over_number),
    CONSTRAINT chk_predictions_over CHECK (over_number >= 1),
    CONSTRAINT chk_predictions_bucket CHECK (bucket IN ('0-5', '6-10', '11+')),
    CONSTRAINT chk_predictions_status CHECK (status IN ('PENDING', 'LOCKED', 'SCORED', 'VOID')),
    CONSTRAINT chk_predictions_actual_runs CHECK (actual_runs IS NULL OR actual_runs >= 0),
    CONSTRAINT chk_predictions_awarded_points CHECK (awarded_points IS NULL OR awarded_points IN (0, 3, 10)),
    CONSTRAINT chk_predictions_scored_fields CHECK (
        status <> 'SCORED' OR (actual_runs IS NOT NULL AND awarded_points IN (0, 3, 10) AND scored_at IS NOT NULL)
    )
);

CREATE INDEX idx_predictions_innings_over_status ON predictions (innings_id, over_number, status);

CREATE TABLE leaderboard (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    match_id VARCHAR(64) NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    total_points INT NOT NULL DEFAULT 0,
    predictions_count INT NOT NULL DEFAULT 0,
    correct_predictions INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_leaderboard_match_user UNIQUE (match_id, user_id),
    CONSTRAINT chk_leaderboard_total_points CHECK (total_points >= 0),
    CONSTRAINT chk_leaderboard_predictions_count CHECK (predictions_count >= 0),
    CONSTRAINT chk_leaderboard_correct_predictions CHECK (
        correct_predictions >= 0 AND correct_predictions <= predictions_count
    )
);

CREATE INDEX idx_leaderboard_match_ranking
    ON leaderboard (match_id, total_points DESC, correct_predictions DESC, updated_at ASC);

CREATE TABLE chat_messages (
    id UUID PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    text VARCHAR(500) NOT NULL,
    moderation_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_chat_text_non_blank CHECK (char_length(trim(text)) > 0),
    CONSTRAINT chk_chat_moderation_status CHECK (moderation_status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_chat_messages_match_history
    ON chat_messages (match_id, moderation_status, created_at DESC);
