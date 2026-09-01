package com.togsyn.tech.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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
    @JsonIgnore
    private UserDetails userDetails;
    @ManyToOne
    @JoinColumn(name = "qualification_id")
    private Qualification qualification;
    @Column(name = "skill_id")
    private Long skillId;
    @OneToMany(mappedBy = "jobSeekerProfile", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<JobSeekerSkill> jobSeekerSkill = new ArrayList<>();
    private String headLine;
    private String currentLocation;
    @Column(length = 2000)
    private String aboutMe;
    private String resumeS3Key;
    // The S3 key uses a generated UUID to avoid collisions — this preserves
    // the filename the user actually uploaded so the UI can display it.
    private String resumeOriginalName;
    private Integer profileViews = 0;
    private Boolean active = true;
    private Integer yearsOfExperience;
    private String resumeUrl;
    private LocalDateTime resumeUpdatedAt;
    private String specialization;
    private Integer yearOfPassing;
    private String collegeNameOrSchool;
    private LocalDateTime profileUpdatedAt;

}