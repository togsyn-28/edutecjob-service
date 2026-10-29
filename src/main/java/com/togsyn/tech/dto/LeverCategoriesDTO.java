package com.togsyn.tech.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class LeverCategoriesDTO {
    private String location;
    private String team;
    private String commitment; // e.g. "Full-time"
}
