package com.togsyn.tech.service;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.repo.UserDetailsRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private KeycloakService keycloakService;
    @Mock private UserDetailsRepository userDetailsRepository;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(keycloakService, userDetailsRepository);
    }

    @Test
    void sendResetPasswordEmail_ShouldThrow_WhenUserNotFound() {
        when(userDetailsRepository.findByEmail("missing@example.com")).thenReturn(null);

        assertThrows(UserNotFoundException.class,
                () -> authService.sendResetPasswordEmail("missing@example.com"));

        verify(keycloakService, never()).sendPasswordResetEmail(anyString());
    }

    @Test
    void sendResetPasswordEmail_ShouldSucceed_WhenUserFound() {
        UserDetails user = new UserDetails();
        user.setEmail("jane@example.com");
        when(userDetailsRepository.findByEmail("jane@example.com")).thenReturn(user);
        doNothing().when(keycloakService).sendPasswordResetEmail("jane@example.com");

        authService.sendResetPasswordEmail("jane@example.com");

        verify(keycloakService).sendPasswordResetEmail("jane@example.com");
    }

    @Test
    void sendResetPasswordEmail_ShouldWrapException_WhenKeycloakCallFails() {
        UserDetails user = new UserDetails();
        user.setEmail("jane@example.com");
        when(userDetailsRepository.findByEmail("jane@example.com")).thenReturn(user);
        doThrow(new RuntimeException("Keycloak down"))
                .when(keycloakService).sendPasswordResetEmail("jane@example.com");

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> authService.sendResetPasswordEmail("jane@example.com"));

        assertThat(ex.getMessage()).isEqualTo("Unable to send reset password email");
    }
}