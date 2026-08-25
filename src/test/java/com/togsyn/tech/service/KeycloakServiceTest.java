package com.togsyn.tech.service;

import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.utility.KeycloakUtility;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * NOTE: Fully rewritten. The old KeycloakServiceTest tested
 * sendPasswordResetEmail(String), which was REMOVED from this class
 * (it duplicated KeycloakUtility.sendPasswordResetEmail() and queried the
 * wrong realm — see the class-level javadoc in KeycloakService). That
 * responsibility now lives in KeycloakUtility directly, called from
 * AuthService/PasswordResetNotificationService, not here.
 *
 * KeycloakService's current responsibilities are account deletion and realm
 * role mapping (add/remove), used by UserService.deleteAccount and the
 * role-assignment Keycloak-then-DB flow. This file tests those instead.
 *
 * Also note the field name change: the old test set a "realm" field that no
 * longer exists — it's "targetRealm" now.
 */
@ExtendWith(MockitoExtension.class)
class KeycloakServiceTest {

    @Mock private KeycloakUtility keycloakUtility;
    @Mock private RestTemplate restTemplate;

    private KeycloakService keycloakService;

    private static final String BASE_URL = "http://localhost:8084";
    private static final String REALM = "togsyn";

    @BeforeEach
    void setUp() {
        keycloakService = new KeycloakService(keycloakUtility, restTemplate);
        ReflectionTestUtils.setField(keycloakService, "keycloakUrl", BASE_URL);
        ReflectionTestUtils.setField(keycloakService, "targetRealm", REALM);
    }

    private KeycloakService.KeycloakRoleRepresentation buildRole(String id, String name) {
        KeycloakService.KeycloakRoleRepresentation role = new KeycloakService.KeycloakRoleRepresentation();
        role.setId(id);
        role.setName(name);
        return role;
    }

    // ---------- deleteUserFromKeycloak ----------

    @Test
    void deleteUserFromKeycloak_ShouldCallDeleteEndpoint_WhenSuccessful() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        when(restTemplate.exchange(
                eq(BASE_URL + "/admin/realms/" + REALM + "/users/u1"),
                eq(HttpMethod.DELETE),
                any(HttpEntity.class),
                eq(Void.class)))
                .thenReturn(new ResponseEntity<>(HttpStatus.NO_CONTENT));

        keycloakService.deleteUserFromKeycloak("u1");

        verify(restTemplate).exchange(
                eq(BASE_URL + "/admin/realms/" + REALM + "/users/u1"),
                eq(HttpMethod.DELETE),
                any(HttpEntity.class),
                eq(Void.class));
    }

    @Test
    void deleteUserFromKeycloak_ShouldThrowKeycloakException_WhenRestCallFails() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.DELETE), any(HttpEntity.class), eq(Void.class)))
                .thenThrow(new RestClientException("connection refused"));

        assertThrows(KeycloakException.class, () -> keycloakService.deleteUserFromKeycloak("u1"));
    }

    // ---------- addRealmRoleToUser ----------

    @Test
    void addRealmRoleToUser_ShouldPostRoleMapping_WhenRoleLookupSucceeds() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");

        KeycloakService.KeycloakRoleRepresentation role = buildRole("role-id-1", "teacher");
        when(restTemplate.exchange(
                eq(BASE_URL + "/admin/realms/" + REALM + "/roles/teacher"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(KeycloakService.KeycloakRoleRepresentation.class)))
                .thenReturn(new ResponseEntity<>(role, HttpStatus.OK));

        keycloakService.addRealmRoleToUser("u1", "teacher");

        verify(restTemplate).exchange(
                eq(BASE_URL + "/admin/realms/" + REALM + "/users/u1/role-mappings/realm"),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(Void.class));
    }

    @Test
    void addRealmRoleToUser_ShouldThrowKeycloakException_WhenRoleNotFoundInRealm() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        when(restTemplate.exchange(
                anyString(), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(KeycloakService.KeycloakRoleRepresentation.class)))
                .thenReturn(new ResponseEntity<>((KeycloakService.KeycloakRoleRepresentation) null, HttpStatus.OK));

        assertThrows(KeycloakException.class, () -> keycloakService.addRealmRoleToUser("u1", "bogus_role"));

        verify(restTemplate, never()).exchange(
                anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(Void.class));
    }

    @Test
    void addRealmRoleToUser_ShouldThrowKeycloakException_WhenRoleBodyHasNullId() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        KeycloakService.KeycloakRoleRepresentation roleMissingId = buildRole(null, "teacher");
        when(restTemplate.exchange(
                anyString(), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(KeycloakService.KeycloakRoleRepresentation.class)))
                .thenReturn(new ResponseEntity<>(roleMissingId, HttpStatus.OK));

        assertThrows(KeycloakException.class, () -> keycloakService.addRealmRoleToUser("u1", "teacher"));
    }

    @Test
    void addRealmRoleToUser_ShouldThrowKeycloakException_WhenRoleLookupRestCallFails() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        when(restTemplate.exchange(
                anyString(), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(KeycloakService.KeycloakRoleRepresentation.class)))
                .thenThrow(new RestClientException("timeout"));

        assertThrows(KeycloakException.class, () -> keycloakService.addRealmRoleToUser("u1", "teacher"));
    }

    @Test
    void addRealmRoleToUser_ShouldThrowKeycloakException_WhenPostMappingFails() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        KeycloakService.KeycloakRoleRepresentation role = buildRole("role-id-1", "teacher");
        when(restTemplate.exchange(
                anyString(), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(KeycloakService.KeycloakRoleRepresentation.class)))
                .thenReturn(new ResponseEntity<>(role, HttpStatus.OK));
        when(restTemplate.exchange(
                anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(Void.class)))
                .thenThrow(new RestClientException("500 from Keycloak"));

        assertThrows(KeycloakException.class, () -> keycloakService.addRealmRoleToUser("u1", "teacher"));
    }

    // ---------- removeRealmRoleFromUser ----------

    @Test
    void removeRealmRoleFromUser_ShouldDeleteRoleMapping_WhenRoleLookupSucceeds() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        KeycloakService.KeycloakRoleRepresentation role = buildRole("role-id-2", "student");
        when(restTemplate.exchange(
                anyString(), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(KeycloakService.KeycloakRoleRepresentation.class)))
                .thenReturn(new ResponseEntity<>(role, HttpStatus.OK));

        keycloakService.removeRealmRoleFromUser("u1", "student");

        verify(restTemplate).exchange(
                eq(BASE_URL + "/admin/realms/" + REALM + "/users/u1/role-mappings/realm"),
                eq(HttpMethod.DELETE),
                any(HttpEntity.class),
                eq(Void.class));
    }

    @Test
    void removeRealmRoleFromUser_ShouldThrowKeycloakException_WhenDeleteMappingFails() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        KeycloakService.KeycloakRoleRepresentation role = buildRole("role-id-2", "student");
        when(restTemplate.exchange(
                anyString(), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(KeycloakService.KeycloakRoleRepresentation.class)))
                .thenReturn(new ResponseEntity<>(role, HttpStatus.OK));
        when(restTemplate.exchange(
                anyString(), eq(HttpMethod.DELETE), any(HttpEntity.class), eq(Void.class)))
                .thenThrow(new RestClientException("500 from Keycloak"));

        assertThrows(KeycloakException.class, () -> keycloakService.removeRealmRoleFromUser("u1", "student"));
    }

    @Test
    void removeRealmRoleFromUser_ShouldThrowKeycloakException_WhenRoleNotFoundInRealm() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        when(restTemplate.exchange(
                anyString(), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(KeycloakService.KeycloakRoleRepresentation.class)))
                .thenReturn(new ResponseEntity<>((KeycloakService.KeycloakRoleRepresentation) null, HttpStatus.OK));

        assertThrows(KeycloakException.class, () -> keycloakService.removeRealmRoleFromUser("u1", "bogus_role"));
    }
}