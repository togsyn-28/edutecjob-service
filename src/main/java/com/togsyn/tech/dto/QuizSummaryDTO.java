package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class QuizSummaryDTO {
    private Long id;
    private String title;
    private Integer durationSeconds;
    private Integer questionCount;
    // Set only when the caller has an IN_PROGRESS, not-yet-expired attempt
    // on this quiz -- lets the frontend show "Resume" instead of "Start"
    // and jump straight back in.
    private Long inProgressAttemptId;

    // True for a quiz the caller generated themselves (private, paid or
    // free-tier), false for a shared/seeded practice quiz -- lets the
    // frontend group "My Tests" separately from shared ones.
    private boolean mine;

    // GENERATING / READY / FAILED. Only meaningful for "mine" quizzes --
    // shared ones are always READY by the time they're listed at all.
    private String generationStatus;

    // Set once the caller has a SUBMITTED/EXPIRED attempt on this quiz --
    // lets the frontend show the score and link to the result instead of
    // offering to start it again (owned quizzes are one-attempt-only).
    private Long completedAttemptId;
    private Integer score;
}
