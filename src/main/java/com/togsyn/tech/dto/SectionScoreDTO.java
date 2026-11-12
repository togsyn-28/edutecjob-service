package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class SectionScoreDTO {
    private String section;
    private int correct;
    private int total;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private Integer incorrect;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) private Integer unanswered;
}
