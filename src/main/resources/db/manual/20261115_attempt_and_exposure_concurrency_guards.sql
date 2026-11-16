-- Additive only. Back up DB and apply through authorized deployment. NOT applied
-- in this phase -- "unlimited mock test engine PHASE 4 completion" explicitly
-- excludes production deployment. Closes a real race window: findResumableAttempt()
-- is a plain read, not a lock, in the IN_PROGRESS-does-not-exist-yet case (its own
-- PESSIMISTIC_WRITE lock only protects rows that already exist), so two concurrent
-- "Start Test" calls (double-click, retried network request) could previously both
-- pass that check and both insert an Attempt row, each recording its own full set
-- of QuestionExposure rows. See QuizService.startAttemptInTransaction()/startAttempt().
BEGIN;

-- At most one concurrently open attempt per (quiz, student) -- NOT a universal
-- one-attempt-per-quiz-per-student rule: shared/seeded quizzes are legitimately
-- retaken over time (multiple historical SUBMITTED/EXPIRED rows are fine), only
-- a SECOND simultaneously-IN_PROGRESS one for the same quiz+student is rejected.
CREATE UNIQUE INDEX IF NOT EXISTS uq_attempts_quiz_user_inprogress
    ON attempts (quiz_id, user_details_id)
    WHERE status = 'IN_PROGRESS';

-- Backstop, not expected to ever fire under correct operation: the attempt-level
-- guard above already makes recordGdQuestionExposures() run at most once per real
-- attempt. This exists so that IF some future code path ever violated that (e.g.
-- a bug that re-invoked exposure recording for an already-recorded attempt), the
-- failure mode is a loud, atomic rollback -- never a silent duplicate exposure
-- row inflating a student's apparent repetition history.
CREATE UNIQUE INDEX IF NOT EXISTS uq_question_exposures_attempt_question
    ON question_exposures (attempt_id, question_id);

COMMIT;
-- Rollback: DROP INDEX uq_attempts_quiz_user_inprogress; DROP INDEX uq_question_exposures_attempt_question;
-- (safe either way -- nothing existing depends on either index beyond the new
-- race-recovery code path, which degrades to its pre-existing early-return-only
-- behavior if the index is absent).
