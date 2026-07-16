package com.togsyn.tech.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "teacher_profile_skills")
public class TeacherProfileSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name="teacher_profile_id")
    private TeacherProfile teacherProfile;

    @ManyToOne
    @JoinColumn(name="sub_skill_id")
    private SubSkill subSkill;

    private Integer yearsOfExperience;

    private Boolean primarySkill;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public TeacherProfile getTeacherProfile() {
        return teacherProfile;
    }

    public void setTeacherProfile(TeacherProfile teacherProfile) {
        this.teacherProfile = teacherProfile;
    }

    public SubSkill getSubSkill() {
        return subSkill;
    }

    public void setSubSkill(SubSkill subSkill) {
        this.subSkill = subSkill;
    }

    public Integer getYearsOfExperience() {
        return yearsOfExperience;
    }

    public void setYearsOfExperience(Integer yearsOfExperience) {
        this.yearsOfExperience = yearsOfExperience;
    }

    public Boolean getPrimarySkill() {
        return primarySkill;
    }

    public void setPrimarySkill(Boolean primarySkill) {
        this.primarySkill = primarySkill;
    }
}
