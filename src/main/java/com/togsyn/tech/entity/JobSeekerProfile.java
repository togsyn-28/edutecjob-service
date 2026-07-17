package com.togsyn.tech.entity;


import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "job_seeker_profile")
@Getter
@Setter
public class JobSeekerProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "user_details_id")
    private UserDetails userDetails;

    private String currentDesignation;

    private String currentCompany;

    private Integer experienceYears;

    private BigDecimal currentSalary;

    private BigDecimal expectedSalary;

    private String preferredLocation;

    private String noticePeriod;

    private String preferredJobType;

    private String resumeUrl;

    @Column(length = 2000)
    private String aboutMe;

    private Integer profileViews = 0;

    private Boolean active = true;

    private String headLine;

}