package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
@Entity
@Table(name = "teacher_profile")
@Getter
@Setter
public class TeacherProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "user_details_id")
    private UserDetails userDetails;

    private String headline;

    private Integer experienceYears;

    private BigDecimal budget;

    private String currency;

    private String mode;

    private String qualification;

    private String gender;

    @Column(length = 2000)
    private String aboutMe;

    private Integer profileViews = 0;

    private String languagesKnown;

    private String budgetType;

    private Boolean active = true;
}