package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "saved_jobs")
@Getter
@Setter
public class SavedJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String userId;

    private String jobId;

    private Boolean externalJob;

    private String title;

    private String companyName;

    private String location;

    @Column(length = 1000)
    private String applyUrl;

    private LocalDateTime savedAt;

}
