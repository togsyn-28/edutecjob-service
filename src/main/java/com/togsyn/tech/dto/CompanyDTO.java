package com.togsyn.tech.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class CompanyDTO {

    @JsonProperty("display_name")
    private String displayName;

}
