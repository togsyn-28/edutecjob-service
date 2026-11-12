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

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private PasswordResetNotificationService passwordResetNotificationService;
    @Mock
    private EmailVerificationNotificationService emailVerificationNotificationService;
    @Mock
    private UserDetailsRepository userDetailsRepository;
    @Mock
    private RateLimitService rateLimitService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(passwordResetNotificationService, emailVerificationNotificationService, userDetailsRepository, rateLimitService);
    }

    @Test
    void sendResetPasswordEmail_ShouldThrowRateLimitExceeded_BeforeTouchingUserLookup() {
        when(rateLimitService.tryConsume("jane@example.com", "1.2.3.4")).thenReturn(false);
        assertThrows(RateLimitExceededException.class, () -> authService.sendResetPasswordEmail("jane@example.com", "1.2.3.4"));
        verify(userDetailsRepository, never()).findByEmail(any());
        verify(passwordResetNotificationService, never()).triggerAsync(any());
    }

    @Test
    void sendResetPasswordEmail_ShouldReturnSilently_WhenEmailNotRegistered() {
        when(rateLimitService.tryConsume("missing@example.com", "1.2.3.4")).thenReturn(true);
        when(userDetailsRepository.findByEmail("missing@example.com")).thenReturn(null);
        assertDoesNotThrow(() -> authService.sendResetPasswordEmail("missing@example.com", "1.2.3.4"));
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
    void resendVerificationEmail_ShouldThrowRateLimitExceeded_BeforeTouchingUserLookup() {
        when(rateLimitService.tryConsume("jane@example.com", "1.2.3.4")).thenReturn(false);
        assertThrows(RateLimitExceededException.class, () -> authService.resendVerificationEmail("jane@example.com", "1.2.3.4"));
        verify(userDetailsRepository, never()).findByEmail(any());
        verify(emailVerificationNotificationService, never()).triggerAsync(any());
    }

    @Test
    void resendVerificationEmail_ShouldReturnSilently_WhenEmailNotRegistered() {
        when(rateLimitService.tryConsume("missing@example.com", "1.2.3.4")).thenReturn(true);
        when(userDetailsRepository.findByEmail("missing@example.com")).thenReturn(null);
        assertDoesNotThrow(() -> authService.resendVerificationEmail("missing@example.com", "1.2.3.4"));
        verify(emailVerificationNotificationService, never()).triggerAsync(any());
    }

    @Test
    void resendVerificationEmail_ShouldDispatchAsyncVerification_WhenUserFound() {
        UserDetails user = new UserDetails();
        user.setEmail("jane@example.com");
        when(rateLimitService.tryConsume("jane@example.com", "1.2.3.4")).thenReturn(true);
        when(userDetailsRepository.findByEmail("jane@example.com")).thenReturn(user);
        authService.resendVerificationEmail("jane@example.com", "1.2.3.4");
        verify(emailVerificationNotificationService).triggerAsync("jane@example.com");
    }

    @Test
    void sendResetPasswordEmail_ShouldNotPropagateDispatchFailure_SinceDispatchIsFireAndForget() {
        UserDetails user = new UserDetails();
        user.setEmail("jane@example.com");
        when(rateLimitService.tryConsume("jane@example.com", "1.2.3.4")).thenReturn(true);
        when(userDetailsRepository.findByEmail("jane@example.com")).thenReturn(user);
        doNothing().when(passwordResetNotificationService).triggerAsync("jane@example.com");
        assertDoesNotThrow(() -> authService.sendResetPasswordEmail("jane@example.com", "1.2.3.4"));
    }

    @Test
    void sendResetPasswordEmail_ShouldRateLimitPerEmailAndIpPairIndependently() {
        when(rateLimitService.tryConsume("jane@example.com", "1.1.1.1")).thenReturn(true);
        when(rateLimitService.tryConsume("jane@example.com", "2.2.2.2")).thenReturn(false);
        when(userDetailsRepository.findByEmail("jane@example.com")).thenReturn(new UserDetails());
        assertDoesNotThrow(() -> authService.sendResetPasswordEmail("jane@example.com", "1.1.1.1"));
        assertThrows(RateLimitExceededException.class, () -> authService.sendResetPasswordEmail("jane@example.com", "2.2.2.2"));
        verify(rateLimitService).tryConsume("jane@example.com", "1.1.1.1");
        verify(rateLimitService).tryConsume("jane@example.com", "2.2.2.2");
    }
}