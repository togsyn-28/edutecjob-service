package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "jobs")
@Getter
@Setter
public class Job {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "recruiter_profile_id")
    private RecruiterProfile recruiterProfile;

    private String title;

    private String location;

    private Integer minExperience;

    private Integer maxExperience;

    private BigDecimal minSalary;

    private BigDecimal maxSalary;

    @Column(length = 5000)
    private String description;

    private Boolean active;

    private LocalDateTime createdAt;
}