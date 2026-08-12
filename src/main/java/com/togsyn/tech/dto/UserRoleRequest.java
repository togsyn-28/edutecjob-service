package com.togsyn.tech.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class UserRoleRequest {

    /**
     * Note: this value is NOT trusted as the acting user's identity.
     * The controller derives the authoritative user id from the
     * authenticated JWT (SecurityContext) and only uses this field
     * to detect/authorize an admin acting on behalf of another user.
     */
    @NotBlank(message = "userId is required")
    private String userId;

    @NotEmpty(message = "At least one role must be assigned")
    @Size(max = 10, message = "Too many roles specified in a single request")
    private List<@NotBlank(message = "Role code cannot be blank") String> roles;
}