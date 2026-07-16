package com.togsyn.tech.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class JobApplicationDTO {

    private Long id;

    private Long jobId;

    private String jobTitle;

    private Long jobSeekerProfileId;

    private String applicantName;

    private String status;

    private String remarks;

    private LocalDateTime appliedAt;

    private LocalDateTime updatedAt;
}