package com.togsyn.tech.dto;

import java.util.List;
import lombok.Data;

@Data
public class AdzunaResponseDTO {

    private Integer count;

    private Double mean;

    private List<AdzunaJobDTO> results;
}
