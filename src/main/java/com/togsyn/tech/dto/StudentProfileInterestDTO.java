package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class StudentProfileInterestDTO {

    private Long id;
    @NotNull(message = "subSkillId is required for each interest entry")
    private Long subSkillId;

    private String subSkillName;

    private String skillName;
}