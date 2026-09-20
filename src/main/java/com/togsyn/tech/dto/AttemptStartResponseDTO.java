package com.togsyn.tech.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class AttemptStartResponseDTO {
    private Long attemptId;
    private LocalDateTime startedAt;
    // Sent explicitly rather than making the client compute it from
    // startedAt + durationSeconds -- the server remains the single source
    // of truth for when this attempt actually expires.
    private LocalDateTime deadline;
    private List<QuestionForAttemptDTO> questions;
}
