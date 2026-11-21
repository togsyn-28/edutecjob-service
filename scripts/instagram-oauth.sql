BEGIN;
CREATE TABLE IF NOT EXISTS instagram_oauth_link (
    singleton boolean PRIMARY KEY DEFAULT TRUE CHECK (singleton),
    attempt uuid,
    admin_subject text,
    state_hash bytea,
    session_hash bytea,
    state_expires timestamptz,
    account_id text,
    username text,
    token_ciphertext bytea,
    token_expires timestamptz
);
ALTER TABLE instagram_oauth_link
    ADD COLUMN IF NOT EXISTS portfolio_id text,
    ADD COLUMN IF NOT EXISTS config_id text;
INSERT INTO instagram_oauth_link (singleton) VALUES (TRUE) ON CONFLICT DO NOTHING;
COMMIT;
