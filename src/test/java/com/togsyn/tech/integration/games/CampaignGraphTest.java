package com.togsyn.tech.integration.games;

import static org.assertj.core.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.List;
import org.junit.jupiter.api.Test;

class CampaignGraphTest {
    @Test
    void validatesPermissionsCreatesPollsAndPublishesToOfficialEndpoints() {
        var responses = new ArrayDeque<>(List.of(
                "{\"data\":{\"app_id\":\"12\",\"is_valid\":true,\"expires_at\":0,\"scopes\":[\"instagram_basic\",\"instagram_content_publish\"]}}",
                "{\"id\":\"34\"}",
                "{\"id\":\"56\"}", "{\"status_code\":\"IN_PROGRESS\"}", "{\"status_code\":\"FINISHED\"}", "{\"id\":\"78\"}"));
        var requests = new ArrayList<HttpRequest>();
        var graph = new CampaignGraph(request -> {
            requests.add(request);
            return new CampaignGraph.Response(200, responses.removeFirst(), "");
        });
        graph.check("34", "12", "app-fixture", "token-fixture");
        assertThat(graph.create("34", "reel", URI.create("https://fixture.example/reel.mp4"), "caption", "token-fixture")).isEqualTo("56");
        assertThat(graph.status("56", "token-fixture")).isEqualTo("IN_PROGRESS");
        assertThat(graph.status("56", "token-fixture")).isEqualTo("FINISHED");
        assertThat(graph.publish("34", "56", "token-fixture")).isEqualTo("78");
        assertThat(requests).allMatch(r -> r.uri().getHost().equals("graph.facebook.com"));
        assertThat(requests).extracting(r -> r.method() + " " + r.uri().getPath())
                .containsExactly("GET /v27.0/debug_token", "GET /v27.0/34", "POST /v27.0/34/media",
                        "GET /v27.0/56", "GET /v27.0/56", "POST /v27.0/34/media_publish");
    }

    @Test
    void rejectsMissingPermissionAndExpiresWithSafeCodes() {
        var graph = new CampaignGraph(request -> new CampaignGraph.Response(200,
                "{\"data\":{\"app_id\":\"12\",\"is_valid\":true,\"expires_at\":0,\"scopes\":[\"instagram_basic\"]}}", ""));
        assertThatThrownBy(() -> graph.check("34", "12", "marker", "token")).hasMessage("permission_missing");
        var expired = new CampaignGraph(request -> new CampaignGraph.Response(200,
                "{\"data\":{\"app_id\":\"12\",\"is_valid\":true,\"expires_at\":1}}", ""));
        assertThatThrownBy(() -> expired.check("34", "12", "marker", "token")).hasMessage("token_expiring");
    }

    @Test
    void throttlesAndOmitsProviderDetails() {
        var graph = new CampaignGraph(request -> new CampaignGraph.Response(429, "SENSITIVE_FIXTURE", "90"));
        assertThatThrownBy(() -> graph.status("1", "TOKEN"))
                .isInstanceOfSatisfying(CampaignGraph.Failure.class, e -> {
                    assertThat(e.code).isEqualTo("provider_rate_limit");
                    assertThat(e.retrySeconds).isEqualTo(90);
                    assertThat(e.getCause()).isNull();
                    assertThat(e.getMessage()).doesNotContain("TOKEN", "SENSITIVE_FIXTURE");
                });
    }
}
