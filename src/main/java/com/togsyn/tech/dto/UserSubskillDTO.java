package com.togsyn.tech.dto;

import com.togsyn.tech.entity.Skill;
import com.togsyn.tech.entity.SubSkill;

public class UserSubskillDTO {
    private Long id;
    private Skill skill;
    private SubSkill subskill;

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

    public SubSkill getSubskill() {
        return subskill;
    }

    public void setSubskill(SubSkill subskill) {
        this.subskill = subskill;
    }
}
