package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NonNull;

@Data
public class TeacherProfileSkillDTO {

    private Long id;
    @NotNull(message = "subSkillId is required for each skill entry")
    private Long subSkillId;

    private String subSkillName;

    private String skillName;

    private Integer yearsOfExperience;

    private Boolean primarySkill;
}