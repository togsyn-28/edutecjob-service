package com.togsyn.tech.service;

import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.utility.KeycloakUtility;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * sendPasswordResetEmail() was removed from this class (FP-001 root-cause
 * fix). It duplicated KeycloakUtility.sendPasswordResetEmail() but queried
 * the admin realm instead of the target realm. KeycloakUtility's
 * implementation was already correct; AuthService now calls it directly.
 */
@Service
public class KeycloakService {

    private static final Logger logger = LoggerFactory.getLogger(KeycloakService.class);

    @Value("${keycloak.base-url}")
    private String keycloakUrl;

    @Value("${keycloak.target-realm}")
    private String targetRealm;

    private final KeycloakUtility keycloakUtility;
    private final RestTemplate restTemplate;

    public KeycloakService(KeycloakUtility keycloakUtility, RestTemplate restTemplate) {
        this.keycloakUtility = keycloakUtility;
        this.restTemplate = restTemplate;
    }

    public void deleteUserFromKeycloak(String userId) {
        String token = keycloakUtility.getAdminToken();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        HttpEntity<?> request = new HttpEntity<>(headers);

        String deleteUrl = keycloakUrl + "/admin/realms/" + targetRealm + "/users/" + userId;

        logger.info("Deleting Keycloak user. userId={}, realm={}", userId, targetRealm);

        try {
            restTemplate.exchange(deleteUrl, HttpMethod.DELETE, request, Void.class);
            logger.info("Successfully deleted Keycloak user. userId={}", userId);
        } catch (RestClientException ex) {
            logger.error("Keycloak delete user failed. userId={}", userId, ex);
            throw new KeycloakException("Failed to delete user in Keycloak", ex);
        }
    }
}