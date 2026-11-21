package com.togsyn.tech.integration.instagram;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "integration.instagram.enabled", havingValue = "true")
class InstagramMetaClient {
    static final String REDIRECT = "https://edutecjob.com/api/integrations/instagram/callback";
    private static final String GRAPH = "https://graph.facebook.com/v27.0";
    private final String appId;
    private final String configId;
    private final String secret;
    private final String expectedAccountId;
    private final HttpClient client;
    private final ObjectMapper mapper = new ObjectMapper();

    @Autowired
    InstagramMetaClient(@Value("${integration.instagram.app-id}") String appId,
                        @Value("${integration.instagram.config-id}") String configId,
                        @Value("${integration.instagram.app-secret}") String secret,
                        @Value("${integration.instagram.account-id}") String expectedAccountId) {
        this(appId, configId, secret, expectedAccountId, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build());
    }

    InstagramMetaClient(String appId, String configId, String secret, String expectedAccountId, HttpClient client) {
        if (!numeric(appId) || !numeric(configId) || appId.equals(configId)
                || !numeric(expectedAccountId) || secret.isBlank()) {
            throw new IllegalArgumentException("Instagram Unified Login configuration is invalid");
        }
        this.appId = appId;
        this.configId = configId;
        this.secret = secret;
        this.expectedAccountId = expectedAccountId;
        this.client = client;
    }

    String authorize(String state) {
        return "https://www.facebook.com/dialog/oauth?" + form(Map.of("client_id", appId,
                "config_id", configId, "redirect_uri", REDIRECT, "response_type", "code",
                "override_default_response_type", "true", "display", "popup", "prompt", "login", "state", state));
    }

    Token exchange(String code) {
        JsonNode grant = get("/oauth/access_token?" + form(Map.of("client_id", appId,
                "client_secret", secret, "redirect_uri", REDIRECT, "code", code)), null);
        String token = grant.path("access_token").asText();
        if (token.isBlank() || token.chars().anyMatch(c -> c <= 32 || c >= 127)) throw failure();
        Instant expires = expiry(grant.get("expires_in"), Instant.now());

        String portfolio = get("/me?fields=client_business_id", token).path("client_business_id").asText();
        if (!numeric(portfolio)) throw failure();
        // This edge requires instagram_basic. Failure or absence of the allowlisted asset fails closed.
        String username = findAssignedUsername(token);
        return new Token(expectedAccountId, username, portfolio, configId, token, expires);
    }

    private String findAssignedUsername(String token) {
        String path = "/me/assigned_instagram_accounts?fields=id,username";
        String cursor = null;
        var seen = new HashSet<String>();
        for (int page = 0; page < 5; page++) {
            JsonNode result = get(cursor == null ? path : path + "&after=" + encode(cursor), token);
            JsonNode accounts = result.path("data");
            if (!accounts.isArray()) throw failure();
            for (JsonNode account : accounts) {
                if (expectedAccountId.equals(account.path("id").asText())) {
                    String username = account.path("username").asText();
                    if (!username.matches("[A-Za-z0-9._]{1,30}")) throw failure();
                    return username;
                }
            }
            JsonNode paging = result.path("paging");
            if (paging.path("next").asText().isBlank()) break;
            cursor = paging.path("cursors").path("after").asText();
            if (cursor.isBlank() || cursor.length() > 4096 || !seen.add(cursor)) break;
        }
        throw failure();
    }

    private static Instant expiry(JsonNode value, Instant now) {
        // Unified Login also supports configurations with no scheduled token expiration.
        if (value == null) return null;
        if (!value.isIntegralNumber() || !value.canConvertToLong()) throw failure();
        long seconds = value.longValue();
        if (seconds < 0) throw failure();
        try {
            return seconds == 0 ? null : now.plusSeconds(seconds);
        } catch (RuntimeException e) {
            throw failure();
        }
    }

    private JsonNode get(String path, String token) {
        try {
            var request = HttpRequest.newBuilder(URI.create(GRAPH + path)).timeout(Duration.ofSeconds(3)).GET();
            if (token != null) request.header("Authorization", "Bearer " + token);
            var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw failure();
            JsonNode body = mapper.readTree(response.body());
            if (body == null || !body.isObject() || body.has("error")) throw failure();
            return body;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failure();
        } catch (Exception e) {
            // Discard provider bodies and HTTP exceptions that could contain credentials.
            throw failure();
        }
    }

    private static boolean numeric(String value) { return value.matches("[0-9]{1,32}"); }

    private static IllegalStateException failure() {
        return new IllegalStateException("Instagram authorization could not be verified");
    }

    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }

    private static String form(Map<String, String> fields) {
        return fields.entrySet().stream().map(e -> e.getKey() + "=" + encode(e.getValue()))
                .collect(Collectors.joining("&"));
    }

    record Token(String userId, String username, String portfolioId, String configId, String secret, Instant expiresAt) {
        @Override public String toString() { return "Instagram token (redacted)"; }
    }
}
