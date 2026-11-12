-- GD only. Nullable additive metadata; legacy quizzes remain unchanged.
-- Apply once to the shared application DB only after deployment authorization.
BEGIN;
ALTER TABLE quizzes ADD COLUMN IF NOT EXISTS gd_source_binding TEXT;
COMMIT;
-- Rollback application first. Retain this nullable column and historical bindings;
-- do not drop it while any GD attempts/quiz snapshots must be retained.
