package com.togsyn.tech.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.Map;
@Getter
@Setter
public class JobSeekerDynamicDataDTO {

    private String userId;

    private Long skillId;

    private Map<String, Object> dynamicFields;
}
