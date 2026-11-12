package com.togsyn.tech.validation;

import com.togsyn.tech.dto.JobSeekerProfileDTO;
import com.togsyn.tech.dto.StudentProfileDTO;
import com.togsyn.tech.dto.TeacherProfileDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the @NoContactInfo constraint is actually wired up through the
 * real Jakarta Bean Validation pipeline on every annotated DTO field — not
 * just that ContactInfoDetector's logic is correct in isolation, which
 * wouldn't catch a mistake in the @Constraint(validatedBy=...) wiring
 * itself (e.g. forgetting the annotation on a field, or its
 * ConstraintValidator being unregistered).
 */
class NoContactInfoConstraintTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void teacherProfile_ShouldRejectPhoneInHeadline() {
        TeacherProfileDTO dto = new TeacherProfileDTO();
        dto.setHeadline("Call me on 9876543210");

        Set<ConstraintViolation<TeacherProfileDTO>> violations = validator.validate(dto);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("headline"));
    }

    @Test
    void teacherProfile_ShouldRejectEmailInAboutMe() {
        TeacherProfileDTO dto = new TeacherProfileDTO();
        dto.setAboutMe("Reach me at teacher@example.com for lessons");

        Set<ConstraintViolation<TeacherProfileDTO>> violations = validator.validate(dto);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("aboutMe"));
    }

    @Test
    void teacherProfile_ShouldRejectPhoneInLanguagesKnown() {
        TeacherProfileDTO dto = new TeacherProfileDTO();
        dto.setLanguagesKnown("English, Hindi - call 9876543210");

        Set<ConstraintViolation<TeacherProfileDTO>> violations = validator.validate(dto);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("languagesKnown"));
    }

    @Test
    void teacherProfile_ShouldAllowOrdinaryText() {
        TeacherProfileDTO dto = new TeacherProfileDTO();
        dto.setHeadline("Experienced Java trainer");
        dto.setAboutMe("5 years teaching Spring Boot, budget flexible 20000-30000");
        dto.setLanguagesKnown("English, Hindi");

        Set<ConstraintViolation<TeacherProfileDTO>> violations = validator.validate(dto);

        assertThat(violations).isEmpty();
    }

    @Test
    void studentProfile_ShouldRejectContactInfo() {
        StudentProfileDTO dto = new StudentProfileDTO();
        dto.setHeadLine("Need a tutor, whatsapp 9876543210");
        dto.setAboutMe("Looking for spring boot help");

        Set<ConstraintViolation<StudentProfileDTO>> violations = validator.validate(dto);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("headLine"));
    }

    @Test
    void jobSeekerProfile_ShouldRejectContactInfoInAboutMe_ButAllowRealPhoneField() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setAboutMe("email me at candidate@example.com");
        // `phone` is the legitimate contact field these paywalled unlocks
        // exist to protect — it must NOT be subject to this constraint.
        dto.setPhone("9876543210");

        Set<ConstraintViolation<JobSeekerProfileDTO>> violations = validator.validate(dto);

        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("aboutMe"));
        assertThat(violations).noneMatch(v -> v.getPropertyPath().toString().equals("phone"));
    }
}
