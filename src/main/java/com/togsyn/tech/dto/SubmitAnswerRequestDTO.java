package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class SubmitAnswerRequestDTO {
    private Long questionId;
    // Nullable -- clearing a previously selected answer before final submit
    // is allowed, same as leaving a question blank from the start.
    private Long selectedOptionId;
}
