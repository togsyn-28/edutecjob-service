package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "recruiter_profile")
@Getter
@Setter
public class RecruiterProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne
    @JoinColumn(name = "user_details_id")
    private UserDetails userDetails;
    private String companyName;
    private String companyLogo;
    private String website;
    private String industry;
    private String companySize;
    @Column(length = 2000)
    private String aboutCompany;
    private Boolean active = true;
    private String headLine;
    // FK-shaped long into `skills`, same convention as JobSeekerProfile.skillId --
    // no JPA relationship, just a raw id resolved/validated in the service layer.
    @Column(name = "category_id")
    private Long categoryId;

}