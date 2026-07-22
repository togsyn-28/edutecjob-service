package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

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

    @ManyToOne
    @JoinColumn(name = "qualification_id")
    private Qualification qualification;

    @Column(name = "skill_id")
    private Long skillId;

    private String headLine;

    private String currentLocation;

    @Column(length = 2000)
    private String aboutMe;

    private String resumeUrl;

    private Integer profileViews = 0;

    private Boolean active = true;


    private String specialization;

    private Integer yearOfPassing;
}