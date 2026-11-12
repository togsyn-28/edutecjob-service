package com.togsyn.tech.service;

import com.togsyn.tech.dto.CertificateDTO;
import com.togsyn.tech.entity.Attempt;
import com.togsyn.tech.entity.Certificate;
import com.togsyn.tech.repo.CertificateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Issues a Certificate when a graded CERTIFICATION or OLYMPIAD Attempt
 * clears the relevant bar. Deliberately has no dependency on ai-service's
 * ExamCatalog -- that's a separate Gradle module/deployable with its own
 * classpath (see build.gradle), so the small amount of certification
 * knowledge this service actually needs (subject/level parsing, pass
 * thresholds) is duplicated here rather than shared. If these thresholds
 * ever need to vary per subject/level, they'll need to come from the
 * quiz/attempt itself (e.g. a stored pass-mark column) rather than staying
 * constants in two places.
 */
@Service
@RequiredArgsConstructor
public class CertificateService {

    private final CertificateRepository certificateRepository;

    // Mirrors ExamCatalog.CERTIFICATION_PASS_THRESHOLD in ai-service --
    // keep these two in sync by hand if it ever changes.
    private static final double CERTIFICATION_PASS_THRESHOLD = 0.70;

    // 2026-10-19: Olympiad doesn't have a single pass/fail bar the way
    // CERTIFICATION does -- it awards a tiered A/B/C letter grade instead,
    // same spirit as how real school Olympiads (SOF etc.) split results
    // into Gold/Silver/merit zones rather than a flat pass/fail. No
    // certificate at all below Grade C's floor -- "cleared the Olympiad"
    // implies some minimum bar, not just "attempted it".
    private static final double OLYMPIAD_GRADE_A_THRESHOLD = 0.90;
    private static final double OLYMPIAD_GRADE_B_THRESHOLD = 0.75;
    private static final double OLYMPIAD_GRADE_C_THRESHOLD = 0.60;

    /**
     * Called from QuizService.gradeAndFinalize() right after scoring.
     * No-op for any category other than CERTIFICATION/OLYMPIAD, or one
     * that didn't clear that category's bar. Issues a NEW certificate row
     * even if the user already holds one for this subject/level -- see
     * Certificate's class Javadoc for why re-earning isn't an update.
     */
    public void issueIfEligible(Attempt attempt, String category, String subCategory, int totalQuestions) {
        if (totalQuestions == 0) {
            return;
        }
        double scorePercent = attempt.getScore() != null ? (double) attempt.getScore() / totalQuestions : 0.0;

        if ("CERTIFICATION".equals(category)) {
            issueCertification(attempt, subCategory, totalQuestions, scorePercent);
        } else if ("OLYMPIAD".equals(category)) {
            issueOlympiad(attempt, subCategory, totalQuestions, scorePercent);
        }
    }

    private void issueCertification(Attempt attempt, String subCategory, int totalQuestions, double scorePercent) {
        if (scorePercent < CERTIFICATION_PASS_THRESHOLD) {
            return;
        }
        String[] parts = splitSubjectAndLevel(subCategory);
        saveCertificate(attempt, "CERTIFICATION", parts[0], parts[1], null, totalQuestions, scorePercent);
    }

    private void issueOlympiad(Attempt attempt, String subCategory, int totalQuestions, double scorePercent) {
        String grade = olympiadGradeFor(scorePercent);
        if (grade == null) {
            return;
        }
        String studentGrade = attempt.getQuiz() != null ? attempt.getQuiz().getGrade() : null;
        String level = studentGrade != null ? ("Grade " + studentGrade) : null;
        saveCertificate(attempt, "OLYMPIAD", subCategory, level, grade, totalQuestions, scorePercent);
    }

    private String olympiadGradeFor(double scorePercent) {
        if (scorePercent >= OLYMPIAD_GRADE_A_THRESHOLD) {
            return "A";
        }
        if (scorePercent >= OLYMPIAD_GRADE_B_THRESHOLD) {
            return "B";
        }
        if (scorePercent >= OLYMPIAD_GRADE_C_THRESHOLD) {
            return "C";
        }
        return null;
    }

    private void saveCertificate(Attempt attempt, String category, String subject, String level, String grade,
                                  int totalQuestions, double scorePercent) {
        Certificate certificate = new Certificate();
        certificate.setUserDetails(attempt.getUserDetails());
        certificate.setAttempt(attempt);
        certificate.setCategory(category);
        certificate.setSubject(subject);
        certificate.setLevel(level);
        certificate.setGrade(grade);
        certificate.setScore(attempt.getScore());
        certificate.setTotalQuestions(totalQuestions);
        certificate.setScorePercent(scorePercent * 100);
        certificate.setIssuedAt(LocalDateTime.now());
        certificate.setVerificationCode(UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        certificateRepository.save(certificate);
    }

    // "AWS_BASIC" -> {"AWS", "BASIC"}, "AWS_MEDIUM" -> {"AWS", "MEDIUM"} --
    // level is always the last underscore-separated segment (BASIC/MEDIUM/
    // ADVANCED), subject is everything before it, so this still works for
    // a future multi-word subject code without needing a lookup table here.
    private String[] splitSubjectAndLevel(String subCategory) {
        int lastUnderscore = subCategory.lastIndexOf('_');
        if (lastUnderscore < 0) {
            return new String[]{subCategory, ""};
        }
        return new String[]{subCategory.substring(0, lastUnderscore), subCategory.substring(lastUnderscore + 1)};
    }

    public List<CertificateDTO> listForUser(Long userDetailsId) {
        return certificateRepository.findByUserDetails_IdOrderByIssuedAtDesc(userDetailsId).stream()
                .map(c -> toDTO(c, false))
                .toList();
    }

    /** Public lookup -- includes the holder's name (not needed/returned on the authenticated list above). */
    public Optional<CertificateDTO> findByVerificationCode(String code) {
        return certificateRepository.findByVerificationCode(code).map(c -> toDTO(c, true));
    }

    private CertificateDTO toDTO(Certificate c, boolean includeHolderName) {
        String holderName = null;
        if (includeHolderName && c.getUserDetails() != null) {
            holderName = (nullToEmpty(c.getUserDetails().getFirstName()) + " " + nullToEmpty(c.getUserDetails().getLastName())).trim();
        }
        return new CertificateDTO(c.getCategory(), c.getSubject(), c.getLevel(), c.getGrade(), c.getScore(),
                c.getTotalQuestions(), c.getScorePercent(), c.getIssuedAt(), c.getVerificationCode(), holderName);
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
