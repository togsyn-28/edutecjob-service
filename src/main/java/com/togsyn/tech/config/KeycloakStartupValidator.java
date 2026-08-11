package com.togsyn.tech.config;

import com.togsyn.tech.utility.KeycloakAdminProperties;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Component
public class KeycloakStartupValidator {

    private static final Logger log = LoggerFactory.getLogger(KeycloakStartupValidator.class);

    private final KeycloakAdminProperties properties;
    private final Environment environment;

    public KeycloakStartupValidator(KeycloakAdminProperties properties, Environment environment) {
        this.properties = properties;
        this.environment = environment;
    }

    @PostConstruct
    void validate() {
        KeycloakAdminProperties.Admin admin = properties.getAdmin();
        boolean hasClientSecret = admin.getClientSecret() != null && !admin.getClientSecret().isBlank();
        boolean usingDefaultAdminCreds = "admin".equals(admin.getUsername()) && "admin".equals(admin.getPassword());

        if (!hasClientSecret) {
            log.error("Keycloak admin client-secret is NOT configured — falling back to the ROPC " +
                    "password grant using an admin account. Not recommended for production. Configure " +
                    "keycloak.admin.client-secret with a dedicated service-account client instead.");
        }

        if (usingDefaultAdminCreds) {
            log.error("Keycloak admin username/password are both the literal default 'admin' — " +
                    "this MUST be changed before any non-local deployment.");
        }

        boolean isProd = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> p.equalsIgnoreCase("prod") || p.equalsIgnoreCase("production"));

        if (isProd && (!hasClientSecret || usingDefaultAdminCreds)) {
            throw new IllegalStateException(
                    "Refusing to start in production profile with insecure Keycloak admin configuration. " +
                            "Set keycloak.admin.client-secret (and change default admin credentials) before deploying.");
        }
    }
}
