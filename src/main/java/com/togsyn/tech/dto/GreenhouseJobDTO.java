package com.togsyn.tech.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class GreenhouseJobDTO {
    private Long id;
    private String title;
    @JsonProperty("absolute_url")
    private String absoluteUrl; // the company's own apply page -- not a tracking redirect
    @JsonProperty("company_name")
    private String companyName; // often null -- fall back to the board token
    @JsonProperty("updated_at")
    private String updatedAt; // ISO-8601 with offset, e.g. 2026-10-06T07:04:54-04:00
    private GreenhouseLocationDTO location;
}
