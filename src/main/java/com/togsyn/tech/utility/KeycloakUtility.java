package com.togsyn.tech.utility;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.dto.KeycloakTokenResponse;
import com.togsyn.tech.dto.KeycloakUserRepresentation;

@Component
public class KeycloakUtility {

    private static final Logger log = LoggerFactory.getLogger(KeycloakUtility.class);

    // Refresh the cached token this many seconds before it actually expires,
    // so we never hand out a token that dies mid-request.
    private static final long EXPIRY_SAFETY_MARGIN_SECONDS = 10;

    private final RestTemplate restTemplate;
    private final KeycloakAdminProperties properties;
    private final ReentrantLock tokenLock = new ReentrantLock();

    private volatile String cachedToken;
    private volatile Instant tokenExpiresAt = Instant.EPOCH;

    public KeycloakUtility(RestTemplate keycloakRestTemplate, KeycloakAdminProperties properties) {
        this.restTemplate = keycloakRestTemplate;
        this.properties = properties;
    }

    /**
     * Returns a cached admin token if still valid, otherwise fetches a new one.
     * Thread-safe: only one thread refreshes the token at a time.
     */
    public String getAdminToken() {
        if (cachedToken != null && Instant.now().isBefore(tokenExpiresAt)) {
            return cachedToken;
        }

        tokenLock.lock();
        try {
            // Re-check after acquiring the lock in case another thread already refreshed it
            if (cachedToken != null && Instant.now().isBefore(tokenExpiresAt)) {
                return cachedToken;
            }
            return fetchNewAdminToken();
        } finally {
            tokenLock.unlock();
        }
    }

    private String fetchNewAdminToken() {
        String tokenUrl = properties.getBaseUrl()
                + "/realms/" + properties.getAdmin().getRealm()
                + "/protocol/openid-connect/token";
        System.out.println(
                "SERVER URL = "
                        + properties.getBaseUrl()
        );


        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        boolean hasClientSecret = properties.getAdmin().getClientSecret() != null
                && !properties.getAdmin().getClientSecret().isBlank();

        log.info("Client Secret Present = {}", hasClientSecret);
        log.info("Client Id = {}", properties.getAdmin().getClientId());
        log.info("Admin Username = {}", properties.getAdmin().getUsername());

        if (hasClientSecret) {
            // Preferred: service-account client via client_credentials grant
            body.add("grant_type", "client_credentials");
            body.add("client_id", properties.getAdmin().getClientId());
            body.add("client_secret", properties.getAdmin().getClientSecret());
        } else {
            // Fallback: password grant (not recommended for production)
            log.warn("Keycloak admin client-secret not configured; falling back to password grant. "
                    + "Consider switching to a service-account client.");
            body.add("grant_type", "password");
            body.add("client_id", properties.getAdmin().getClientId());
            body.add("username", properties.getAdmin().getUsername());
            body.add("password", properties.getAdmin().getPassword());
                 }

        HttpEntity<MultiValueMap<String, String>> entity = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<KeycloakTokenResponse> response = restTemplate.postForEntity(
                    tokenUrl, entity, KeycloakTokenResponse.class);

            KeycloakTokenResponse tokenResponse = response.getBody();
            if (tokenResponse == null || tokenResponse.getAccessToken() == null) {
                throw new KeycloakException("Keycloak token response was empty");
            }

            cachedToken = tokenResponse.getAccessToken();
            tokenExpiresAt = Instant.now().plusSeconds(
                    Math.max(tokenResponse.getExpiresIn() - EXPIRY_SAFETY_MARGIN_SECONDS, 0));

            return cachedToken;
        } catch (RestClientException ex) {
            throw new KeycloakException("Failed to obtain Keycloak admin token", ex);
        }
    }

    public void sendPasswordResetEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("email must not be blank");
        }

        String userId = findUserIdByEmail(email);

        String actionsUrl = properties.getBaseUrl()
                + "/admin/realms/" + properties.getTargetRealm()
                + "/users/" + userId + "/execute-actions-email";

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(getAdminToken());
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<List<String>> entity = new HttpEntity<>(List.of("UPDATE_PASSWORD"), headers);

        try {
            restTemplate.exchange(actionsUrl, HttpMethod.PUT, entity, Void.class);
        } catch (RestClientException ex) {
            throw new KeycloakException("Failed to trigger password reset email for " + email, ex);
        }
    }

    private String findUserIdByEmail(String email) {
        String usersUrl = UriComponentsBuilder
                .fromUriString(properties.getBaseUrl()
                        + "/admin/realms/" + properties.getTargetRealm() + "/users")
                .queryParam("email", email)
                .queryParam("exact", true) // avoid partial/substring matches
                .toUriString();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(getAdminToken());
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        try {
            ResponseEntity<KeycloakUserRepresentation[]> response = restTemplate.exchange(
                    usersUrl, HttpMethod.GET, entity, KeycloakUserRepresentation[].class);

            KeycloakUserRepresentation[] users = response.getBody();
            if (users == null || users.length == 0) {
                throw new KeycloakException("No Keycloak user found for email: " + email);
            }

            return users[0].getId();
        } catch (RestClientException ex) {
            throw new KeycloakException("Failed to look up Keycloak user for email: " + email, ex);
        }
    }
}