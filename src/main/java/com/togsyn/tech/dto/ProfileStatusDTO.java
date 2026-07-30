package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class ProfileStatusDTO {
    private String userId;
    private String role;
    private Boolean active;
}
