package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Entity
@Table(name = "skills")
@Getter
@Setter
public class Skill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "skill_name")
    private String skillName;
    // What to call the hiring organization for jobs in this category
    // (e.g. "Hospital" for Healthcare, "Law Firm" for Legal) — null means
    // the generic default "Company" applies.
    @Column(name = "employer_label")
    private String employerLabel;
    @OneToMany(mappedBy = "skill", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SubSkill> subSkills;

}