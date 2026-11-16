-- Additive only. Back up DB and apply through authorized deployment. NOT applied
-- in this phase -- "unlimited mock test engine PHASE 4" explicitly excludes
-- production deployment; this file documents the schema the new entities
-- (QuestionExposure, Question.sourceQuestionId) expect once it is applied.
BEGIN;

-- Durable, exam-agnostic per-student question-exposure history. See
-- QuestionExposure.java's own Javadoc for exactly when a row is written
-- (attempt START, not mere quiz generation) and why one row per exposure
-- EVENT rather than one row per (student, question) pair.
CREATE TABLE IF NOT EXISTS question_exposures (
    id BIGSERIAL PRIMARY KEY,
    user_details_id BIGINT NOT NULL,
    exam_category VARCHAR(50) NOT NULL,
    question_id VARCHAR(100) NOT NULL,
    semantic_group_id VARCHAR(100),
    approved_bank_version_id VARCHAR(100) NOT NULL,
    tier VARCHAR(20),
    quiz_id BIGINT NOT NULL,
    attempt_id BIGINT NOT NULL,
    exposed_at TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_question_exposures_user_exam ON question_exposures (user_details_id, exam_category);
CREATE INDEX IF NOT EXISTS idx_question_exposures_attempt ON question_exposures (attempt_id);

-- The REAL bank question ID (e.g. "AGN-RY2027-GD-001"), captured at
-- generation time -- previously discarded once GdQuestionBankService.Item's
-- own sourceId was turned into a Question DB row (confirmed: no existing
-- column stores it anywhere, in either the static-form or any other
-- generation path). Nullable: existing rows and any generation path that
-- doesn't populate it (nothing is required to) stay exactly as they are.
ALTER TABLE questions ADD COLUMN IF NOT EXISTS source_question_id VARCHAR(100);

COMMIT;
-- Rollback: DROP TABLE question_exposures; ALTER TABLE questions DROP COLUMN source_question_id;
-- (safe either way -- nothing existing reads either addition).
