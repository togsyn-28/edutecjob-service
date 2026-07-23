package com.togsyn.tech.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.Map;
@Getter
@Setter
public class JobSeekerDynamicDataDTO {

    private String userId;

    private Long skillId;

    private List<Long> skills;

    private Map<String, Object> dynamicFields;
}
