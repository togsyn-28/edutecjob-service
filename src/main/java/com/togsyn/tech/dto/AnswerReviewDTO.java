package com.togsyn.tech.dto;

import lombok.Data;

import java.util.List;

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
    // Full option list (with correctness) so the result page can render the
    // actual multiple-choice question again -- selectedOptionId/
    // correctOptionId above are kept for callers that just want the text,
    // not every consumer needs the full set.
    private List<AnswerOptionReviewDTO> options;
}
