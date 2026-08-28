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
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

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

                .cors(cors -> {})

                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()



                        .requestMatchers(
                                "/api/auth/signup",
                                "/api/auth/login",
                                "/api/auth/roles",
                                "/api/auth/forgot-password",
                                "/actuator/health",
                                "/actuator/health/**",
                                "/api/countries",
                                "/users/roles"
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
                                "/category-fields/job-dynamic-data-display/{jobId}"
                        ).permitAll()
                        .anyRequest().authenticated()
                )

                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(jwt -> {}));

        return http.build();
    }

    // Single source of truth for CORS: as a Filter bean, Spring Boot auto-registers this
    // globally (not just for paths matched by the security filter chain), so a separate
    // WebMvcConfigurer CORS mapping is unnecessary — don't add one back independently of
    // this config, since two independently-maintained origin lists can drift out of sync.
    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        config.setAllowedOrigins(corsProperties.getAllowedOrigins());
        config.setAllowedHeaders(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsFilter(source);
    }
}