package com.togsyn.tech.dto;

import lombok.Data;

import java.util.List;

@Data
public class QuestionForAttemptDTO {
    private Long id;
    private String section;
    private String prompt;
    private Integer orderIndex;
    private List<QuestionOptionDTO> options;
    // Only set when resuming an in-progress attempt -- lets the frontend
    // restore the candidate's prior selection instead of showing blank.
    private Long selectedOptionId;
}
