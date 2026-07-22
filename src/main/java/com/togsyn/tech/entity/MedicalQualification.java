package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "medical_qualifications")
@Getter
@Setter
public class MedicalQualification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)

    private Long id;

    @Column(name = "qualification_name")

    private String qualificationName;

    private Boolean active;
}
