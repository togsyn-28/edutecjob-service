package com.togsyn.tech.dto;

import com.togsyn.tech.entity.Skill;
import com.togsyn.tech.entity.SubSkill;
import lombok.Data;

@Data
public class UserSubskillDTO {
    private Long id;
    private Skill skill;
    private SubSkill subskill;

}
