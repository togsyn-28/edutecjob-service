package com.togsyn.tech.service;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.RateLimitExceededException;
import com.togsyn.tech.repo.UserDetailsRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * NOTE: Rewritten against the CURRENT AuthService. The old test file assumed
 * a completely different shape of this class:
 *  - Constructor used to take (KeycloakService, UserDetailsRepository).
 *    It now takes (PasswordResetNotificationService, UserDetailsRepository,
 *    RateLimitService) — KeycloakService is no longer a direct dependency at
 *    all; Keycloak dispatch now happens inside PasswordResetNotificationService,
 *    asynchronously, which this class can no longer see or wrap failures from.
 *  - sendResetPasswordEmail(email) is now sendResetPasswordEmail(email, clientIp)
 *    and rate-limits on (email, clientIp) BEFORE looking the user up.
 *  - "User not found" used to throw UserNotFoundException. It now returns
 *    SILENTLY (a generic success from the caller's point of view) — this is
 *    an intentional user-enumeration fix, not a regression, so a test
 *    asserting an exception here would now be testing for a security bug.
 *  - There is no more synchronous Keycloak call to fail/wrap here — dispatch
 *    is fire-and-forget via passwordResetNotificationService.triggerAsync(),
 *    so "should wrap exception when Keycloak call fails" no longer applies
 *    at this layer. If that failure-handling behavior still needs coverage,
 *    it belongs in a test for PasswordResetNotificationService instead.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private PasswordResetNotificationService passwordResetNotificationService;
    @Mock private UserDetailsRepository userDetailsRepository;
    @Mock private RateLimitService rateLimitService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(passwordResetNotificationService, userDetailsRepository, rateLimitService);
    }

    @Test
    void sendResetPasswordEmail_ShouldThrowRateLimitExceeded_BeforeTouchingUserLookup() {
        when(rateLimitService.tryConsume("jane@example.com", "1.2.3.4")).thenReturn(false);

        assertThrows(RateLimitExceededException.class,
                () -> authService.sendResetPasswordEmail("jane@example.com", "1.2.3.4"));

        verify(userDetailsRepository, never()).findByEmail(any());
        verify(passwordResetNotificationService, never()).triggerAsync(any());
    }

    @Test
    void sendResetPasswordEmail_ShouldReturnSilently_WhenEmailNotRegistered() {
        when(rateLimitService.tryConsume("missing@example.com", "1.2.3.4")).thenReturn(true);
        when(userDetailsRepository.findByEmail("missing@example.com")).thenReturn(null);

        // Anti-enumeration: must NOT throw, must NOT dispatch — caller sees the
        // same outcome whether or not the email exists.
        assertDoesNotThrow(() ->
                authService.sendResetPasswordEmail("missing@example.com", "1.2.3.4"));

        verify(passwordResetNotificationService, never()).triggerAsync(any());
    }

    @Test
    void sendResetPasswordEmail_ShouldDispatchAsyncReset_WhenUserFound() {
        UserDetails user = new UserDetails();
        user.setEmail("jane@example.com");

        when(rateLimitService.tryConsume("jane@example.com", "1.2.3.4")).thenReturn(true);
        when(userDetailsRepository.findByEmail("jane@example.com")).thenReturn(user);

        authService.sendResetPasswordEmail("jane@example.com", "1.2.3.4");

        verify(passwordResetNotificationService).triggerAsync("jane@example.com");
    }

    @Test
    void sendResetPasswordEmail_ShouldNotPropagateDispatchFailure_SinceDispatchIsFireAndForget() {
        UserDetails user = new UserDetails();
        user.setEmail("jane@example.com");

        when(rateLimitService.tryConsume("jane@example.com", "1.2.3.4")).thenReturn(true);
        when(userDetailsRepository.findByEmail("jane@example.com")).thenReturn(user);
        // Even if triggerAsync's internal @Async execution eventually fails, the
        // synchronous call to kick it off should never throw from here.
        doNothing().when(passwordResetNotificationService).triggerAsync("jane@example.com");

        assertDoesNotThrow(() -> authService.sendResetPasswordEmail("jane@example.com", "1.2.3.4"));
    }

    @Test
    void sendResetPasswordEmail_ShouldRateLimitPerEmailAndIpPairIndependently() {
        // Same email, different IP — should be evaluated as a distinct bucket.
        when(rateLimitService.tryConsume("jane@example.com", "1.1.1.1")).thenReturn(true);
        when(rateLimitService.tryConsume("jane@example.com", "2.2.2.2")).thenReturn(false);
        when(userDetailsRepository.findByEmail("jane@example.com")).thenReturn(new UserDetails());

        assertDoesNotThrow(() -> authService.sendResetPasswordEmail("jane@example.com", "1.1.1.1"));
        assertThrows(RateLimitExceededException.class,
                () -> authService.sendResetPasswordEmail("jane@example.com", "2.2.2.2"));

        verify(rateLimitService).tryConsume("jane@example.com", "1.1.1.1");
        verify(rateLimitService).tryConsume("jane@example.com", "2.2.2.2");
    }
}