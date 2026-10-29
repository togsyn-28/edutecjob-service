package com.togsyn.tech.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

// https://boards-api.greenhouse.io/v1/boards/{token}/jobs -- public, no
// API key required for reads. Verified live against real companies
// (Stripe, Airbnb, Databricks, ...), not just docs.
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class GreenhouseResponseDTO {
    private List<GreenhouseJobDTO> jobs;
}
