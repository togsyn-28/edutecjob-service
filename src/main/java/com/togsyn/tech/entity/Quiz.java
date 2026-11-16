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

    // Immutable GD form + bank/forms/policy hashes; null for all other exams.
    @Column(name = "gd_source_binding", columnDefinition = "TEXT")
    private String gdSourceBinding;

    // Immutable ASO dynamic-assembly binding -- see ai-service's Quiz entity
    // for the full Javadoc. New column -- requires a migration before
    // production use; the dynamic ASO path stays disabled until then.
    @Column(name = "aso_source_binding", columnDefinition = "TEXT")
    private String asoSourceBinding;

    // Server-side authoritative time limit -- the deadline for an Attempt is
    // always computed as Attempt.startedAt + this value, never trusted from
    // the client. See QuizService.
    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    // Null for shared/admin-seeded quizzes (e.g. the sample TSLPRB set) --
    // set only for a paid AI-generated quiz, which belongs to one user and
    // is never shown in the shared listQuizzes() results.
    @ManyToOne
    @JoinColumn(name = "owner_user_details_id")
    private UserDetails ownerUserDetails;

    // GENERATING | READY | FAILED. Shared/seeded quizzes are always READY
    // (the column defaults to it at the DB level -- see the migration).
    // A quiz only shows up as attemptable once generation actually finishes.
    @Column(name = "generation_status")
    private String generationStatus;

    // BASIC | MEDIUM | HIGH -- null for non-generated quizzes. Kept mainly
    // for support/debugging (e.g. "which tier produced a bad quiz") rather
    // than anything read at request time.
    @Column(name = "generation_tier")
    private String generationTier;

    // TECHNICAL | COMPETITIVE_EXAM | ACADEMIC | OLYMPIAD | ENTRANCE_EXAM |
    // CERTIFICATION -- written by ai-service's QuizGenerationService at
    // generation time (same `quizzes` table, see that service's Javadoc).
    // Newly added here specifically so QuizService.gradeAndFinalize() can
    // tell a CERTIFICATION attempt apart from an ordinary mock test and
    // route it to CertificateService.
    @Column(name = "category")
    private String category;

    @Column(name = "sub_category")
    private String subCategory;

    // The student's class/grade for ACADEMIC and OLYMPIAD quizzes (e.g.
    // "5") -- null for everything else. Already written by ai-service's
    // QuizGenerationService at generation time (same `quizzes` table);
    // newly mapped here too so CertificateService.issueIfEligible() can
    // read which grade an Olympiad certificate was earned at.
    @Column(name = "grade")
    private String grade;

    // ENGLISH | HINDI | TELUGU -- the language the generated question text
    // was written in. Written by ai-service's QuizGenerationService at
    // generation time (same quizzes table, same column -- no new column
    // needed here, just a missing mapping on this service's side). Needed
    // for ASO's language-switching support (see QuizService.initializeAsoOptions()),
    // which must re-derive the ORIGINAL generation language for the static
    // select() path (no stored binding to read it from, unlike the dynamic path).
    @Column(name = "language")
    private String language;

}
