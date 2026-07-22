package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "teaching_levels")
@Getter
@Setter
public class TeachingLevel {
    @Id

    @GeneratedValue(strategy = GenerationType.IDENTITY)

    private Long id;
    @Column(name = "level_name")
    private String levelName;
}
