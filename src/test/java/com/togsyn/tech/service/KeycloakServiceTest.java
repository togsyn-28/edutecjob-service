package com.togsyn.tech.service;

import com.togsyn.tech.utility.KeycloakUtility;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KeycloakServiceTest {

    @Mock private KeycloakUtility keycloakUtility;
    @Mock private RestTemplate restTemplate;

    private KeycloakService keycloakService;

    @BeforeEach
    void setUp() {
        keycloakService = new KeycloakService(keycloakUtility, restTemplate);
        ReflectionTestUtils.setField(keycloakService, "keycloakUrl", "http://localhost:8084");
        ReflectionTestUtils.setField(keycloakService, "realm", "togsyn");
    }

    @SuppressWarnings("unchecked")
    @Test
    void sendPasswordResetEmail_ShouldSendEmail_WhenUserFound() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");

        Map<String, Object> userRecord = Map.of("id", "user-123");
        ResponseEntity<List> lookupResponse = new ResponseEntity<>(List.of(userRecord), org.springframework.http.HttpStatus.OK);

        when(restTemplate.exchange(
                eq("http://localhost:8084/admin/realms/togsyn/users?email=jane@example.com"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(List.class)
        )).thenReturn(lookupResponse);

        keycloakService.sendPasswordResetEmail("jane@example.com");

        verify(restTemplate).put(
                eq("http://localhost:8084/admin/realms/togsyn/users/user-123/execute-actions-email"),
                any(HttpEntity.class)
        );
    }

    @SuppressWarnings("unchecked")
    @Test
    void sendPasswordResetEmail_ShouldThrow_WhenUserListIsEmpty() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");

        ResponseEntity<List> lookupResponse = new ResponseEntity<>(List.of(), org.springframework.http.HttpStatus.OK);
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(List.class)))
                .thenReturn(lookupResponse);

        assertThrows(RuntimeException.class, () -> keycloakService.sendPasswordResetEmail("missing@example.com"));

        verify(restTemplate, never()).put(anyString(), any());
    }

    @SuppressWarnings("unchecked")
    @Test
    void sendPasswordResetEmail_ShouldThrow_WhenResponseBodyIsNull() {
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");

        ResponseEntity<List> lookupResponse = new ResponseEntity<>((List) null, org.springframework.http.HttpStatus.OK);
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(List.class)))
                .thenReturn(lookupResponse);

        assertThrows(RuntimeException.class, () -> keycloakService.sendPasswordResetEmail("missing@example.com"));
    }
}