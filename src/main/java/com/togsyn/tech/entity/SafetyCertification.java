package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "safety_certifications")
@Getter
@Setter
public class SafetyCertification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "safety_certification_name")
    private String safetyCertificationName;

    private Boolean active;
}