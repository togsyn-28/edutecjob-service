package com.togsyn.tech.dto;

import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
public class AttemptStartResponseDTO {
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private String language;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private String scoringMode;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private String scoringPolicyId;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private String scoringPolicyVersion;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private String scoringDisclaimer;

    private Long attemptId;
    // Instant, not LocalDateTime -- Jackson serializes Instant with an
    // explicit "Z"/UTC marker (e.g. "2026-10-03T11:20:07Z"). A bare
    // LocalDateTime serializes with no zone at all, and JS's `new Date(...)`
    // parses a zone-less ISO string as *local browser time* -- since this
    // server always runs in UTC but most users are in IST (UTC+5:30), that
    // silently shifted every deadline ~5.5h into the past, making the
    // attempt page's timer see 0 seconds remaining on its very first tick
    // and auto-submit instantly with a blank, 0-scored attempt. See
    // QuizService.buildAttemptStartResponse().
    private Instant startedAt;
    // Sent explicitly rather than making the client compute it from
    // startedAt + durationSeconds -- the server remains the single source
    // of truth for when this attempt actually expires.
    private Instant deadline;
    // True while a pause is currently active -- the frontend uses this to
    // show the paused overlay (and stop ticking its local countdown)
    // instead of the live question UI, including right after a page reload.
    private boolean paused;
    private List<QuestionForAttemptDTO> questions;
    // Optional ASO-only metadata. Other exams retain their existing payload/timer.
    private String examId;
    private String activePaperId;
    private Instant paperDeadline;
    private List<PaperWindow> paperWindows;
    public record PaperWindow(String paperId, Instant opensAt, Instant deadline) {}
}
