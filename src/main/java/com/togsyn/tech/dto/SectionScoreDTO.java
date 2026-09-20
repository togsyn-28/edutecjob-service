package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class SectionScoreDTO {
    private String section;
    private int correct;
    private int total;
}
