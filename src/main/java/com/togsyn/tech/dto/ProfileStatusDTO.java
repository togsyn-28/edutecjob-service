package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ProfileStatusDTO {

    // userId is intentionally NOT part of this DTO. It is derived
    // server-side from the authenticated JWT — see controller. Accepting
    // it from the client was the root cause of DASH-001 (IDOR).

    @NotBlank(message = "Role is required")
    private String role;

    @NotNull(message = "Active status is required")
    private Boolean active;
}
