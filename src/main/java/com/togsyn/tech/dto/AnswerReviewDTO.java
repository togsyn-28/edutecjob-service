package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class AnswerReviewDTO {
    private Long questionId;
    private String section;
    private String prompt;
    private Long selectedOptionId;
    private String selectedOptionText;
    private Long correctOptionId;
    private String correctOptionText;
    private boolean correct;
    private String explanation;
}
