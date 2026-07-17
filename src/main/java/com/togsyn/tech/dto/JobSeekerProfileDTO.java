package com.togsyn.tech.dto;

import java.math.BigDecimal;
import lombok.Data;
import java.util.List;

@Data
public class JobSeekerProfileDTO {

    private Long id;

    private String userId;

    private String currentDesignation;

    private String currentCompany;

    private Integer experienceYears;

    private BigDecimal expectedSalary;
    private BigDecimal currentSalary;

    private String preferredLocation;

    private String noticePeriod;

    private String preferredJobType;

    private String resumeUrl;

    private String aboutMe;

    private Integer profileViews;

    private Boolean active;

    private AddressDTO address;

    private List<JobSeekerSkillDTO> skills;
}