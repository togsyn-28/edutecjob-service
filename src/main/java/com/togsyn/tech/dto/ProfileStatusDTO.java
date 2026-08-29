package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ProfileStatusDTO {

    @NotBlank(message = "Role is required")
    private String role;
    @NotNull(message = "Active status is required")
    private Boolean active;

}
