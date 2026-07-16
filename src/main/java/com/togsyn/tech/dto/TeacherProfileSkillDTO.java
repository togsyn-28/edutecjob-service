package com.togsyn.tech.dto;

import lombok.Data;

@Data
public class TeacherProfileSkillDTO {

    private Long id;

    private Long subSkillId;

    private String subSkillName;

    private String skillName;

    private Integer yearsOfExperience;

    private Boolean primarySkill;
}