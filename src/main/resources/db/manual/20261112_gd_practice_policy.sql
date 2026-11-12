-- GD-only nullable additions. Back up DB and apply through authorized deployment.
BEGIN;
ALTER TABLE attempts ADD COLUMN IF NOT EXISTS scoring_mode VARCHAR(255);
ALTER TABLE attempts ADD COLUMN IF NOT EXISTS scoring_policy_id VARCHAR(255);
ALTER TABLE attempts ADD COLUMN IF NOT EXISTS scoring_policy_version VARCHAR(255);
ALTER TABLE attempts ADD COLUMN IF NOT EXISTS gd_practice_policy_snapshot TEXT;
ALTER TABLE attempts ADD COLUMN IF NOT EXISTS gd_practice_result_snapshot TEXT;
COMMIT;
-- Rollback by disabling practice flags; retain columns and immutable results.
