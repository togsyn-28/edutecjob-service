package com.togsyn.tech.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class JobDTO {

    private Long id;

    private String userId;

    private Long recruiterProfileId;

    private String companyName;

    private String title;

    private String location;

    private Integer minExperience;

    private Integer maxExperience;

    private BigDecimal minSalary;

    private BigDecimal maxSalary;

    private String description;

    private Boolean active;

    private LocalDateTime createdAt;

    private Long categoryId;

    private Long companyId;

    private String employmentType;

    private String workMode;

    private Integer openings;

    private Long noticePeriodId;

    private String source;
    private String applyUrl;
}