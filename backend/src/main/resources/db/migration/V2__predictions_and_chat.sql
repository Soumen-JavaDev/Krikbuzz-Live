CREATE TABLE predictions (
    id            UUID        NOT NULL,
    match_id      VARCHAR(64) NOT NULL,
    user_id       UUID        NOT NULL,
    innings       INT         NOT NULL,
    over_number   INT         NOT NULL,
    bucket        VARCHAR(20) NOT NULL,
    points        INT         NOT NULL DEFAULT 0,
    status        VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_predictions PRIMARY KEY (id),
    CONSTRAINT fk_predictions_match FOREIGN KEY (match_id) REFERENCES matches (id) ON DELETE CASCADE,
    CONSTRAINT fk_predictions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uk_predictions_match_user_over UNIQUE (match_id, user_id, innings, over_number),
    CONSTRAINT chk_predictions_innings CHECK (innings >= 1 AND innings <= 2),
    CONSTRAINT chk_predictions_over_positive CHECK (over_number >= 1),
    CONSTRAINT chk_predictions_bucket CHECK (bucket IN ('ZERO_TO_FIVE', 'SIX_TO_TEN', 'ELEVEN_PLUS')),
    CONSTRAINT chk_predictions_status CHECK (status IN ('PENDING', 'SCORED', 'LOCKED')),
    CONSTRAINT chk_predictions_points CHECK (points >= 0)
);

CREATE TABLE chat_messages (
    id                UUID        NOT NULL,
    match_id          VARCHAR(64) NOT NULL,
    user_id           UUID        NOT NULL,
    text              VARCHAR(500) NOT NULL,
    moderation_status VARCHAR(20) NOT NULL DEFAULT 'APPROVED',
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_chat_messages PRIMARY KEY (id),
    CONSTRAINT fk_chat_match FOREIGN KEY (match_id) REFERENCES matches (id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT chk_chat_moderation_status CHECK (moderation_status IN ('APPROVED', 'BLOCKED'))
);

CREATE INDEX idx_predictions_match ON predictions (match_id);
CREATE INDEX idx_predictions_match_status ON predictions (match_id, status);
CREATE INDEX idx_chat_match_created ON chat_messages (match_id, created_at);
