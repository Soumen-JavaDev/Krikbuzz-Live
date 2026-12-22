-- V1: Initial schema for Krikbuzz Live (users, matches, balls)

CREATE TABLE users (
    id            UUID         NOT NULL,
    name          VARCHAR(120) NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('FAN', 'ADMIN'))
);

CREATE TABLE matches (
    id              VARCHAR(64)  NOT NULL,
    name            VARCHAR(180) NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    current_innings INT          NOT NULL DEFAULT 1,
    total_runs      INT          NOT NULL DEFAULT 0,
    total_wickets   INT          NOT NULL DEFAULT 0,
    legal_balls     INT          NOT NULL DEFAULT 0,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_matches PRIMARY KEY (id),
    CONSTRAINT chk_matches_status CHECK (status IN ('UPCOMING', 'LIVE', 'COMPLETED')),
    CONSTRAINT chk_matches_current_innings CHECK (current_innings >= 1 AND current_innings <= 2),
    CONSTRAINT chk_matches_totals_non_negative CHECK (total_runs >= 0 AND total_wickets >= 0 AND legal_balls >= 0)
);

CREATE TABLE balls (
    id             UUID        NOT NULL,
    match_id       VARCHAR(64) NOT NULL,
    seq            INT         NOT NULL,
    innings        INT         NOT NULL,
    over_number    INT         NOT NULL,
    ball_number    INT         NOT NULL,
    runs           INT         NOT NULL DEFAULT 0,
    extras         INT         NOT NULL DEFAULT 0,
    extra_type     VARCHAR(20) NOT NULL DEFAULT 'NONE',
    wicket         BOOLEAN     NOT NULL DEFAULT FALSE,
    dismissal_type VARCHAR(20),
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_balls PRIMARY KEY (id),
    CONSTRAINT fk_balls_match FOREIGN KEY (match_id) REFERENCES matches (id) ON DELETE CASCADE,
    CONSTRAINT uk_balls_match_seq UNIQUE (match_id, seq),
    CONSTRAINT chk_balls_seq_positive CHECK (seq >= 1),
    CONSTRAINT chk_balls_innings CHECK (innings >= 1 AND innings <= 2),
    CONSTRAINT chk_balls_over_positive CHECK (over_number >= 1),
    CONSTRAINT chk_balls_ball_non_negative CHECK (ball_number >= 0),
    CONSTRAINT chk_balls_runs_non_negative CHECK (runs >= 0 AND extras >= 0),
    CONSTRAINT chk_balls_extra_type CHECK (extra_type IN ('NONE', 'WIDE', 'NO_BALL', 'BYE', 'LEG_BYE')),
    CONSTRAINT chk_balls_dismissal_type CHECK (
        dismissal_type IS NULL OR dismissal_type IN ('BOWLED', 'CAUGHT', 'LBW', 'RUN_OUT', 'STUMPED', 'HIT_WICKET')
    )
);

CREATE INDEX idx_balls_match_innings_over ON balls (match_id, innings, over_number);
