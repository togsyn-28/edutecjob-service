package com.togsyn.tech.dto;

import com.togsyn.tech.entity.Skill;
import lombok.Data;

@Data
public class UserSkillDTO {
    private Long id;
    private Skill skill;

}
