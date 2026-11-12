package com.togsyn.tech.dto;

import com.togsyn.tech.validation.NoContactInfo;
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
    @NoContactInfo
    private String aboutMe;
    private BigDecimal budget;
    private String currency;
    private String gender;
    private Integer profileViews;
    private Boolean active;
    private AddressDTO address;
    private String budgetType;
    @NoContactInfo
    private String headLine;
    @Valid
    private List<StudentProfileInterestDTO> interests;

}