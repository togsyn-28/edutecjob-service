package com.togsyn.tech.service;

import com.togsyn.tech.dto.CertificateDTO;
import com.togsyn.tech.entity.Attempt;
import com.togsyn.tech.entity.Certificate;
import com.togsyn.tech.entity.Quiz;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.CertificateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CertificateServiceTest {

    @Mock private CertificateRepository certificateRepository;
    private CertificateService certificateService;

    @BeforeEach
    void setUp() {
        certificateService = new CertificateService(certificateRepository);
    }

    private Attempt attemptWithScore(int score) {
        Attempt attempt = new Attempt();
        attempt.setScore(score);
        attempt.setUserDetails(new UserDetails());
        return attempt;
    }

    private Attempt attemptWithScoreAndGrade(int score, String studentGrade) {
        Attempt attempt = attemptWithScore(score);
        Quiz quiz = new Quiz();
        quiz.setGrade(studentGrade);
        attempt.setQuiz(quiz);
        return attempt;
    }

    @Test
    void issuesNothingForNonCertificationCategory() {
        certificateService.issueIfEligible(attemptWithScore(60), "COMPETITIVE_EXAM", "SI_CONSTABLE", 60);
        verify(certificateRepository, never()).save(any());
    }

    @Test
    void issuesNothingBelowPassThreshold() {
        // 41/60 = 68.3%, just under the 70% threshold.
        certificateService.issueIfEligible(attemptWithScore(41), "CERTIFICATION", "AWS_BASIC", 60);
        verify(certificateRepository, never()).save(any());
    }

    @Test
    void issuesCertificateAtExactlyPassThreshold() {
        // 42/60 = 70.0% exactly.
        certificateService.issueIfEligible(attemptWithScore(42), "CERTIFICATION", "AWS_BASIC", 60);

        ArgumentCaptor<Certificate> captor = ArgumentCaptor.forClass(Certificate.class);
        verify(certificateRepository).save(captor.capture());
        Certificate saved = captor.getValue();
        assertThat(saved.getSubject()).isEqualTo("AWS");
        assertThat(saved.getLevel()).isEqualTo("BASIC");
        assertThat(saved.getScore()).isEqualTo(42);
        assertThat(saved.getTotalQuestions()).isEqualTo(60);
        assertThat(saved.getScorePercent()).isEqualTo(70.0);
        assertThat(saved.getVerificationCode()).isNotBlank();
    }

    @Test
    void splitsSubjectAndLevelFromSubCategoryCode() {
        certificateService.issueIfEligible(attemptWithScore(60), "CERTIFICATION", "AWS_ADVANCED", 60);

        ArgumentCaptor<Certificate> captor = ArgumentCaptor.forClass(Certificate.class);
        verify(certificateRepository).save(captor.capture());
        assertThat(captor.getValue().getSubject()).isEqualTo("AWS");
        assertThat(captor.getValue().getLevel()).isEqualTo("ADVANCED");
    }

    @Test
    void issuesNothingForOlympiadBelowGradeCThreshold() {
        // 35/60 = 58.3%, just under the 60% Grade C floor.
        certificateService.issueIfEligible(attemptWithScoreAndGrade(35, "5"), "OLYMPIAD", "IMO", 60);
        verify(certificateRepository, never()).save(any());
    }

    @Test
    void issuesGradeCAtExactlySixtyPercent() {
        certificateService.issueIfEligible(attemptWithScoreAndGrade(36, "5"), "OLYMPIAD", "IMO", 60);

        ArgumentCaptor<Certificate> captor = ArgumentCaptor.forClass(Certificate.class);
        verify(certificateRepository).save(captor.capture());
        Certificate saved = captor.getValue();
        assertThat(saved.getCategory()).isEqualTo("OLYMPIAD");
        assertThat(saved.getSubject()).isEqualTo("IMO");
        assertThat(saved.getLevel()).isEqualTo("Grade 5");
        assertThat(saved.getGrade()).isEqualTo("C");
    }

    @Test
    void issuesGradeBAtSeventyFivePercent() {
        certificateService.issueIfEligible(attemptWithScoreAndGrade(45, "8"), "OLYMPIAD", "NSO", 60);

        ArgumentCaptor<Certificate> captor = ArgumentCaptor.forClass(Certificate.class);
        verify(certificateRepository).save(captor.capture());
        assertThat(captor.getValue().getGrade()).isEqualTo("B");
        assertThat(captor.getValue().getLevel()).isEqualTo("Grade 8");
    }

    @Test
    void issuesGradeAAtNinetyPercent() {
        certificateService.issueIfEligible(attemptWithScoreAndGrade(54, "10"), "OLYMPIAD", "IEO", 60);

        ArgumentCaptor<Certificate> captor = ArgumentCaptor.forClass(Certificate.class);
        verify(certificateRepository).save(captor.capture());
        assertThat(captor.getValue().getGrade()).isEqualTo("A");
    }

    @Test
    void certificationCertificateHasNullGrade() {
        certificateService.issueIfEligible(attemptWithScore(60), "CERTIFICATION", "AWS_BASIC", 60);

        ArgumentCaptor<Certificate> captor = ArgumentCaptor.forClass(Certificate.class);
        verify(certificateRepository).save(captor.capture());
        assertThat(captor.getValue().getCategory()).isEqualTo("CERTIFICATION");
        assertThat(captor.getValue().getGrade()).isNull();
    }

    @Test
    void verificationLookupIncludesHolderName() {
        Certificate certificate = new Certificate();
        UserDetails holder = new UserDetails();
        holder.setFirstName("Suresh");
        holder.setLastName("Krishna");
        certificate.setUserDetails(holder);
        certificate.setSubject("AWS");
        certificate.setLevel("BASIC");
        certificate.setVerificationCode("abc123");
        when(certificateRepository.findByVerificationCode("abc123")).thenReturn(Optional.of(certificate));

        Optional<CertificateDTO> result = certificateService.findByVerificationCode("abc123");

        assertThat(result).isPresent();
        assertThat(result.get().getHolderName()).isEqualTo("Suresh Krishna");
    }

    @Test
    void listForUserOmitsHolderName() {
        Certificate certificate = new Certificate();
        UserDetails holder = new UserDetails();
        holder.setFirstName("Suresh");
        certificate.setUserDetails(holder);
        certificate.setSubject("AWS");
        certificate.setLevel("BASIC");
        when(certificateRepository.findByUserDetails_IdOrderByIssuedAtDesc(1L)).thenReturn(java.util.List.of(certificate));

        var result = certificateService.listForUser(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getHolderName()).isNull();
    }
}
