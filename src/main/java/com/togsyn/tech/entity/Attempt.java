package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "attempts")
@Getter
@Setter
public class Attempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "quiz_id")
    private Quiz quiz;

    @ManyToOne
    @JoinColumn(name = "user_details_id")
    private UserDetails userDetails;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    // Straight count of correct answers -- no negative marking, matches the
    // real TSLPRB Preliminary Written Test and the founder's explicit call
    // to skip negative-marking logic entirely.
    private Integer score;

    // Stored as a string column, same convention as Question.section above.
    @Column(name = "status")
    private String status;

    // Set only while a pause is currently active; null otherwise. Combined
    // with totalPausedSeconds below, this is how the deadline stays
    // server-authoritative through a pause -- see
    // QuizService.effectiveDeadline().
    @Column(name = "paused_at")
    private LocalDateTime pausedAt;

    // Cumulative seconds across every PAST pause (the current one, if any,
    // is still open-ended in pausedAt and gets added in on resume/read).
    @Column(name = "total_paused_seconds")
    private Integer totalPausedSeconds = 0;

}
