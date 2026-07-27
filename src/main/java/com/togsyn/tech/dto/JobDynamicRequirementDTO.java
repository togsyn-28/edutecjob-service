package com.togsyn.tech.dto;

import lombok.Data;

import java.util.Map;

@Data
public class JobDynamicRequirementDTO {
    private Long jobId;
    private Map<String, Object>dynamicFields;
}
