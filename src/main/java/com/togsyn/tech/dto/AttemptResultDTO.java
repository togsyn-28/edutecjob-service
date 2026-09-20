package com.togsyn.tech.dto;

import lombok.Data;

import java.util.List;

@Data
public class AttemptResultDTO {
    private Long attemptId;
    private int totalScore;
    private int totalQuestions;
    private List<SectionScoreDTO> sectionScores;
    private List<AnswerReviewDTO> answers;
}
