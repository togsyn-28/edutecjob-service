package com.togsyn.tech.service;

import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.utility.KeycloakUtility;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetNotificationServiceTest {

    @Mock
    private KeycloakUtility keycloakUtility;

    private PasswordResetNotificationService service;

    @BeforeEach
    void setUp() {
        service = new PasswordResetNotificationService(keycloakUtility);
    }

    @Test
    void triggerAsync_ShouldCallKeycloakUtility_WithGivenEmail() {
        doNothing().when(keycloakUtility).sendPasswordResetEmail("user@example.com");

        service.triggerAsync("user@example.com");

        verify(keycloakUtility).sendPasswordResetEmail("user@example.com");
    }

    @Test
    void triggerAsync_ShouldSwallowKeycloakException_WithoutRethrowing() {
        doThrow(new KeycloakException("Keycloak SMTP down"))
                .when(keycloakUtility).sendPasswordResetEmail("user@example.com");

        // The whole point of this method is that a downstream failure must never
        // propagate back — the HTTP response has already been sent by the time
        // this runs. Asserting no exception escapes is the core behavior under test.
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> service.triggerAsync("user@example.com"));

        verify(keycloakUtility).sendPasswordResetEmail("user@example.com");
    }

    @Test
    void triggerAsync_ShouldPropagateUnexpectedRuntimeException_SinceOnlyKeycloakExceptionIsCaught() {
        doThrow(new RuntimeException("Unexpected failure"))
                .when(keycloakUtility).sendPasswordResetEmail("user@example.com");

        // Only KeycloakException is caught in the source; anything else should still surface.
        // This documents current behavior -- if that's unintentional, it's worth tightening
        // the catch clause in a future session.
        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class,
                () -> service.triggerAsync("user@example.com"));
    }
}