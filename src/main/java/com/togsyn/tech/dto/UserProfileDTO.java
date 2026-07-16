package com.togsyn.tech.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class UserProfileDTO {

    private UUID userId;

    private String profileType;

}
