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
}
