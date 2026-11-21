package com.togsyn.tech.integration.instagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class InstagramOAuthMetaClientTest {
    private final HttpClient transport = mock(HttpClient.class);
    private final InstagramMetaClient client = new InstagramMetaClient("1825230771855223",
            "1442304551351688", "fixture-secret", "901", transport);

    @Test
    void authorizationUsesSeparateMetaAppAndConfigIds() {
        URI login = URI.create(client.authorize("fixture-state"));
        assertThat(login.getHost()).isEqualTo("www.facebook.com");
        assertThat(login.getPath()).isEqualTo("/dialog/oauth");
        assertThat(login.getQuery()).contains("client_id=1825230771855223", "config_id=1442304551351688",
                "redirect_uri=" + InstagramMetaClient.REDIRECT, "response_type=code", "state=fixture-state")
                .doesNotContain("fixture-secret", "scope=");
    }

    @Test
    void exchangesCodeAndVerifiesPortfolioAndAssignedAccount() throws Exception {
        configure(200, "901", ",\"expires_in\":3600");
        var token = client.exchange("fixture-code");
        assertThat(token.userId()).isEqualTo("901");
        assertThat(token.portfolioId()).isEqualTo("808");
        assertThat(token.configId()).isEqualTo("1442304551351688");
        assertThat(token.expiresAt()).isAfter(Instant.now());
        assertThat(token.toString()).doesNotContain("fixture-token");
    }

    @Test
    void acceptsTokenWithoutScheduledExpiry() throws Exception {
        configure(200, "901", "");
        assertThat(client.exchange("fixture-code").expiresAt()).isNull();
    }

    @Test
    void refusesMissingPermissionAndWrongAccountWithoutLeakingProviderErrors() throws Exception {
        configure(403, "901", "");
        assertThatThrownBy(() -> client.exchange("fixture-code"))
                .hasMessage("Instagram authorization could not be verified").hasNoCause();
        configure(200, "902", "");
        assertThatThrownBy(() -> client.exchange("fixture-code"))
                .hasMessage("Instagram authorization could not be verified").hasNoCause();
    }

    @SuppressWarnings("unchecked")
    private void configure(int accountStatus, String account, String expiry) throws Exception {
        doAnswer(invocation -> {
            HttpRequest request = invocation.getArgument(0);
            assertThat(request.method()).isEqualTo("GET");
            assertThat(request.uri().getHost()).isEqualTo("graph.facebook.com");
            String body;
            int status = 200;
            switch (request.uri().getPath()) {
                case "/v27.0/oauth/access_token" -> {
                    assertThat(request.uri().getQuery()).contains("client_id=1825230771855223",
                            "redirect_uri=" + InstagramMetaClient.REDIRECT, "code=fixture-code")
                            .doesNotContain("config_id");
                    body = "{\"access_token\":\"fixture-token\"" + expiry + "}";
                }
                case "/v27.0/me" -> {
                    assertThat(request.headers().firstValue("Authorization")).contains("Bearer fixture-token");
                    assertThat(request.uri().getQuery()).isEqualTo("fields=client_business_id");
                    body = "{\"client_business_id\":\"808\"}";
                }
                case "/v27.0/me/assigned_instagram_accounts" -> {
                    assertThat(request.headers().firstValue("Authorization")).contains("Bearer fixture-token");
                    assertThat(request.uri().getQuery()).isEqualTo("fields=id,username");
                    status = accountStatus;
                    body = status == 200 ? "{\"data\":[{\"id\":\"" + account + "\",\"username\":\"edutecjob\"}]}"
                            : "{\"error\":{\"message\":\"fixture-token\"}}";
                }
                default -> throw new AssertionError("Unexpected Meta request path");
            }
            HttpResponse<String> response = mock(HttpResponse.class);
            when(response.statusCode()).thenReturn(status);
            when(response.body()).thenReturn(body);
            return response;
        }).when(transport).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }
}
