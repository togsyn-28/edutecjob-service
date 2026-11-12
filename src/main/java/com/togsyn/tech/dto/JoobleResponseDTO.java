package com.togsyn.tech.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;

@Data
public class JoobleResponseDTO {

    @JsonProperty("totalCount")
    private Integer totalCount;

    private List<JoobleJobDTO> jobs;
}
