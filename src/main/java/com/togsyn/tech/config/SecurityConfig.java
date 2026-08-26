package com.togsyn.tech.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.List;

@Configuration
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        log.info("Security config loaded");

        http
                .csrf(csrf -> csrf.disable()) // OK: stateless JWT bearer auth, no session cookies used

                .cors(cors -> {})

                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // --- Explicit, narrow allow-list of genuinely public endpoints ---
                        // Previously this included a blanket "/api/**" rule, which made
                        // almost the entire API (including anything under /api/wallet,
                        // /api/payments, and general /api/** master-data endpoints)
                        // unauthenticated. That has been replaced with only the specific
                        // paths that actually need to be public.

                        .requestMatchers(
                                "/api/auth/signup",
                                "/api/auth/login",
                                "/api/auth/roles",
                                "/api/auth/forgot-password",
                                "/actuator/health",
                        "        /actuator/health/**",
                                "/api/countries"
                        ).permitAll()


                        // Master-data lookups (dropdown options etc.) are read-only and
                        // safe to expose publicly. Writes are NOT public — see below.
                        .requestMatchers(HttpMethod.GET, "/category-fields/**").permitAll()

                        // NOTE: previously POST /category-fields/** was also permitAll.
                        // Creating master-data records is a write operation and should
                        // require authentication — verify this is the intended change
                        // before deploying; if anonymous "Other" submissions are a real
                        // product requirement, scope this to a dedicated, rate-limited
                        // endpoint instead of leaving all POSTs open.

                        .requestMatchers("/users/roles").permitAll()

                        // Everything else — including /api/wallet/**, /api/payments/**,
                        // /users/{userId}, and any other /api/** endpoint not explicitly
                        // listed above — now requires authentication.
                        .anyRequest().authenticated()
                )

                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(jwt -> {}));

        return http.build();
    }

    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        config.setAllowedOrigins(List.of(
                "http://localhost:4200",
                "http://13.205.247.100",
                "https://edutecjob.com"
        ));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsFilter(source);
    }
}