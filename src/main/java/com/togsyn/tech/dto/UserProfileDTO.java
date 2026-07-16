package com.togsyn.tech.dto;

import java.util.UUID;

public class UserProfileDTO {

    private UUID userId;

    private String profileType;

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getProfileType() {
        return profileType;
    }

    public void setProfileType(String profileType) {
        this.profileType = profileType;
    }
}
