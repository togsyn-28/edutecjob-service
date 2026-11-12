package com.togsyn.tech.dto;

import lombok.Data;

// Deliberately excludes isCorrect -- used both while an attempt is in
// progress (must not leak the answer) and reused inside AttemptResultDTO,
// where correctness is surfaced separately via AnswerReviewDTO instead.
@Data
public class QuestionOptionDTO {
    private Long id;
    private String text;
}
