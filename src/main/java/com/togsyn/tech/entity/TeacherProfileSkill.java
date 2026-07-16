package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "teacher_profile_skills")
@Getter
@Setter
public class TeacherProfileSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "teacher_profile_id")
    private TeacherProfile teacherProfile;

    @ManyToOne
    @JoinColumn(name = "sub_skill_id")
    private SubSkill subSkill;

    private Integer yearsOfExperience;

    private Boolean primarySkill;
}