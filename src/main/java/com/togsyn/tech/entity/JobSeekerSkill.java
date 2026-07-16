package com.togsyn.tech.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "job_seeker_skills")
public class JobSeekerSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_seeker_profile_id")
    private JobSeekerProfile jobSeekerProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sub_skill_id")
    private SubSkill subSkill;

    private Integer yearsOfExperience;

    private Boolean primarySkill;
}