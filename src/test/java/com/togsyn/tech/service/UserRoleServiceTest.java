package com.togsyn.tech.service;

import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserRole;
import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.exception.RoleNotFoundException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.repo.UserRoleRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserRoleServiceTest {

    @Mock private UserDetailsRepository userDetailsRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private UserRoleService.KeycloakRoleSyncClient keycloakRoleSyncClient;

    private UserRoleService service;

    private static final String ACTING_USER = "acting-user";
    private static final String TARGET_USER = "target-user";

    @BeforeEach
    void setUp() {
        service = new UserRoleService(userDetailsRepository, userRoleRepository, roleRepository, keycloakRoleSyncClient);
    }

    private Role role(String code) {
        Role r = new Role();
        r.setRoleCode(code);
        return r;
    }

    private UserRole userRoleFor(UserDetails user, Role role) {
        UserRole ur = new UserRole();
        ur.setUserDetails(user);
        ur.setRole(role);
        return ur;
    }

    // ---------- authorization ----------

    @Test
    void updateUserRoles_ShouldThrowUnauthorizedAccessException_WhenNonAdminChangesAnotherUser() {
        assertThrows(UnauthorizedAccessException.class, () ->
                service.updateUserRoles(ACTING_USER, TARGET_USER, false, List.of("STUDENT")));

        verifyNoInteractions(userDetailsRepository, userRoleRepository, roleRepository, keycloakRoleSyncClient);
    }

    @Test
    void updateUserRoles_ShouldAllow_WhenNonAdminChangesOwnRoles() {
        UserDetails user = new UserDetails();
        user.setUserId(ACTING_USER);

        when(userDetailsRepository.findByUserId(ACTING_USER)).thenReturn(user);
        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.of(role("STUDENT")));
        when(userRoleRepository.findAllByUserDetails(user)).thenReturn(List.of());

        service.updateUserRoles(ACTING_USER, ACTING_USER, false, List.of("STUDENT"));

        verify(userRoleRepository).save(any(UserRole.class));
    }

    @Test
    void updateUserRoles_ShouldAllow_WhenAdminChangesAnotherUser() {
        UserDetails target = new UserDetails();
        target.setUserId(TARGET_USER);

        when(userDetailsRepository.findByUserId(TARGET_USER)).thenReturn(target);
        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.of(role("STUDENT")));
        when(userRoleRepository.findAllByUserDetails(target)).thenReturn(List.of());

        service.updateUserRoles(ACTING_USER, TARGET_USER, true, List.of("STUDENT"));

        verify(userRoleRepository).save(any(UserRole.class));
    }

    // ---------- validation ----------

    @Test
    void updateUserRoles_ShouldThrowUserNotFoundException_WhenTargetUserMissing() {
        when(userDetailsRepository.findByUserId(TARGET_USER)).thenReturn(null);

        assertThrows(UserNotFoundException.class, () ->
                service.updateUserRoles(TARGET_USER, TARGET_USER, false, List.of("STUDENT")));
    }

    @Test
    void updateUserRoles_ShouldThrowIllegalArgumentException_WhenRoleListEmpty() {
        UserDetails user = new UserDetails();
        user.setUserId(TARGET_USER);
        when(userDetailsRepository.findByUserId(TARGET_USER)).thenReturn(user);

        assertThrows(IllegalArgumentException.class, () ->
                service.updateUserRoles(TARGET_USER, TARGET_USER, false, List.of()));
    }

    @Test
    void updateUserRoles_ShouldThrowIllegalArgumentException_WhenRoleListNull() {
        UserDetails user = new UserDetails();
        user.setUserId(TARGET_USER);
        when(userDetailsRepository.findByUserId(TARGET_USER)).thenReturn(user);

        assertThrows(IllegalArgumentException.class, () ->
                service.updateUserRoles(TARGET_USER, TARGET_USER, false, null));
    }

    @Test
    void updateUserRoles_ShouldThrowRoleNotFoundException_WhenRoleCodeInvalid() {
        UserDetails user = new UserDetails();
        user.setUserId(TARGET_USER);
        when(userDetailsRepository.findByUserId(TARGET_USER)).thenReturn(user);
        when(roleRepository.findByRoleCode("BOGUS")).thenReturn(Optional.empty());

        assertThrows(RoleNotFoundException.class, () ->
                service.updateUserRoles(TARGET_USER, TARGET_USER, false, List.of("BOGUS")));

        verifyNoInteractions(keycloakRoleSyncClient);
    }

    // ---------- no-op path ----------

    @Test
    void updateUserRoles_ShouldBeNoOp_WhenRequestedRolesMatchExisting() {
        UserDetails user = new UserDetails();
        user.setUserId(TARGET_USER);

        Role studentRole = role("STUDENT");

        when(userDetailsRepository.findByUserId(TARGET_USER)).thenReturn(user);
        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.of(studentRole));
        when(userRoleRepository.findAllByUserDetails(user))
                .thenReturn(List.of(userRoleFor(user, studentRole)));

        service.updateUserRoles(TARGET_USER, TARGET_USER, false, List.of("STUDENT"));

        verifyNoInteractions(keycloakRoleSyncClient);
        verify(userRoleRepository, never()).save(any());
        verify(userRoleRepository, never()).deleteAllByUserDetailsAndRoleIn(any(), any());
    }

    // ---------- add/remove diffing ----------

    @Test
    void updateUserRoles_ShouldAddNewRoles_AndRemoveDroppedRoles() {
        UserDetails user = new UserDetails();
        user.setUserId(TARGET_USER);

        Role existingRole = role("STUDENT");
        Role newRole = role("TEACHER");

        when(userDetailsRepository.findByUserId(TARGET_USER)).thenReturn(user);
        when(roleRepository.findByRoleCode("TEACHER")).thenReturn(Optional.of(newRole));
        when(userRoleRepository.findAllByUserDetails(user))
                .thenReturn(List.of(userRoleFor(user, existingRole)));

        service.updateUserRoles(TARGET_USER, TARGET_USER, false, List.of("TEACHER"));

        verify(keycloakRoleSyncClient).addRealmRoleToUser(eq(TARGET_USER), anyString());
        verify(keycloakRoleSyncClient).removeRealmRoleFromUser(eq(TARGET_USER), anyString());
        verify(userRoleRepository).deleteAllByUserDetailsAndRoleIn(eq(user), eq(List.of(existingRole)));
        verify(userRoleRepository).save(any(UserRole.class));
    }

    // ---------- Keycloak failure -> compensation ----------

    @Test
    void updateUserRoles_ShouldCompensateAddedRoles_WhenKeycloakSyncFails() {
        UserDetails user = new UserDetails();
        user.setUserId(TARGET_USER);

        Role newRole = role("TEACHER");

        when(userDetailsRepository.findByUserId(TARGET_USER)).thenReturn(user);
        when(roleRepository.findByRoleCode("TEACHER")).thenReturn(Optional.of(newRole));
        when(userRoleRepository.findAllByUserDetails(user)).thenReturn(List.of());

        doThrow(new RuntimeException("Keycloak down"))
                .when(keycloakRoleSyncClient).addRealmRoleToUser(eq(TARGET_USER), anyString());

        assertThrows(KeycloakException.class, () ->
                service.updateUserRoles(TARGET_USER, TARGET_USER, false, List.of("TEACHER")));

        verify(userRoleRepository, never()).save(any());
    }

    @Test
    void updateUserRoles_ShouldAttemptCompensation_ForRolesAddedBeforeFailure() {
        UserDetails user = new UserDetails();
        user.setUserId(TARGET_USER);

        Role roleA = role("TEACHER");
        Role roleB = role("STUDENT");

        when(userDetailsRepository.findByUserId(TARGET_USER)).thenReturn(user);
        when(roleRepository.findByRoleCode("TEACHER")).thenReturn(Optional.of(roleA));
        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.of(roleB));
        when(userRoleRepository.findAllByUserDetails(user)).thenReturn(List.of());

        // First addRealmRoleToUser call succeeds, second one fails
        doNothing()
                .doThrow(new RuntimeException("Keycloak down mid-batch"))
                .when(keycloakRoleSyncClient).addRealmRoleToUser(eq(TARGET_USER), anyString());

        assertThrows(KeycloakException.class, () ->
                service.updateUserRoles(TARGET_USER, TARGET_USER, false, List.of("TEACHER", "STUDENT")));

        // 2 add attempts + 1 compensating removal for the one that succeeded
        verify(keycloakRoleSyncClient, times(2)).addRealmRoleToUser(eq(TARGET_USER), anyString());
        verify(keycloakRoleSyncClient, times(1)).removeRealmRoleFromUser(eq(TARGET_USER), anyString());
        verify(userRoleRepository, never()).save(any());
    }

    // ---------- DB failure after Keycloak succeeded -> compensation ----------

    @Test
    void updateUserRoles_ShouldCompensateKeycloak_WhenDbWriteFailsAfterSync() {
        UserDetails user = new UserDetails();
        user.setUserId(TARGET_USER);

        Role newRole = role("TEACHER");

        when(userDetailsRepository.findByUserId(TARGET_USER)).thenReturn(user);
        when(roleRepository.findByRoleCode("TEACHER")).thenReturn(Optional.of(newRole));
        when(userRoleRepository.findAllByUserDetails(user)).thenReturn(List.of());
        doThrow(new RuntimeException("DB down")).when(userRoleRepository).save(any(UserRole.class));

        assertThrows(RuntimeException.class, () ->
                service.updateUserRoles(TARGET_USER, TARGET_USER, false, List.of("TEACHER")));

        verify(keycloakRoleSyncClient).addRealmRoleToUser(eq(TARGET_USER), anyString());
        // Compensating removal for the role added before DB failure
        verify(keycloakRoleSyncClient).removeRealmRoleFromUser(eq(TARGET_USER), anyString());
    }

    @Test
    void updateUserRoles_ShouldSwallowCompensationFailure_AndStillThrowOriginalException() {
        UserDetails user = new UserDetails();
        user.setUserId(TARGET_USER);

        Role newRole = role("TEACHER");

        when(userDetailsRepository.findByUserId(TARGET_USER)).thenReturn(user);
        when(roleRepository.findByRoleCode("TEACHER")).thenReturn(Optional.of(newRole));
        when(userRoleRepository.findAllByUserDetails(user)).thenReturn(List.of());
        doThrow(new RuntimeException("DB down")).when(userRoleRepository).save(any(UserRole.class));
        doThrow(new RuntimeException("Keycloak also down during compensation"))
                .when(keycloakRoleSyncClient).removeRealmRoleFromUser(eq(TARGET_USER), anyString());

        // Original DB exception must still surface, not the compensation failure
        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                service.updateUserRoles(TARGET_USER, TARGET_USER, false, List.of("TEACHER")));

        assertThat(ex.getMessage()).isEqualTo("DB down");
    }
}