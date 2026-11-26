BEGIN;
CREATE TABLE IF NOT EXISTS games_campaign_live (
    day date NOT NULL,
    channel varchar(8) NOT NULL CHECK (channel IN ('feed','story','reel')),
    asset_key varchar(128) NOT NULL,
    caption varchar(2200) NOT NULL,
    scheduled boolean NOT NULL,
    state varchar(16) NOT NULL CHECK (state IN ('queued','processing','submitting','published','failed','needs_review')),
    container_id varchar(32),
    media_id varchar(32),
    reason varchar(40),
    attempts integer NOT NULL CHECK (attempts BETWEEN 1 AND 3),
    checks integer NOT NULL DEFAULT 0,
    next_at timestamptz NOT NULL,
    lease_until timestamptz NOT NULL DEFAULT '-infinity',
    PRIMARY KEY (day, channel)
);

CREATE TABLE IF NOT EXISTS games_campaign_rotation (
    effective_day date PRIMARY KEY,
    categories text[] NOT NULL CHECK (cardinality(categories) BETWEEN 1 AND 10)
);

CREATE TABLE IF NOT EXISTS games_player_session (
    id uuid PRIMARY KEY,
    subject varchar(128) NOT NULL,
    day date NOT NULL,
    game varchar(20) NOT NULL,
    eligible boolean NOT NULL DEFAULT false,
    started_at timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz,
    seconds integer CHECK (seconds >= 0),
    UNIQUE(subject, day)
);
CREATE INDEX IF NOT EXISTS games_player_rank ON games_player_session (game, day, seconds)
    WHERE completed_at IS NOT NULL AND eligible;
COMMIT;
