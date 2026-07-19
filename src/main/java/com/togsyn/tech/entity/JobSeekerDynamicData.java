package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "job_seeker_dynamic_data")
@Getter
@Setter
public class JobSeekerDynamicData {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "skill_id", nullable = false)
    private Long skillId;

    @Column(name = "field_key", nullable = false)
    private String fieldKey;

    @Column(name = "field_value")
    private String fieldValue;
}