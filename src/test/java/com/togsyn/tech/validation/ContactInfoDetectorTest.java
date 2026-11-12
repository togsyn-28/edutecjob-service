package com.togsyn.tech.validation;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ContactInfoDetectorTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "Contact me at jane.doe@example.com",
            "Reach out: JOHN_DOE99@sub.example.co.in",
            "Call me on 9876543210",
            "My number is 987-654-3210",
            "whatsapp me on 987.654.3210",
            "+91 98765 43210",
            "+1 (415) 555-0132",
            "phone: 9876543210 thanks",
    })
    void shouldDetectContactInfo(String text) {
        assertThat(ContactInfoDetector.containsContactInfo(text)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Looking for a Java trainer with Spring Boot experience",
            "my budget is 20000 per month, please contact through the platform",
            "Salary range: 20000-30000 depending on experience",
            "Available Monday-Wednesday-Friday for sessions",
            "I have 5 years of experience in Microservices",
            "Batch timing: 31-08-2026",
            "Rate: 500 per hour",
            "",
    })
    void shouldNotFlagOrdinaryText(String text) {
        assertThat(ContactInfoDetector.containsContactInfo(text)).isFalse();
    }

    @Test
    void shouldReturnFalse_ForNull() {
        assertThat(ContactInfoDetector.containsContactInfo(null)).isFalse();
    }

    @Test
    void shouldStripHtmlTags_BeforeChecking() {
        // A quill-editor value split by markup shouldn't dodge detection
        assertThat(ContactInfoDetector.containsContactInfo("<p>call me on 9876543210</p>")).isTrue();
    }
}
