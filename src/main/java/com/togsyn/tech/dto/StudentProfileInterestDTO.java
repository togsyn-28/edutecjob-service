package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class StudentProfileInterestDTO {

    private Long id;

    private Long subSkillId;

    private String subSkillName;

    private String skillName;
}