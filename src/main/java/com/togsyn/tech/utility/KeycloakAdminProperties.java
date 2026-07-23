package com.togsyn.tech.utility;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "keycloak")
@Data
public class KeycloakAdminProperties {

    private String serverUrl;
    private String targetRealm;
    private Admin admin = new Admin();

    @Data
    public static class Admin {
        private String realm;
        private String clientId;
        private String clientSecret;
        private String username;
        private String password;
    }
}