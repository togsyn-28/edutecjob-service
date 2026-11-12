package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateSkillRequest {

    @NotBlank(message = "Category name is required")
    private String skillName;

}
