package com.togsyn.tech.service;

import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserRole;
import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.exception.RoleNotFoundException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.repo.UserRoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserRoleServiceTest {

    @Mock
    private UserDetailsRepository userDetailsRepository;
    @Mock
    private UserRoleRepository userRoleRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private KeycloakService keycloakService;
    private UserRoleService userRoleService;

    @BeforeEach
    void setUp() {
        userRoleService = new UserRoleService(userDetailsRepository, userRoleRepository, roleRepository, keycloakService);
        ReflectionTestUtils.setField(userRoleService, "userDetailsRepository", userDetailsRepository);
        ReflectionTestUtils.setField(userRoleService, "userRoleRepository", userRoleRepository);
        ReflectionTestUtils.setField(userRoleService, "roleRepository", roleRepository);
        ReflectionTestUtils.setField(userRoleService, "keycloakService", keycloakService);
    }

    private UserDetails buildUser(Long id, String userId) {
        UserDetails user = new UserDetails();
        user.setId(id);
        user.setUserId(userId);
        return user;
    }

    private Role role(String code) {
        Role r = new Role();
        r.setRoleCode(code);
        return r;
    }

    @Test
    void updateUserRoles_ShouldThrow_WhenUserNotFound() {
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> userRoleService.updateUserRoles("u1", List.of("TEACHER")));
    }

    @Test
    void updateUserRoles_ShouldThrow_WhenRoleInvalid() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("BOGUS")).thenReturn(Optional.empty());
        assertThrows(RoleNotFoundException.class, () -> userRoleService.updateUserRoles("u1", List.of("BOGUS")));
    }

    @Test
    void updateUserRoles_ShouldThrow_WhenRequestedRolesEmpty() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        assertThrows(IllegalArgumentException.class, () -> userRoleService.updateUserRoles("u1", List.of()));
        verify(userDetailsRepository, never()).save(any());
    }

    @Test
    void updateUserRoles_ShouldOnlyAddNewRole_AndSyncKeycloak() {
        UserDetails user = buildUser(1L, "u1");
        Role teacherRole = role("role_teacher");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("role_teacher")).thenReturn(Optional.of(teacherRole));
        userRoleService.updateUserRoles("u1", List.of("role_teacher"));
        assertThat(user.getUserRoles()).hasSize(1);
        verify(keycloakService).addRealmRoleToUser(eq("u1"), anyString());
        verify(keycloakService, never()).removeRealmRoleFromUser(any(), any());
        verify(userDetailsRepository).save(user);
    }

    @Test
    void updateUserRoles_ShouldBeNoOp_WhenRequestedRolesUnchanged() {
        UserDetails user = buildUser(1L, "u1");
        Role teacherRole = role("role_teacher");
        UserRole existing = new UserRole();
        existing.setRole(teacherRole);
        existing.setUserDetails(user);
        user.getUserRoles().add(existing);
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("role_teacher")).thenReturn(Optional.of(teacherRole));
        userRoleService.updateUserRoles("u1", List.of("role_teacher"));
        verify(keycloakService, never()).addRealmRoleToUser(any(), any());
        verify(keycloakService, never()).removeRealmRoleFromUser(any(), any());
    }

    @Test
    void updateUserRoles_ShouldRemoveUnrequestedRole() {
        UserDetails user = buildUser(1L, "u1");
        Role teacherRole = role("role_teacher");
        Role studentRole = role("role_student");
        UserRole existing = new UserRole();
        existing.setRole(teacherRole);
        existing.setUserDetails(user);
        user.getUserRoles().add(existing);
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("role_student")).thenReturn(Optional.of(studentRole));
        userRoleService.updateUserRoles("u1", List.of("role_student"));
        assertThat(user.getUserRoles()).extracting(ur -> ur.getRole().getRoleCode()).containsExactly("role_student");
        verify(userRoleRepository).deleteAll(anyList());
        verify(keycloakService).removeRealmRoleFromUser(eq("u1"), anyString());
        verify(keycloakService).addRealmRoleToUser(eq("u1"), anyString());
    }

    @Test
    void updateUserRoles_ShouldCompensateAndThrow_WhenKeycloakSyncFails() {
        UserDetails user = buildUser(1L, "u1");
        Role teacherRole = role("role_teacher");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("role_teacher")).thenReturn(Optional.of(teacherRole));
        doThrow(new RuntimeException("Keycloak down")).when(keycloakService).addRealmRoleToUser(eq("u1"), anyString());
        assertThrows(KeycloakException.class, () -> userRoleService.updateUserRoles("u1", List.of("role_teacher")));
        verify(userDetailsRepository, never()).save(any());
    }
}
