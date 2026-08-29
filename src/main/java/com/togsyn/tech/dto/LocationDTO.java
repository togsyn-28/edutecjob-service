package com.togsyn.tech.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class LocationDTO {

    @JsonProperty("display_name")
    private String displayName;
    private List<String> area;

}

