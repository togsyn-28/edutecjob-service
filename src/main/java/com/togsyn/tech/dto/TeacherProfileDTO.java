package com.togsyn.tech.dto;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import lombok.Data;

@Data
public class TeacherProfileDTO {

    private Long id;

    private String userId;

    private String headline;

    private Integer experienceYears;

    private BigDecimal budget;

    private String currency;

    private String mode;

    private String qualification;

    private String gender;

    private String aboutMe;

    private String budgetType;

    private Integer profileViews;

    private Boolean active;

    private AddressDTO address;

    private String languagesKnown;
    @Valid
    private List<TeacherProfileSkillDTO> skills;
}