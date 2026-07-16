package com.togsyn.tech.dto;

import com.togsyn.tech.entity.Skill;

public class UserSkillDTO {
    private Long id;
    private Skill skill;

    // Getters & Setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Skill getSkill() {
        return skill;
    }

    public void setSkill(Skill skill) {
        this.skill = skill;
    }
}
