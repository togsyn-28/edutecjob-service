package com.togsyn.tech.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Data;

@Data
public class JobSearchResponseDTO {

    private String jobId;
    private Long categoryId;
    private String title;
    private String companyName;
    private String location;
    private String description;
    private BigDecimal minSalary;
    private BigDecimal maxSalary;
    private Integer minExperience;
    private Integer maxExperience;
    private String employmentType;
    private LocalDateTime createdAt;
    private String workMode;
    private String source;
    private Boolean externalJob;
    private String applyUrl;

}