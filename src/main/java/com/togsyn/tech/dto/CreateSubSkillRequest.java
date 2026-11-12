package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateSubSkillRequest {

    @NotNull(message = "skillId is required")
    private Long skillId;

    @NotBlank(message = "Skill name is required")
    private String name;

}
