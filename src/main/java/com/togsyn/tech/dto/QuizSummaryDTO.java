package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class QuizSummaryDTO {
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private String scoringMode;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private String scoringPolicyId;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private String scoringPolicyVersion;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private String scoringDisclaimer;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private Integer correctCount;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private Integer incorrectCount;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private Integer unansweredCount;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private Integer maximumScore;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private Double percentage;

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
