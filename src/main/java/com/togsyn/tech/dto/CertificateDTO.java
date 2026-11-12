package com.togsyn.tech.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CertificateDTO {
    // CERTIFICATION | OLYMPIAD -- lets the frontend pick the right badge
    // (level for Certification, letter grade for Olympiad) without
    // guessing from which other fields happen to be non-null.
    private String category;
    private String subject;
    private String level;
    // Olympiad only -- A | B | C. Null for CERTIFICATION.
    private String grade;
    private Integer score;
    private Integer totalQuestions;
    private Double scorePercent;
    private LocalDateTime issuedAt;
    private String verificationCode;
    // Only populated on the public verification lookup (not needed/not
    // safe to assume present on "my certificates" list, where the caller
    // already knows whose list it is) -- the holder's display name.
    private String holderName;
}
