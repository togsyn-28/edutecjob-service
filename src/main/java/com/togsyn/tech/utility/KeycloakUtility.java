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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.dto.KeycloakTokenResponse;
import com.togsyn.tech.dto.KeycloakUserRepresentation;

@Component
public class KeycloakUtility {

    private static final Logger log = LoggerFactory.getLogger(KeycloakUtility.class);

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

    public String getAdminToken() {
        if (cachedToken != null && Instant.now().isBefore(tokenExpiresAt)) {
            return cachedToken;
        }

        tokenLock.lock();
        try {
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

        // FP-008 fix: System.out.println -> SLF4J, downgraded to DEBUG.
        log.debug("Requesting Keycloak admin token. url={}", tokenUrl);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        boolean hasClientSecret = properties.getAdmin().getClientSecret() != null
                && !properties.getAdmin().getClientSecret().isBlank();

        if (hasClientSecret) {
            body.add("grant_type", "client_credentials");
            body.add("client_id", properties.getAdmin().getClientId());
            body.add("client_secret", properties.getAdmin().getClientSecret());
        } else {
            // KeycloakStartupValidator already logs/fails loudly on this at
            // startup; this WARN is the runtime echo. Intentionally no
            // credential values are ever logged here.
            log.warn("Keycloak admin client-secret not configured; falling back to password grant. " +
                    "Switch to a service-account client for production.");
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
                log.error("Keycloak token response was empty or missing access_token");
                throw new KeycloakException("Keycloak token response was empty");
            }

            cachedToken = tokenResponse.getAccessToken();
            tokenExpiresAt = Instant.now().plusSeconds(
                    Math.max(tokenResponse.getExpiresIn() - EXPIRY_SAFETY_MARGIN_SECONDS, 0));

            log.debug("Keycloak admin token refreshed. expiresInSeconds={}", tokenResponse.getExpiresIn());
            return cachedToken;
        } catch (RestClientException ex) {
            log.error("Failed to obtain Keycloak admin token", ex);
            throw new KeycloakException("Failed to obtain Keycloak admin token", ex);
        }
    }

    public void sendPasswordResetEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("email must not be blank");
        }

        String maskedEmail = LogMaskingUtil.maskEmail(email);
        String userId = findUserIdByEmail(email);

        String actionsUrl = buildActionsEmailUrl(userId);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(getAdminToken());
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<List<String>> entity = new HttpEntity<>(List.of("UPDATE_PASSWORD"), headers);

        try {
            restTemplate.exchange(actionsUrl, HttpMethod.PUT, entity, Void.class);
            log.info("Password reset action email triggered in Keycloak. email={}", maskedEmail);
        } catch (org.springframework.web.client.ResourceAccessException ex) {
            // Keycloak's execute-actions-email endpoint sends the email
            // synchronously over SMTP. A slow or misconfigured SMTP relay on
            // the Keycloak side can make this call take far longer than a
            // normal REST call — our client gives up first. We genuinely
            // don't know from here whether Keycloak went on to send the
            // email anyway after we stopped waiting.
            log.warn("Keycloak execute-actions-email timed out or was unreachable — cannot confirm " +
                    "whether the email was actually sent. email={}. If this recurs, check the realm's " +
                    "SMTP settings in the Keycloak admin console.", maskedEmail, ex);
            throw new KeycloakException("Password reset email dispatch timed out", ex);
        } catch (RestClientException ex) {
            log.error("Failed to trigger password reset email. email={}", maskedEmail, ex);
            throw new KeycloakException("Failed to trigger password reset email", ex);
        }
    }

    public void sendVerificationEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("email must not be blank");
        }

        String maskedEmail = LogMaskingUtil.maskEmail(email);
        String userId = findUserIdByEmail(email);

        // send-verify-email uses Keycloak's dedicated emailVerificationSubject/
        // Body templates (a real "Verify email" message) instead of the generic,
        // admin-console-flavored executeActionsSubject/Body used by
        // execute-actions-email — better wording for no extra cost.
        String actionsUrl = buildAdminEmailUrl(userId, "send-verify-email");

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(getAdminToken());

        HttpEntity<Void> entity = new HttpEntity<>(headers);

        try {
            restTemplate.exchange(actionsUrl, HttpMethod.PUT, entity, Void.class);
            log.info("Verification email triggered in Keycloak. email={}", maskedEmail);
        } catch (org.springframework.web.client.ResourceAccessException ex) {
            log.warn("Keycloak send-verify-email timed out or was unreachable — cannot confirm " +
                    "whether the verification email was actually sent. email={}. If this recurs, check " +
                    "the realm's SMTP settings in the Keycloak admin console.", maskedEmail, ex);
            throw new KeycloakException("Verification email dispatch timed out", ex);
        } catch (RestClientException ex) {
            log.error("Failed to trigger verification email. email={}", maskedEmail, ex);
            throw new KeycloakException("Failed to trigger verification email", ex);
        }
    }

    /**
     * Used by the grace-period enforcement sweep to check whether the user
     * already verified their email (via the link we sent at signup) before
     * we bother enforcing anything.
     */
    public boolean isEmailVerified(String keycloakUserId) {
        String url = properties.getBaseUrl()
                + "/admin/realms/" + properties.getTargetRealm()
                + "/users/" + keycloakUserId;

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(getAdminToken());
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        try {
            ResponseEntity<KeycloakUserRepresentation> response = restTemplate.exchange(
                    url, HttpMethod.GET, entity, KeycloakUserRepresentation.class);
            KeycloakUserRepresentation user = response.getBody();
            return user != null && Boolean.TRUE.equals(user.getEmailVerified());
        } catch (RestClientException ex) {
            log.error("Failed to look up Keycloak user for verification check. userId={}", keycloakUserId, ex);
            throw new KeycloakException("Failed to look up Keycloak user", ex);
        }
    }

    /**
     * Grace-period expired and the user still hasn't verified — sets the
     * VERIFY_EMAIL required action so their next direct-grant login attempt
     * hits Keycloak's built-in "Account is not fully set up" block (already
     * handled end-to-end by the login page). This is a partial update: only
     * the fields present in the body are applied, so username/email/
     * credentials/enabled etc. on the existing user are left untouched.
     */
    public void enforceEmailVerification(String keycloakUserId) {
        String url = properties.getBaseUrl()
                + "/admin/realms/" + properties.getTargetRealm()
                + "/users/" + keycloakUserId;

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(getAdminToken());
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("requiredActions", List.of("VERIFY_EMAIL"));
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

        try {
            restTemplate.exchange(url, HttpMethod.PUT, entity, Void.class);
            log.info("Email verification enforced (grace period expired). userId={}", keycloakUserId);
        } catch (RestClientException ex) {
            log.error("Failed to enforce email verification. userId={}", keycloakUserId, ex);
            throw new KeycloakException("Failed to enforce email verification", ex);
        }
    }

    /**
     * Without client_id/redirect_uri, Keycloak's execute-actions-email link
     * has nowhere to send the user back to and falls through to its own
     * account-console client — the user ends up stranded on Keycloak's
     * domain instead of back on the app after finishing the action.
     */
    private String buildActionsEmailUrl(String userId) {
        return buildAdminEmailUrl(userId, "execute-actions-email");
    }

    private String buildAdminEmailUrl(String userId, String action) {
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(properties.getBaseUrl()
                        + "/admin/realms/" + properties.getTargetRealm()
                        + "/users/" + userId + "/" + action);

        if (properties.getFrontendClientId() != null && !properties.getFrontendClientId().isBlank()) {
            builder.queryParam("client_id", properties.getFrontendClientId());
        }
        if (properties.getFrontendRedirectUri() != null && !properties.getFrontendRedirectUri().isBlank()) {
            builder.queryParam("redirect_uri", properties.getFrontendRedirectUri());
        }

        return builder.toUriString();
    }

    private String findUserIdByEmail(String email) {
        String maskedEmail = LogMaskingUtil.maskEmail(email);

        String usersUrl = UriComponentsBuilder
                .fromUriString(properties.getBaseUrl()
                        + "/admin/realms/" + properties.getTargetRealm() + "/users")
                .queryParam("email", email)
                .queryParam("exact", true)
                .toUriString();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(getAdminToken());
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        try {
            ResponseEntity<KeycloakUserRepresentation[]> response = restTemplate.exchange(
                    usersUrl, HttpMethod.GET, entity, KeycloakUserRepresentation[].class);

            KeycloakUserRepresentation[] users = response.getBody();
            if (users == null || users.length == 0) {
                log.error("Keycloak sync issue: user present in local DB but not found in " +
                        "target realm '{}'. email={}", properties.getTargetRealm(), maskedEmail);
                throw new KeycloakException("Keycloak user not found");
            }

            return users[0].getId();
        } catch (RestClientException ex) {
            log.error("Failed to look up Keycloak user. email={}", maskedEmail, ex);
            throw new KeycloakException("Failed to look up Keycloak user", ex);
        }
    }
}