package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "quizzes")
@Getter
@Setter
public class Quiz {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;

    // Server-side authoritative time limit -- the deadline for an Attempt is
    // always computed as Attempt.startedAt + this value, never trusted from
    // the client. See QuizService.
    @Column(name = "duration_seconds")
    private Integer durationSeconds;

}
