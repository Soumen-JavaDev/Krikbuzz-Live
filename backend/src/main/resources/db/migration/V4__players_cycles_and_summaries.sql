-- V4: Player attribution, looping match cycles, commentary metadata, and AI innings summaries

ALTER TABLE matches
    ADD COLUMN cycle INT NOT NULL DEFAULT 1;
ALTER TABLE matches
    ADD COLUMN first_innings_runs INT;
ALTER TABLE matches
    ADD COLUMN first_innings_wickets INT;
ALTER TABLE matches
    ADD CONSTRAINT chk_matches_cycle_positive CHECK (cycle >= 1);

ALTER TABLE balls
    ADD COLUMN cycle INT NOT NULL DEFAULT 1;
ALTER TABLE balls
    ADD COLUMN batter_name VARCHAR(80);
ALTER TABLE balls
    ADD COLUMN bowler_name VARCHAR(80);
ALTER TABLE balls
    ADD COLUMN commentary_source VARCHAR(20);
ALTER TABLE balls
    ADD CONSTRAINT chk_balls_cycle_positive CHECK (cycle >= 1);

CREATE INDEX idx_balls_match_cycle_innings_over ON balls (match_id, cycle, innings, over_number);

ALTER TABLE predictions
    ADD COLUMN cycle INT NOT NULL DEFAULT 1;
ALTER TABLE predictions
    ADD CONSTRAINT chk_predictions_cycle_positive CHECK (cycle >= 1);
ALTER TABLE predictions
    DROP CONSTRAINT uk_predictions_match_user_over;
ALTER TABLE predictions
    ADD CONSTRAINT uk_predictions_match_cycle_user_over UNIQUE (match_id, cycle, user_id, innings, over_number);

CREATE TABLE innings_summaries (
    id            UUID          NOT NULL,
    match_id      VARCHAR(64)   NOT NULL,
    cycle         INT           NOT NULL,
    innings       INT           NOT NULL,
    total_runs    INT           NOT NULL,
    total_wickets INT           NOT NULL,
    legal_balls   INT           NOT NULL,
    highlight_1   VARCHAR(400)  NOT NULL,
    highlight_2   VARCHAR(400)  NOT NULL,
    highlight_3   VARCHAR(400)  NOT NULL,
    source        VARCHAR(20)   NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_innings_summaries PRIMARY KEY (id),
    CONSTRAINT fk_innings_summaries_match FOREIGN KEY (match_id) REFERENCES matches (id) ON DELETE CASCADE,
    CONSTRAINT uk_innings_summary_unique UNIQUE (match_id, cycle, innings),
    CONSTRAINT chk_innings_summaries_cycle CHECK (cycle >= 1),
    CONSTRAINT chk_innings_summaries_innings CHECK (innings >= 1 AND innings <= 2),
    CONSTRAINT chk_innings_summaries_source CHECK (source IN ('AI', 'FALLBACK'))
);

CREATE INDEX idx_innings_summaries_match_created ON innings_summaries (match_id, created_at);
