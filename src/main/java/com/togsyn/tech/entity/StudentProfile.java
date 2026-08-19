package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "student_profile")
@Getter
@Setter
public class StudentProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @OneToOne
    private UserDetails userDetails;

    private String qualification;

    private String mode;
    @Column(columnDefinition = "TEXT")
    private String aboutMe;

    private BigDecimal budget;

    private String currency;

    private String gender;

    private Integer profileViews;

    private String budgetType;

    private String headLine;

    private Boolean active = true;


}

