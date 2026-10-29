package com.togsyn.tech.dto;

import lombok.Data;

// Unlike QuestionOptionDTO (used during a live attempt), this DTO
// deliberately DOES include correctness -- it's only ever returned after
// the attempt has been submitted/graded (see AttemptResultDTO), when
// revealing the answer is the whole point.
@Data
public class AnswerOptionReviewDTO {
    private Long id;
    private String text;
    private boolean correct;
}
