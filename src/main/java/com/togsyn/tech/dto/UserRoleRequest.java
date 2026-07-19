package com.togsyn.tech.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter

public class UserRoleRequest {
    private String userId;
    private List<String> roles;
}
