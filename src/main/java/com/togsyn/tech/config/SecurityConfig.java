package com.togsyn.tech.config;

import com.togsyn.tech.utility.CorsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    private final CorsProperties corsProperties;

    public SecurityConfig(CorsProperties corsProperties) {
        this.corsProperties = corsProperties;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        log.info("Security config loaded");

        http
                .csrf(csrf -> csrf.disable()) // OK: stateless JWT bearer auth, no session cookies used

                // Explicitly wired to our CorsConfigurationSource bean below.
                // cors(cors -> {}) with no source configured leaves Spring
                // Security unable to resolve any allowed origins, so it
                // rejects every preflight with 403 "Invalid CORS request"
                // regardless of what any separately-registered CorsFilter
                // bean says — Security's own .cors() integration doesn't
                // discover CorsFilter beans, only CorsConfigurationSource.
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/integrations/instagram/callback").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/games-campaign/events").permitAll()



                        .requestMatchers(
                                "/api/auth/signup",
                                "/api/auth/login",
                                "/api/auth/roles",
                                "/api/auth/forgot-password",
                                "/actuator/health",
                                "/actuator/health/**",
                                "/api/countries",
                                "/users/roles",
                                "/sitemap.xml"
                        ).permitAll()



                        // Public reference/taxonomy data and the public job board only —
                        // NOT a blanket match, since /category-fields/** also holds
                        // per-user endpoints (dynamic-data/{userId}/..., candidate-profile,
                        // shortlisted, etc.) that must stay behind authentication.
                        .requestMatchers(HttpMethod.GET,
                                "/category-fields/skill/{skillId}",
                                "/category-fields/recruiter/{skillId}",
                                "/category-fields/teaching-levels",
                                "/category-fields/companies",
                                "/category-fields/notice-periods",
                                "/category-fields/license-types",
                                "/category-fields/vehicle-types",
                                "/category-fields/medical-qualifications",
                                "/category-fields/medical-specializations",
                                "/category-fields/machine-expertise",
                                "/category-fields/quality-standards",
                                "/category-fields/safety-certifications",
                                "/category-fields/production-line-types",
                                "/category-fields/sales-domain-expertise",
                                "/category-fields/marketing-tools",
                                "/category-fields/preferred-sales-types",
                                "/category-fields/finance-domain-expertise",
                                "/category-fields/finance-certifications",
                                "/category-fields/finance-software",
                                "/category-fields/competitive-exams",
                                "/category-fields/government-job-categories",
                                "/category-fields/hospitality-domains",
                                "/category-fields/hospitality-certifications",
                                "/category-fields/all-jobs",
                                "/category-fields/job/{jobId}",
                                "/category-fields/job-dynamic-data/{jobId}",
                                "/category-fields/job-dynamic-data-display/{jobId}",
                                // Master skill/category list -- same class of public
                                // reference data as the /category-fields/* entries
                                // above. The frontend interceptor already withholds
                                // the auth token here for the public /jobs page, so
                                // without this the same call 401s on every
                                // authenticated page too (apply-job, more-info,
                                // candidate-search, dashboard-home, ...).
                                "/users/skills"
                        ).permitAll()

                        // Certificate verification -- anyone (e.g. an
                        // employer checking a candidate's claimed
                        // certificate) can look this up by its unguessable
                        // code, no login required. "My certificates" stays
                        // authenticated (see CertificateController).
                        .requestMatchers(HttpMethod.GET, "/certificates/verify/{code}").permitAll()

                        .anyRequest().authenticated()
                )

                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(jwt -> {}));

        return http.build();
    }

    // Single source of truth for CORS, wired directly into the security
    // filter chain above via .cors(cors -> cors.configurationSource(...)).
    // Don't also register a standalone CorsFilter bean for this — Spring
    // Security's own CORS handling already covers every request that goes
    // through this chain, and a second independently-maintained mechanism
    // is exactly what caused this to silently stop working before.
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        config.setAllowedOrigins(corsProperties.getAllowedOrigins());
        config.setAllowedHeaders(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}