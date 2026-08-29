package com.togsyn.tech.dto;

import lombok.Data;

import java.util.List;

@Data
public class NotificationDTO {

    private Long notificationId;
    private String targetUserId;
    private String fullName;
    private List<String> role;
    private String profilePhoto;
    private String message;
    private String flag;

}
