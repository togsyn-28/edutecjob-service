package com.togsyn.tech.dto;

import com.togsyn.tech.validation.NoContactInfo;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;

@Data
public class JobSeekerProfileDTO {

    private Long id;
    private String userId;
    private List<JobSeekerSkillDTO> jobSeekerSkill = new ArrayList<>();
    @NoContactInfo
    private String headLine;
    private String currentLocation;
    @NoContactInfo
    private String aboutMe;
    private String phone;
    private String resumeUrl;
    private Integer profileViews;
    private Boolean active;
    private Integer yearsOfExperience;
    private Integer qualificationId;
    private String specialization;
    private Integer yearOfPassing;
    private Long categoryId;
    private String resumeS3Key;
    private String resumeOriginalName;
    private LocalDateTime resumeUpdatedAt;
    private QualificationDTO qualification;
    private String collegeNameOrSchool;
    private LocalDateTime profileUpdatedAt;

}