package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "candidate_shortlist")
@Getter
@Setter
@NoArgsConstructor
public class CandidateShortlist {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String recruiterUserId;

    private String candidateUserId;

    private LocalDateTime shortlistedAt;
}
