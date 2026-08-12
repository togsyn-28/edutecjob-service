package com.togsyn.tech.dto;

import jakarta.validation.Valid;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class StudentProfileDTO {

    private Long id;

    private String userId;

    private String qualification;

    private String mode;

    private String learningGoal;

    private BigDecimal budget;

    private String currency;

    private String gender;

    private Integer profileViews;

    private Boolean active;

    private AddressDTO address;

    private String budgetType;

    private String headLine;
    @Valid
    private List<StudentProfileInterestDTO> interests;
}