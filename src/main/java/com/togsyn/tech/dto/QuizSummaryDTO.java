package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class QuizSummaryDTO {
    private Long id;
    private String title;
    private Integer durationSeconds;
    private Integer questionCount;
}
