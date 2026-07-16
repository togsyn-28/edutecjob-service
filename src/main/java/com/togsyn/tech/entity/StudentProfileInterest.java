package com.togsyn.tech.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "student_profile_interests")
public class StudentProfileInterest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name="student_profile_id")
    private StudentProfile studentProfile;

    @ManyToOne
    @JoinColumn(name = "sub_skill_id")
    private SubSkill subSkill;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public StudentProfile getStudentProfile() {
        return studentProfile;
    }

    public void setStudentProfile(StudentProfile studentProfile) {
        this.studentProfile = studentProfile;
    }

    public SubSkill getSubSkill() {
        return subSkill;
    }

    public void setSubSkill(SubSkill subSkill) {
        this.subSkill = subSkill;
    }
}
