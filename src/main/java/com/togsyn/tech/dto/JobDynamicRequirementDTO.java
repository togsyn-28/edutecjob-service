package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

@Data
public class JobDynamicRequirementDTO {
    @NotNull(message = "Job ID is required")
    private Long jobId;

    @NotNull(message = "Dynamic fields are required")
    private Map<String, Object> dynamicFields;
}
