package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class JobSeekerProfileDTO {

    private Long id;

    private String userId;

    private Long skillId;

    private String headLine;

    private String currentLocation;

    private String aboutMe;

    private String resumeUrl;

    private Integer profileViews;

    private Boolean active;

    private Integer qualificationId;

    private String specialization;

    private Integer yearOfPassing;
}