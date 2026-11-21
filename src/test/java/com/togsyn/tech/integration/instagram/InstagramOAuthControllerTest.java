package com.togsyn.tech.integration.instagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.UserDetailsRepository;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

class InstagramOAuthControllerTest {
    private static final String PATH = "/api/integrations/instagram/callback";
    private static final String COOKIE = "__Host-etj-instagram-oauth";
    private final InstagramOAuthStore store = mock(InstagramOAuthStore.class);
    private final InstagramMetaClient meta = mock(InstagramMetaClient.class);
    private final UserDetailsRepository users = mock(UserDetailsRepository.class);
    private final InstagramOAuthController controller = new InstagramOAuthController(store, meta, users,
            Base64.getEncoder().encodeToString(new byte[32]));
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).build();
    private final String state = InstagramOAuthState.randomValue();
    private final String session = InstagramOAuthState.randomValue();
    private final UUID attempt = UUID.randomUUID();

    @BeforeEach
    void admin() {
        var user = new UserDetails();
        user.setId(12L);
        user.setActive(true);
        when(users.findByUserId("admin")).thenReturn(user);
        when(users.isAdmin(12L)).thenReturn(true);
    }

    @Test
    void validCallbackEncryptsAndReturnsOnlyFixedStatusLocation() throws Exception {
        when(store.consume(eq(InstagramOAuthState.digest(state)), eq(InstagramOAuthState.digest(session)), any()))
                .thenReturn(Optional.of(new InstagramOAuthStore.Attempt(attempt, "admin")));
        when(meta.exchange("callback-code")).thenReturn(new InstagramMetaClient.Token("11", "edutecjob", "55", "77", "fake-token", Instant.now().plusSeconds(3600)));
        when(store.finish(eq(attempt), eq("11"), eq("edutecjob"), eq("55"), eq("77"), any(), any(), any())).thenReturn(true);
        mvc.perform(get(PATH).param("state", state).param("code", "callback-code").cookie(new Cookie(COOKIE, session)))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("https://www.edutecjob.com/admin-dashboard/instagram?result=connected"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(content().string(""));
        var ciphertext = ArgumentCaptor.forClass(byte[].class);
        verify(store).finish(eq(attempt), eq("11"), eq("edutecjob"), eq("55"), eq("77"), ciphertext.capture(), any(), any());
        assertThat(new String(ciphertext.getValue(), StandardCharsets.UTF_8)).doesNotContain("fake-token");
        assertThat(ciphertext.getValue()).hasSize(1 + 12 + 10 + 16);
        assertThat(ciphertext.getValue()[0]).isEqualTo((byte) 2);
    }

    @Test
    void missingAndDuplicateStateDoNotReachStore() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isBadRequest());
        mvc.perform(get(PATH).param("state", state, state).cookie(new Cookie(COOKIE, session)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(store, meta);
    }

    @Test
    void unrecognizedBindingDoesNotExchange() throws Exception {
        mvc.perform(get(PATH).param("state", state).param("code", "callback-code").cookie(new Cookie(COOKIE, session)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(meta);
    }

    @Test
    void removedAdminCannotExchangeOrLinkWithAnOtherwiseValidAttempt() throws Exception {
        when(users.isAdmin(12L)).thenReturn(false);
        when(store.consume(eq(InstagramOAuthState.digest(state)), eq(InstagramOAuthState.digest(session)), any()))
                .thenReturn(Optional.of(new InstagramOAuthStore.Attempt(attempt, "admin")));
        mvc.perform(get(PATH).param("state", state).param("code", "fixture-code").cookie(new Cookie(COOKIE, session)))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("https://www.edutecjob.com/admin-dashboard/instagram?result=failed"))
                .andExpect(content().string(""));
        verifyNoInteractions(meta);
        verify(store).cancel(attempt);
        verify(store, never()).finish(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void providerFailureReturnsOnlyFixedOutcome() throws Exception {
        when(store.consume(eq(InstagramOAuthState.digest(state)), eq(InstagramOAuthState.digest(session)), any()))
                .thenReturn(Optional.of(new InstagramOAuthStore.Attempt(attempt, "admin")));
        when(meta.exchange("fixture-code")).thenThrow(new IllegalStateException("fixture-secret"));
        mvc.perform(get(PATH).param("state", state).param("code", "fixture-code").cookie(new Cookie(COOKIE, session)))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl("https://www.edutecjob.com/admin-dashboard/instagram?result=failed"))
                .andExpect(content().string(""));
        verify(store).cancel(attempt);
        verify(store, never()).finish(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void connectRequiresAdminAndIssuesSecureShortSessionBinding() {
        Jwt jwt = Jwt.withTokenValue("fixture").header("alg", "RS256").subject("admin")
                .expiresAt(Instant.now().plusSeconds(60)).build();
        when(meta.authorize(any())).thenReturn("https://www.facebook.com/dialog/oauth");
        var response = controller.connect(jwt);
        assertThat(response.getHeaders().getFirst("Set-Cookie"))
                .contains(COOKIE + "=", "Secure", "HttpOnly", "SameSite=Lax", "Path=/").doesNotContain("Domain=");
        verify(store).begin(any(), eq("admin"), any(), any(), eq(jwt.getExpiresAt()));
        when(users.isAdmin(12L)).thenReturn(false);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> controller.connect(jwt))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
    }
}
