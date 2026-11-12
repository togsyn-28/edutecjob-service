package com.togsyn.tech.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitServiceTest {

    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        rateLimitService = new RateLimitService();
    }

    @Test
    void tryConsume_ShouldAllow_WithinBothLimits() {
        assertThat(rateLimitService.tryConsume("user@example.com", "1.2.3.4")).isTrue();
    }

    @Test
    void tryConsume_ShouldBlock_AfterExceedingPerEmailLimit() {
        String email = "user@example.com";
        // MAX_PER_EMAIL = 3 -- different IPs so only the email limit is exercised
        assertThat(rateLimitService.tryConsume(email, "1.1.1.1")).isTrue();
        assertThat(rateLimitService.tryConsume(email, "1.1.1.2")).isTrue();
        assertThat(rateLimitService.tryConsume(email, "1.1.1.3")).isTrue();
        assertThat(rateLimitService.tryConsume(email, "1.1.1.4")).isFalse();
    }

    @Test
    void tryConsume_ShouldBlock_AfterExceedingPerIpLimit() {
        String ip = "9.9.9.9";
        // MAX_PER_IP = 10 -- different emails so only the IP limit is exercised
        for (int i = 0; i < 10; i++) {
            assertThat(rateLimitService.tryConsume("user" + i + "@example.com", ip)).isTrue();
        }
        assertThat(rateLimitService.tryConsume("user10@example.com", ip)).isFalse();
    }

    @Test
    void tryConsume_ShouldTreatNullEmailAndIp_AsUnknownKey() {
        assertThat(rateLimitService.tryConsume(null, null)).isTrue();
    }

    @Test
    void tryConsume_ShouldNormalizeEmailCaseAndWhitespace() {
        // "  User@Example.com  " and "user@example.com" should share the same rate-limit bucket
        assertThat(rateLimitService.tryConsume("  User@Example.com  ", "2.2.2.1")).isTrue();
        assertThat(rateLimitService.tryConsume("user@example.com", "2.2.2.2")).isTrue();
        assertThat(rateLimitService.tryConsume("USER@EXAMPLE.COM", "2.2.2.3")).isTrue();
        assertThat(rateLimitService.tryConsume("user@example.com", "2.2.2.4")).isFalse(); // 4th hit on same email
    }
    // ---------- tryConsumeSignup (Priority 3) ----------

    @Test
    void tryConsumeSignup_ShouldAllow_WithinBothLimits() {
        assertThat(rateLimitService.tryConsumeSignup("new.user@example.com", "5.5.5.5")).isTrue();
    }

    @Test
    void tryConsumeSignup_ShouldBlock_AfterExceedingPerEmailLimit() {
        String email = "repeat.signup@example.com";
        // MAX_SIGNUP_PER_EMAIL = 3 -- different IPs so only the email limit is exercised
        assertThat(rateLimitService.tryConsumeSignup(email, "6.1.1.1")).isTrue();
        assertThat(rateLimitService.tryConsumeSignup(email, "6.1.1.2")).isTrue();
        assertThat(rateLimitService.tryConsumeSignup(email, "6.1.1.3")).isTrue();
        assertThat(rateLimitService.tryConsumeSignup(email, "6.1.1.4")).isFalse();
    }

    @Test
    void tryConsumeSignup_ShouldBlock_AfterExceedingPerIpLimit() {
        String ip = "7.7.7.7";
        // MAX_SIGNUP_PER_IP = 20 -- different emails so only the IP limit is exercised
        for (int i = 0; i < 20; i++) {
            assertThat(rateLimitService.tryConsumeSignup("signup" + i + "@example.com", ip)).isTrue();
        }
        assertThat(rateLimitService.tryConsumeSignup("signup20@example.com", ip)).isFalse();
    }

    @Test
    void tryConsumeSignup_ShouldAllowMoreRequestsPerIp_ThanForgotPasswordLimit() {
        // The whole point of a separate, looser per-IP ceiling for signup:
        // a shared network registering several real accounts in a burst
        // (MAX_PER_IP for forgot-password is only 10) must not be blocked.
        String ip = "8.8.8.8";
        for (int i = 0; i < 15; i++) {
            assertThat(rateLimitService.tryConsumeSignup("burst" + i + "@example.com", ip)).isTrue();
        }
    }

    @Test
    void tryConsumeSignup_ShouldNotShareBudget_WithForgotPasswordLimiter() {
        // Same email/IP pair hitting forgot-password a few times must not
        // eat into that user's ability to register -- separate buckets.
        String email = "shared.user@example.com";
        String ip = "9.1.1.1";
        assertThat(rateLimitService.tryConsume(email, ip)).isTrue();
        assertThat(rateLimitService.tryConsume(email, ip)).isTrue();
        assertThat(rateLimitService.tryConsume(email, ip)).isTrue();
        assertThat(rateLimitService.tryConsume(email, ip)).isFalse(); // forgot-password budget now exhausted

        assertThat(rateLimitService.tryConsumeSignup(email, ip)).isTrue(); // signup budget untouched
    }

    @Test
    void tryConsumeSignup_ShouldTreatNullEmailAndIp_AsUnknownKey() {
        assertThat(rateLimitService.tryConsumeSignup(null, null)).isTrue();
    }

    @Test
    void tryConsumeSignup_ShouldNormalizeEmailCaseAndWhitespace() {
        assertThat(rateLimitService.tryConsumeSignup("  Signup@Example.com  ", "10.2.2.1")).isTrue();
        assertThat(rateLimitService.tryConsumeSignup("signup@example.com", "10.2.2.2")).isTrue();
        assertThat(rateLimitService.tryConsumeSignup("SIGNUP@EXAMPLE.COM", "10.2.2.3")).isTrue();
        assertThat(rateLimitService.tryConsumeSignup("signup@example.com", "10.2.2.4")).isFalse(); // 4th hit on same email
    }

    // ---------- tryConsumeRoleAssignment ----------

    @Test
    void tryConsumeRoleAssignment_ShouldAllowUpToMax_ThenBlock() {
        String userId = "user-1";
        // MAX_ROLE_ASSIGNMENTS_PER_USER = 5
        for (int i = 0; i < 5; i++) {
            assertThat(rateLimitService.tryConsumeRoleAssignment(userId)).isTrue();
        }
        assertThat(rateLimitService.tryConsumeRoleAssignment(userId)).isFalse();
    }

    @Test
    void tryConsumeRoleAssignment_ShouldTrackUsersIndependently() {
        for (int i = 0; i < 5; i++) {
            assertThat(rateLimitService.tryConsumeRoleAssignment("user-A")).isTrue();
        }
        assertThat(rateLimitService.tryConsumeRoleAssignment("user-A")).isFalse();
        // A different user should not be affected by user-A's exhausted limit
        assertThat(rateLimitService.tryConsumeRoleAssignment("user-B")).isTrue();
    }

    @Test
    void tryConsumeRoleAssignment_ShouldTreatNullUserId_AsUnknownKey() {
        assertThat(rateLimitService.tryConsumeRoleAssignment(null)).isTrue();
    }
    // ---------- cleanup ----------

    @SuppressWarnings("unchecked")
    @Test
    void cleanup_ShouldEvictStaleKeys_AndKeepFreshOnes() {
        // Populate a stale email key (last hit > 1 hour ago) directly via reflection
        ConcurrentHashMap<String, Deque<Instant>> emailHits = (ConcurrentHashMap<String, Deque<Instant>>) ReflectionTestUtils.getField(rateLimitService, "emailHits");
        Deque<Instant> staleDeque = new ConcurrentLinkedDeque<>();
        staleDeque.add(Instant.now().minus(java.time.Duration.ofHours(2)));
        emailHits.put("stale@example.com", staleDeque);
        // Populate a fresh key via the public API
        rateLimitService.tryConsume("fresh@example.com", "3.3.3.3");
        rateLimitService.cleanup();
        assertThat(emailHits).doesNotContainKey("stale@example.com");
        assertThat(emailHits).containsKey("fresh@example.com");
    }

    @Test
    void cleanup_ShouldNotThrow_WhenNoKeysExist() {
        // Fresh service, nothing populated
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> rateLimitService.cleanup());
    }
}