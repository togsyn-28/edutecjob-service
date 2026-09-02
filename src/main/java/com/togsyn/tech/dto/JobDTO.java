package com.togsyn.tech.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class JobDTO {

    private Long id;

    private String userId;

    private Long recruiterProfileId;

    private String companyName;
    @NotBlank(message="Title is required")
    private String title;

    @NotEmpty(message = "Location is required")
    @Size(max=10)
    private List<String> location;
    @PositiveOrZero
    private Integer minExperience;
    @PositiveOrZero
    private Integer maxExperience;
    @PositiveOrZero
    private BigDecimal minSalary;
    @PositiveOrZero
    private BigDecimal maxSalary;

    private String description;

    private Boolean active;

    private LocalDateTime createdAt;
    @NotNull(message = "Category is required")
    private Long categoryId;
    @NotNull(message = "Company is required")
    private Long companyId;
    @NotEmpty(message = "Employment type is required")
    @Size(max=10)
    private List<String> employmentType;

    private String workMode;

    private Integer openings;

    private Long noticePeriodId;

    private String source;
    private String applyUrl;
}