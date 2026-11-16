package com.togsyn.tech.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

/** One row per (student, real bank question) exposure event -- durable,
 * exam-agnostic per-student question-exposure history for the unlimited-
 * mock-test-engine work (see docs/unlimited-mock-test-engine/). Recorded
 * exactly once, when an attempt is actually STARTED (not merely generated --
 * see QuizService.startAttempt()'s own comment on why), which is the point
 * content is genuinely shown to the student. Abandoned, expired and
 * submitted attempts all count identically as exposure, since all three
 * require having been started; a quiz that was generated but never started
 * never gets a row here at all.
 *
 * Deliberately NOT keyed uniquely per (user, question) -- the same question
 * can and should get a NEW row on a later, separate exposure (a later
 * attempt that legitimately reuses it once the unseen pool is exhausted),
 * so cumulative/previous-attempt overlap can be computed from the real
 * exposure timeline rather than only ever knowing "seen at least once."
 */
@Entity
@Table(name = "question_exposures")
@Getter
@Setter
public class QuestionExposure {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_details_id", nullable = false)
    private Long userDetailsId;

    @Column(name = "exam_category", nullable = false)
    private String examCategory;

    // The REAL bank question ID (e.g. "AGN-RY2027-GD-001"), never the DB
    // Question row's own auto-generated id -- see Question.sourceQuestionId's
    // own Javadoc for why that distinction has to exist at all.
    @Column(name = "question_id", nullable = false)
    private String questionId;

    // Nullable -- the real GD bank has no semantic-equivalence-group concept
    // yet (see GdApprovedQuestionPool's own Javadoc); populated once a real
    // one exists for some exam.
    @Column(name = "semantic_group_id")
    private String semanticGroupId;

    @Column(name = "approved_bank_version_id", nullable = false)
    private String approvedBankVersionId;

    @Column(name = "tier")
    private String tier;

    @Column(name = "quiz_id", nullable = false)
    private Long quizId;

    @Column(name = "attempt_id", nullable = false)
    private Long attemptId;

    @Column(name = "exposed_at", nullable = false)
    private LocalDateTime exposedAt = LocalDateTime.now();
}
