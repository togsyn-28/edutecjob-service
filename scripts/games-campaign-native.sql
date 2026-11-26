BEGIN;
CREATE TABLE IF NOT EXISTS games_native_settings (
    singleton boolean PRIMARY KEY CHECK (singleton),
    mode text NOT NULL CHECK (mode IN ('manual','approval','automatic')),
    paused boolean NOT NULL,
    start_day date NOT NULL,
    cadence integer NOT NULL CHECK (cadence BETWEEN 1 AND 7),
    difficulty text NOT NULL CHECK (difficulty IN ('rotate','easy','medium','hard')),
    categories text[] NOT NULL CHECK (cardinality(categories) BETWEEN 1 AND 20),
    channels text[] NOT NULL CHECK (cardinality(channels) BETWEEN 1 AND 3),
    reveal_channel text CHECK (reveal_channel IN ('story','reel'))
);
INSERT INTO games_native_settings VALUES (true,'manual',true,current_date+1,1,'rotate',
 ARRAY['missing-number','zip','spot-difference','tango','matchstick','queens','odd-one-out','sudoku',
 'hidden-object','number-maze','math-riddle','number-connect','visual-reasoning','arithmetic','emoji-math',
 'nonogram','logical-detective','sliding','optical-illusion','patterns'], ARRAY['feed'], 'story')
 ON CONFLICT DO NOTHING;
CREATE TABLE IF NOT EXISTS games_native_puzzle (
    day date PRIMARY KEY,
    fingerprint text NOT NULL UNIQUE,
    definition jsonb NOT NULL
);
CREATE TABLE IF NOT EXISTS games_native_post (
    day date REFERENCES games_native_puzzle(day),
    channel text CHECK (channel IN ('feed','story','reel')),
    reveal boolean NOT NULL,
    approved boolean NOT NULL DEFAULT false,
    attempts integer NOT NULL DEFAULT 0,
    lease_until timestamptz NOT NULL DEFAULT '-infinity',
    reason text,
    PRIMARY KEY(day,channel)
);
ALTER TABLE games_campaign_live ADD COLUMN IF NOT EXISTS native_mode text CHECK (native_mode IN ('approval','automatic'));
COMMIT;
