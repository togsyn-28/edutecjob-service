package com.togsyn.tech.utility;

import com.togsyn.tech.dto.KeycloakTokenResponse;
import com.togsyn.tech.dto.KeycloakUserRepresentation;
import com.togsyn.tech.exception.KeycloakException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KeycloakUtilityTest {

    @Mock
    private RestTemplate restTemplate;
    private KeycloakAdminProperties properties;
    private KeycloakUtility keycloakUtility;

    @BeforeEach
    void setUp() {
        properties = new KeycloakAdminProperties();
        properties.setBaseUrl("http://localhost:8080/auth");
        properties.setTargetRealm("togsyn");
        KeycloakAdminProperties.Admin admin = new KeycloakAdminProperties.Admin();
        admin.setRealm("master");
        admin.setClientId("admin-cli");
        admin.setClientSecret("secret123");
        admin.setUsername("admin");
        admin.setPassword("adminpass");
        properties.setAdmin(admin);
        keycloakUtility = new KeycloakUtility(restTemplate, properties);
    }

    private KeycloakTokenResponse tokenResponse(String token, long expiresIn) {
        KeycloakTokenResponse response = new KeycloakTokenResponse();
        response.setAccessToken(token);
        response.setExpiresIn(expiresIn);
        return response;
    }

    @SuppressWarnings("unchecked")
    private void stubTokenFetch(KeycloakTokenResponse tokenResponse) {
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(KeycloakTokenResponse.class))).thenReturn(new ResponseEntity<>(tokenResponse, HttpStatus.OK));
    }
    // ---------- getAdminToken ----------

    @Test
    void getAdminToken_ShouldFetchAndCacheToken_UsingClientCredentialsGrant() {
        stubTokenFetch(tokenResponse("token-1", 300));
        String first = keycloakUtility.getAdminToken();
        String second = keycloakUtility.getAdminToken();
        assertThat(first).isEqualTo("token-1");
        assertThat(second).isEqualTo("token-1");
        verify(restTemplate, times(1)).postForEntity(anyString(), any(HttpEntity.class), eq(KeycloakTokenResponse.class));
    }

    @SuppressWarnings("unchecked")
    @Test
    void getAdminToken_ShouldUseClientCredentials_WhenSecretPresent() {
        stubTokenFetch(tokenResponse("token-1", 300));
        keycloakUtility.getAdminToken();
        ArgumentCaptor<HttpEntity> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).postForEntity(anyString(), entityCaptor.capture(), eq(KeycloakTokenResponse.class));
        MultiValueMap<String, String> body = (MultiValueMap<String, String>) entityCaptor.getValue().getBody();
        assertThat(body.getFirst("grant_type")).isEqualTo("client_credentials");
        assertThat(body.getFirst("client_secret")).isEqualTo("secret123");
        assertThat(body.getFirst("username")).isNull();
    }

    @SuppressWarnings("unchecked")
    @Test
    void getAdminToken_ShouldFallBackToPasswordGrant_WhenClientSecretBlank() {
        properties.getAdmin().setClientSecret("  ");
        stubTokenFetch(tokenResponse("token-2", 300));
        keycloakUtility.getAdminToken();
        ArgumentCaptor<HttpEntity> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).postForEntity(anyString(), entityCaptor.capture(), eq(KeycloakTokenResponse.class));
        MultiValueMap<String, String> body = (MultiValueMap<String, String>) entityCaptor.getValue().getBody();
        assertThat(body.getFirst("grant_type")).isEqualTo("password");
        assertThat(body.getFirst("username")).isEqualTo("admin");
        assertThat(body.getFirst("password")).isEqualTo("adminpass");
    }

    @Test
    void getAdminToken_ShouldThrow_WhenResponseBodyIsNull() {
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(KeycloakTokenResponse.class))).thenReturn(new ResponseEntity<>((KeycloakTokenResponse) null, HttpStatus.OK));
        assertThrows(KeycloakException.class, () -> keycloakUtility.getAdminToken());
    }

    @Test
    void getAdminToken_ShouldThrow_WhenAccessTokenIsNull() {
        stubTokenFetch(tokenResponse(null, 300));
        assertThrows(KeycloakException.class, () -> keycloakUtility.getAdminToken());
    }

    @Test
    void getAdminToken_ShouldWrapException_WhenRestCallFails() {
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(KeycloakTokenResponse.class))).thenThrow(new RestClientException("connection refused"));
        assertThrows(KeycloakException.class, () -> keycloakUtility.getAdminToken());
    }
    // ---------- sendPasswordResetEmail ----------

    @Test
    void sendPasswordResetEmail_ShouldThrow_WhenEmailIsNull() {
        assertThrows(IllegalArgumentException.class, () -> keycloakUtility.sendPasswordResetEmail(null));
    }

    @Test
    void sendPasswordResetEmail_ShouldThrow_WhenEmailIsBlank() {
        assertThrows(IllegalArgumentException.class, () -> keycloakUtility.sendPasswordResetEmail("   "));
    }

    @SuppressWarnings("unchecked")
    @Test
    void sendPasswordResetEmail_ShouldSucceed_WhenUserFound() {
        stubTokenFetch(tokenResponse("token-1", 300));
        KeycloakUserRepresentation user = new KeycloakUserRepresentation();
        user.setId("user-1");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(KeycloakUserRepresentation[].class))).thenReturn(new ResponseEntity<>(new KeycloakUserRepresentation[]{user}, HttpStatus.OK));
        keycloakUtility.sendPasswordResetEmail("jane@example.com");
        verify(restTemplate).exchange(contains("/users/user-1/execute-actions-email"), eq(HttpMethod.PUT), any(HttpEntity.class), eq(Void.class));
    }

    @SuppressWarnings("unchecked")
    @Test
    void sendPasswordResetEmail_ShouldThrow_WhenNoUserFound() {
        stubTokenFetch(tokenResponse("token-1", 300));
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(KeycloakUserRepresentation[].class))).thenReturn(new ResponseEntity<>(new KeycloakUserRepresentation[]{}, HttpStatus.OK));
        assertThrows(KeycloakException.class, () -> keycloakUtility.sendPasswordResetEmail("missing@example.com"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void sendPasswordResetEmail_ShouldWrapException_WhenUserLookupFails() {
        stubTokenFetch(tokenResponse("token-1", 300));
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(KeycloakUserRepresentation[].class))).thenThrow(new RestClientException("lookup failed"));
        assertThrows(KeycloakException.class, () -> keycloakUtility.sendPasswordResetEmail("jane@example.com"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void sendPasswordResetEmail_ShouldWrapException_WhenActionsEmailCallFails() {
        stubTokenFetch(tokenResponse("token-1", 300));
        KeycloakUserRepresentation user = new KeycloakUserRepresentation();
        user.setId("user-1");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(KeycloakUserRepresentation[].class))).thenReturn(new ResponseEntity<>(new KeycloakUserRepresentation[]{user}, HttpStatus.OK));
        when(restTemplate.exchange(anyString(), eq(HttpMethod.PUT), any(HttpEntity.class), eq(Void.class))).thenThrow(new RestClientException("update failed"));
        assertThrows(KeycloakException.class, () -> keycloakUtility.sendPasswordResetEmail("jane@example.com"));
    }
    // ---------- sendVerificationEmail ----------

    @Test
    void sendVerificationEmail_ShouldThrow_WhenEmailIsNull() {
        assertThrows(IllegalArgumentException.class, () -> keycloakUtility.sendVerificationEmail(null));
    }

    @Test
    void sendVerificationEmail_ShouldThrow_WhenEmailIsBlank() {
        assertThrows(IllegalArgumentException.class, () -> keycloakUtility.sendVerificationEmail("   "));
    }

    @SuppressWarnings("unchecked")
    @Test
    void sendVerificationEmail_ShouldSucceed_WhenUserFound() {
        stubTokenFetch(tokenResponse("token-1", 300));
        KeycloakUserRepresentation user = new KeycloakUserRepresentation();
        user.setId("user-1");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(KeycloakUserRepresentation[].class))).thenReturn(new ResponseEntity<>(new KeycloakUserRepresentation[]{user}, HttpStatus.OK));
        keycloakUtility.sendVerificationEmail("jane@example.com");
        verify(restTemplate).exchange(contains("/users/user-1/execute-actions-email"), eq(HttpMethod.PUT), any(HttpEntity.class), eq(Void.class));
    }

    @SuppressWarnings("unchecked")
    @Test
    void sendVerificationEmail_ShouldThrow_WhenNoUserFound() {
        stubTokenFetch(tokenResponse("token-1", 300));
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(KeycloakUserRepresentation[].class))).thenReturn(new ResponseEntity<>(new KeycloakUserRepresentation[]{}, HttpStatus.OK));
        assertThrows(KeycloakException.class, () -> keycloakUtility.sendVerificationEmail("missing@example.com"));
    }

    @SuppressWarnings("unchecked")
    @Test
    void sendVerificationEmail_ShouldWrapException_WhenActionsEmailCallFails() {
        stubTokenFetch(tokenResponse("token-1", 300));
        KeycloakUserRepresentation user = new KeycloakUserRepresentation();
        user.setId("user-1");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(KeycloakUserRepresentation[].class))).thenReturn(new ResponseEntity<>(new KeycloakUserRepresentation[]{user}, HttpStatus.OK));
        when(restTemplate.exchange(anyString(), eq(HttpMethod.PUT), any(HttpEntity.class), eq(Void.class))).thenThrow(new RestClientException("update failed"));
        assertThrows(KeycloakException.class, () -> keycloakUtility.sendVerificationEmail("jane@example.com"));
    }
}