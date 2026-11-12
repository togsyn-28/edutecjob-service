package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * An earned EduTecJob certificate -- issued automatically when a graded
 * Attempt clears the relevant bar (see CertificateService). Two kinds so
 * far: CERTIFICATION (AWS/Java/etc., pass/fail at
 * ExamCatalog.CERTIFICATION_PASS_THRESHOLD, level = BASIC/MEDIUM/ADVANCED,
 * grade left null) and OLYMPIAD (IMO/NSO/etc., tiered A/B/C letter grade
 * like a real Olympiad result instead of flat pass/fail, level = the
 * student's class/grade it was taken at). One row per earned certificate,
 * not per attempt -- a failed/ungraded attempt issues nothing, and a later
 * re-earn of the same subject/level issues a fresh row rather than
 * updating one (keeps full history if a user improves their grade later).
 */
@Entity
@Table(name = "certificates")
@Getter
@Setter
public class Certificate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_details_id")
    private UserDetails userDetails;

    // The graded attempt this certificate was earned from -- kept for
    // traceability (which exact question set/answers earned this), not
    // read on the common path (verification page reads the denormalized
    // fields below so it never needs to join back into quizzes/attempts).
    @ManyToOne
    @JoinColumn(name = "attempt_id")
    private Attempt attempt;

    // CERTIFICATION | OLYMPIAD -- which bar this certificate cleared, so
    // the frontend knows whether to render a level badge (Certification)
    // or a letter-grade badge (Olympiad) without guessing from which
    // fields happen to be null.
    private String category;

    // e.g. "AWS" for Certification, "IMO" for Olympiad -- the human-facing
    // subject code, not a tier-suffixed raw code ("AWS_BASIC").
    private String subject;

    // Certification: BASIC | MEDIUM | ADVANCED.
    // Olympiad: the student's class/grade it was taken at, e.g. "Grade 5".
    private String level;

    // Olympiad only: A | B | C, awarded from score-percent bands (see
    // CertificateService) -- the real-exam-style distinction the flat
    // pass/fail CERTIFICATION threshold doesn't have. Null for
    // CERTIFICATION certificates.
    private String grade;

    private Integer score;

    @Column(name = "total_questions")
    private Integer totalQuestions;

    @Column(name = "score_percent")
    private Double scorePercent;

    @Column(name = "issued_at")
    private LocalDateTime issuedAt;

    // Short, URL-safe, unique -- what /certificate/{code} looks up. Not the
    // numeric id, so a certificate's existence/count can't be enumerated by
    // guessing sequential ids.
    @Column(name = "verification_code", unique = true)
    private String verificationCode;
}
