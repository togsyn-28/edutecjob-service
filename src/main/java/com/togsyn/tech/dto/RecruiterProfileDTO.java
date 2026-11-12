package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class RecruiterProfileDTO {

    private Long id;
    private String userId;
    private String companyName;
    private String companyLogo;
    private String website;
    private String industry;
    private String companySize;
    private String aboutCompany;
    private String headLine;
    private Boolean active;
    private Long categoryId;

}