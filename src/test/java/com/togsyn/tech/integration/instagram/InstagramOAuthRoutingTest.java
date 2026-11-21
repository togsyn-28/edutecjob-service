package com.togsyn.tech.integration.instagram;

import com.togsyn.tech.config.SecurityConfig;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.utility.CorsProperties;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.mockito.Mockito.mock;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class InstagramOAuthRoutingTest {
    private static final String BASE = "/api/integrations/instagram";

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    static class TestWeb {
        @Bean CorsProperties cors() { return new CorsProperties(); }
        @Bean JwtDecoder jwtDecoder() { return mock(JwtDecoder.class); }
        @Bean UserDetailsRepository userRepository() { return mock(UserDetailsRepository.class); }
        @Bean InstagramOAuthStore store() { return mock(InstagramOAuthStore.class); }
        @Bean InstagramMetaClient meta() { return mock(InstagramMetaClient.class); }
    }

    @Test
    void onlyTheExactGetCallbackIsPublic() throws Exception {
        try (var context = new AnnotationConfigWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("instagram-test",
                    Map.of("integration.instagram.enabled", "true", "integration.instagram.token-key",
                            Base64.getEncoder().encodeToString(new byte[32]))));
            context.register(TestWeb.class, SecurityConfig.class, InstagramOAuthController.class);
            context.refresh();
            var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            mvc.perform(get(BASE + "/callback")).andExpect(status().isBadRequest())
                    .andExpect(content().string(""));
            mvc.perform(post(BASE + "/callback")).andExpect(status().isUnauthorized());
            mvc.perform(get(BASE + "/status")).andExpect(status().isUnauthorized());
            mvc.perform(post(BASE + "/connect")).andExpect(status().isUnauthorized());
            mvc.perform(delete(BASE + "/connection")).andExpect(status().isUnauthorized());
            mvc.perform(get("/unrelated-private-route")).andExpect(status().isUnauthorized());
            mvc.perform(post(BASE + "/connect").with(jwt().jwt(token -> token.subject("learner")
                    .expiresAt(Instant.now().plusSeconds(60))).authorities(() -> "ROLE_ADMIN")))
                    .andExpect(status().isForbidden());
        }
    }
}
