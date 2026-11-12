package com.togsyn.tech.service;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.utility.KeycloakUtility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailVerificationEnforcementServiceTest {

    @Mock
    private UserDetailsRepository userDetailsRepository;
    @Mock
    private KeycloakUtility keycloakUtility;

    private EmailVerificationEnforcementService service;

    @BeforeEach
    void setUp() {
        service = new EmailVerificationEnforcementService(userDetailsRepository, keycloakUtility);
    }

    private UserDetails candidate(String userId, String email) {
        UserDetails user = new UserDetails();
        user.setUserId(userId);
        user.setEmail(email);
        user.setAuthProvider("LOCAL");
        user.setEmailVerificationEnforced(false);
        return user;
    }

    @Test
    void enforceExpiredGracePeriods_ShouldDoNothing_WhenNoCandidates() {
        when(userDetailsRepository.findByAuthProviderAndEmailVerificationEnforcedFalseAndCreatedDateBefore(eq("LOCAL"), any(LocalDateTime.class))).thenReturn(List.of());
        service.enforceExpiredGracePeriods();
        verifyNoInteractions(keycloakUtility);
        verify(userDetailsRepository, never()).save(any());
    }

    @Test
    void enforceExpiredGracePeriods_ShouldEnforceAndMarkResolved_WhenStillUnverified() {
        UserDetails candidate = candidate("kc-user-1", "jane@example.com");
        when(userDetailsRepository.findByAuthProviderAndEmailVerificationEnforcedFalseAndCreatedDateBefore(eq("LOCAL"), any(LocalDateTime.class))).thenReturn(List.of(candidate));
        when(keycloakUtility.isEmailVerified("kc-user-1")).thenReturn(false);

        service.enforceExpiredGracePeriods();

        verify(keycloakUtility).enforceEmailVerification("kc-user-1");
        ArgumentCaptor<UserDetails> savedCaptor = ArgumentCaptor.forClass(UserDetails.class);
        verify(userDetailsRepository).save(savedCaptor.capture());
        assertThat(savedCaptor.getValue().getEmailVerificationEnforced()).isTrue();
    }

    @Test
    void enforceExpiredGracePeriods_ShouldSkipEnforcement_ButStillMarkResolved_WhenAlreadyVerified() {
        UserDetails candidate = candidate("kc-user-2", "already-verified@example.com");
        when(userDetailsRepository.findByAuthProviderAndEmailVerificationEnforcedFalseAndCreatedDateBefore(eq("LOCAL"), any(LocalDateTime.class))).thenReturn(List.of(candidate));
        when(keycloakUtility.isEmailVerified("kc-user-2")).thenReturn(true);

        service.enforceExpiredGracePeriods();

        verify(keycloakUtility, never()).enforceEmailVerification(anyString());
        ArgumentCaptor<UserDetails> savedCaptor = ArgumentCaptor.forClass(UserDetails.class);
        verify(userDetailsRepository).save(savedCaptor.capture());
        assertThat(savedCaptor.getValue().getEmailVerificationEnforced()).isTrue();
    }

    @Test
    void enforceExpiredGracePeriods_ShouldLeaveUnresolved_AndContinue_WhenOneCandidateThrows() {
        UserDetails failing = candidate("kc-user-3", "boom@example.com");
        UserDetails healthy = candidate("kc-user-4", "ok@example.com");
        when(userDetailsRepository.findByAuthProviderAndEmailVerificationEnforcedFalseAndCreatedDateBefore(eq("LOCAL"), any(LocalDateTime.class))).thenReturn(List.of(failing, healthy));
        when(keycloakUtility.isEmailVerified("kc-user-3")).thenThrow(new KeycloakException("Keycloak unreachable"));
        when(keycloakUtility.isEmailVerified("kc-user-4")).thenReturn(false);

        service.enforceExpiredGracePeriods();

        assertThat(failing.getEmailVerificationEnforced()).isFalse();
        verify(userDetailsRepository, times(1)).save(healthy);
        verify(keycloakUtility).enforceEmailVerification("kc-user-4");
    }
}
