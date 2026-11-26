-- Apply only to an authorized environment before enabling games.campaign.enabled.
BEGIN;
CREATE TABLE IF NOT EXISTS games_campaign_schedule (
    singleton boolean PRIMARY KEY DEFAULT true CHECK (singleton),
    zone varchar(80) NOT NULL DEFAULT 'Asia/Kolkata',
    feed char(5) NOT NULL DEFAULT '08:00',
    story char(5) NOT NULL DEFAULT '08:05',
    reel char(5) NOT NULL DEFAULT '18:00',
    paused boolean NOT NULL DEFAULT true,
    automatic_simulation boolean NOT NULL DEFAULT false
);
INSERT INTO games_campaign_schedule DEFAULT VALUES ON CONFLICT (singleton) DO NOTHING;

CREATE TABLE IF NOT EXISTS games_campaign_publication (
    day date NOT NULL,
    channel varchar(8) NOT NULL CHECK (channel IN ('feed','story','reel')),
    state varchar(12) NOT NULL CHECK (state IN ('simulated','failed')),
    attempts integer NOT NULL CHECK (attempts BETWEEN 1 AND 3),
    PRIMARY KEY (day, channel)
);

CREATE TABLE IF NOT EXISTS games_campaign_count (
    day date NOT NULL,
    game varchar(24) NOT NULL,
    event varchar(20) NOT NULL,
    source varchar(10) NOT NULL,
    campaign varchar(32) NOT NULL,
    event_count bigint NOT NULL,
    seconds_sum bigint NOT NULL,
    PRIMARY KEY (day, game, event, source, campaign)
);
COMMIT;
