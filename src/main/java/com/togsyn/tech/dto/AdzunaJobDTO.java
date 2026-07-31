package com.togsyn.tech.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class AdzunaJobDTO {

    private String id;

    private String title;

    private String description;

    @JsonProperty("salary_min")
    private Double salaryMin;

    @JsonProperty("salary_max")
    private Double salaryMax;

    @JsonProperty("contract_time")
    private String contractTime;

    @JsonProperty("contract_type")
    private String contractType;

    private String created;

    @JsonProperty("redirect_url")
    private String redirectUrl;

    private CompanyDTO company;

    private LocationDTO location;

    private CategoryDTO category;
}