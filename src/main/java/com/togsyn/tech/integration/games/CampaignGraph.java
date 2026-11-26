package com.togsyn.tech.integration.games;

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
import java.util.Set;

final class CampaignGraph {
    private static final String API = "https://graph.facebook.com/v27.0";
    private static final Set<String> SCOPES = Set.of("instagram_basic", "instagram_content_publish");
    private final ObjectMapper json = new ObjectMapper();
    private final Transport transport;

    interface Transport { Response send(HttpRequest request) throws Exception; }
    record Response(int status, String body, String retryAfter) {}
    static final class Failure extends RuntimeException {
        final String code;
        final int retrySeconds;
        Failure(String code, int retrySeconds) {
            super(code); this.code = code; this.retrySeconds = retrySeconds;
        }
    }

    CampaignGraph() {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        transport = request -> {
            var response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var body = response.body()) {
                byte[] bytes = body.readNBytes(262145);
                if (bytes.length > 262144) throw new Failure("provider_response_invalid", 0);
                return new Response(response.statusCode(), new String(bytes, StandardCharsets.UTF_8),
                        response.headers().firstValue("Retry-After").orElse(""));
            }
        };
    }

    CampaignGraph(Transport transport) { this.transport = transport; }

    void check(String account, String appId, String appSecret, String token) {
        JsonNode data = call("/debug_token?input_token=" + URLEncoder.encode(token, StandardCharsets.UTF_8),
                appId + "|" + appSecret, null).path("data");
        if (!data.path("is_valid").asBoolean(false) || !appId.equals(data.path("app_id").asText()))
            throw new Failure("token_invalid", 0);
        long expires = data.path("expires_at").asLong(-1);
        long dataExpires = data.path("data_access_expires_at").asLong(0);
        if (expires < 0 || (expires != 0 && expires <= Instant.now().getEpochSecond() + 120)
                || (dataExpires != 0 && dataExpires <= Instant.now().getEpochSecond() + 120))
            throw new Failure("token_expiring", 0);
        var scopes = new HashSet<String>();
        data.path("scopes").forEach(scope -> scopes.add(scope.asText()));
        if (!scopes.containsAll(SCOPES)) throw new Failure("permission_missing", 0);
        // Confirm the token can access the configured professional account.
        if (!account.equals(call("/" + id(account) + "?fields=id", token, null).path("id").asText()))
            throw new Failure("account_not_accessible", 0);
    }

    String create(String account, String channel, URI media, String caption, String token) {
        if (!"https".equals(media.getScheme())) throw new Failure("asset_unavailable", 0);
        Map<String, String> fields = switch (channel) {
            case "feed" -> Map.of("image_url", media.toASCIIString(), "caption", caption);
            case "story" -> Map.of("image_url", media.toASCIIString(), "media_type", "STORIES");
            case "reel" -> Map.of("video_url", media.toASCIIString(), "media_type", "REELS", "caption", caption);
            default -> throw new Failure("unsupported_channel", 0);
        };
        return id(call("/" + id(account) + "/media", token, fields).path("id").asText());
    }

    record Engagement(Integer likes, Integer comments) {}
    Engagement engagement(String mediaId, String token) {
        JsonNode media=call("/" + id(mediaId) + "?fields=like_count,comments_count",token,null);
        return new Engagement(count(media,"like_count"),count(media,"comments_count"));
    }

    private static Integer count(JsonNode object, String key) {
        var field=object.path(key);
        return field.isIntegralNumber() && field.canConvertToInt() && field.intValue()>=0 ? field.intValue() : null;
    }

    String status(String container, String token) {
        return call("/" + id(container) + "?fields=status_code", token, null).path("status_code").asText();
    }

    String publish(String account, String container, String token) {
        return id(call("/" + id(account) + "/media_publish", token, Map.of("creation_id", id(container))).path("id").asText());
    }

    private JsonNode call(String path, String token, Map<String, String> payload) {
        try {
            var request = HttpRequest.newBuilder(URI.create(API + path)).timeout(Duration.ofSeconds(12))
                    .header("Authorization", "Bearer " + token).header("Accept", "application/json");
            if (payload != null) request.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)));
            Response response = transport.send(request.build());
            if (response.status() == 429) throw new Failure("provider_rate_limit", retryAfter(response.retryAfter()));
            if (response.status() >= 500) throw new Failure("provider_unavailable", 60);
            JsonNode body = json.readTree(response.body());
            if (body != null && body.has("error")) {
                int code = body.path("error").path("code").asInt();
                if (code == 190 || code == 102) throw new Failure("token_invalid", 0);
                if (Set.of(4, 17, 32, 613, 80004).contains(code)) throw new Failure("provider_rate_limit", 120);
                if (code == 10 || code == 200) throw new Failure("permission_missing", 0);
                throw new Failure("provider_rejected", 0);
            }
            if (response.status() != 200 || body == null || !body.isObject()) throw new Failure("provider_response_invalid", 0);
            return body;
        } catch (Failure e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Failure("provider_transport", 60);
        } catch (Exception e) {
            throw new Failure("provider_transport", 60);
        }
    }

    private static int retryAfter(String value) {
        try { return Math.clamp(Integer.parseInt(value), 30, 3600); }
        catch (RuntimeException ignored) { return 120; }
    }

    static String id(String value) {
        if (value == null || !value.matches("[0-9]{1,32}")) throw new Failure("provider_response_invalid", 0);
        return value;
    }
}
