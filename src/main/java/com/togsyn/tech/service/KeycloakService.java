package com.togsyn.tech.service;

import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.utility.KeycloakUtility;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;

/**
 * sendPasswordResetEmail() was removed from this class (FP-001 root-cause
 * fix). It duplicated KeycloakUtility.sendPasswordResetEmail() but queried
 * the admin realm instead of the target realm. KeycloakUtility's
 * implementation was already correct; AuthService now calls it directly.
 *
 * addRealmRoleToUser/removeRealmRoleFromUser added for ROLE-001/ROLE-004:
 * this is the actual Keycloak-side half of role assignment, called by
 * UserRoleService as part of a Keycloak-then-DB write with compensation
 * on failure.
 *
 * KNOWN ISSUE (VULN-ROLE-004): getAdminToken() below uses whatever grant
 * KeycloakUtility implements — if that's still password-grant against a
 * default admin/admin fallback, this inherits that risk directly. Flagging
 * pending review of KeycloakUtility.
 */
@Service
public class KeycloakService implements UserRoleService.KeycloakRoleSyncClient {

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

    @Override
    public void addRealmRoleToUser(String userId, String keycloakRoleName) {
        KeycloakRoleRepresentation role = fetchRealmRole(keycloakRoleName);

        String url = keycloakUrl + "/admin/realms/" + targetRealm
                + "/users/" + userId + "/role-mappings/realm";

        HttpHeaders headers = authHeaders();
        HttpEntity<List<KeycloakRoleRepresentation>> request =
                new HttpEntity<>(List.of(role), headers);

        logger.info("Adding Keycloak realm role. userId={}, role={}, realm={}",
                userId, keycloakRoleName, targetRealm);

        try {
            restTemplate.exchange(url, HttpMethod.POST, request, Void.class);
            logger.info("Successfully added Keycloak realm role. userId={}, role={}",
                    userId, keycloakRoleName);
        } catch (RestClientException ex) {
            logger.error("Keycloak add realm role failed. userId={}, role={}",
                    userId, keycloakRoleName, ex);
            throw new KeycloakException(
                    "Failed to add role '" + keycloakRoleName + "' in Keycloak", ex);
        }
    }

    @Override
    public void removeRealmRoleFromUser(String userId, String keycloakRoleName) {
        KeycloakRoleRepresentation role = fetchRealmRole(keycloakRoleName);

        String url = keycloakUrl + "/admin/realms/" + targetRealm
                + "/users/" + userId + "/role-mappings/realm";

        HttpHeaders headers = authHeaders();
        HttpEntity<List<KeycloakRoleRepresentation>> request =
                new HttpEntity<>(List.of(role), headers);

        logger.info("Removing Keycloak realm role. userId={}, role={}, realm={}",
                userId, keycloakRoleName, targetRealm);

        try {
            restTemplate.exchange(url, HttpMethod.DELETE, request, Void.class);
            logger.info("Successfully removed Keycloak realm role. userId={}, role={}",
                    userId, keycloakRoleName);
        } catch (RestClientException ex) {
            logger.error("Keycloak remove realm role failed. userId={}, role={}",
                    userId, keycloakRoleName, ex);
            throw new KeycloakException(
                    "Failed to remove role '" + keycloakRoleName + "' in Keycloak", ex);
        }
    }

    /**
     * Looks up the realm role's Keycloak-internal representation (id + name)
     * by name. Role mapping calls require the id, not just the name.
     *
     * If this 404s, it means the role name we computed (post
     * KeycloakRoleMapper normalization) still doesn't exist in Keycloak —
     * i.e. a genuine ROLE-001-style mismatch — and we surface that clearly
     * rather than letting a raw 404 propagate as an opaque failure.
     */
    private KeycloakRoleRepresentation fetchRealmRole(String keycloakRoleName) {
        String url = keycloakUrl + "/admin/realms/" + targetRealm + "/roles/" + keycloakRoleName;

        HttpHeaders headers = authHeaders();
        HttpEntity<?> request = new HttpEntity<>(headers);

        try {
            ResponseEntity<KeycloakRoleRepresentation> response = restTemplate.exchange(
                    url, HttpMethod.GET, request, KeycloakRoleRepresentation.class);
            KeycloakRoleRepresentation role = response.getBody();
            if (role == null || role.getId() == null) {
                throw new KeycloakException(
                        "Realm role '" + keycloakRoleName + "' was not found in Keycloak realm '"
                                + targetRealm + "'. Check for a naming mismatch.");
            }
            return role;
        } catch (RestClientException ex) {
            logger.error("Keycloak role lookup failed. role={}, realm={}", keycloakRoleName, targetRealm, ex);
            throw new KeycloakException(
                    "Realm role '" + keycloakRoleName + "' was not found in Keycloak realm '"
                            + targetRealm + "'. Check for a naming mismatch.", ex);
        }
    }

    private HttpHeaders authHeaders() {
        String token = keycloakUtility.getAdminToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    /**
     * Minimal Keycloak RoleRepresentation mirror — only the fields the
     * role-mapping endpoints require.
     */
    public static class KeycloakRoleRepresentation {
        private String id;
        private String name;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }
}