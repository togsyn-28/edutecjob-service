package com.togsyn.tech.utility;

import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Component
public class KeycloakUtility {

    public String getAdminToken() {
        RestTemplate restTemplate = new RestTemplate();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("grant_type", "password");
        body.add("client_id", "admin-cli");
        body.add("username", "admin");   // replace with your Keycloak admin user
        body.add("password", "admin");   // replace with your Keycloak admin password

        HttpEntity<MultiValueMap<String, String>> entity = new HttpEntity<>(body, headers);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                "http://localhost:8084/realms/master/protocol/openid-connect/token",
                entity,
                Map.class
        );

        return (String) response.getBody().get("access_token");
    }

    public void sendPasswordResetEmail(String email) {

        RestTemplate restTemplate = new RestTemplate();

        String adminToken = getAdminToken();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(adminToken);

        HttpEntity<Void> entity =
                new HttpEntity<>(headers);

        ResponseEntity<List> usersResponse = restTemplate.exchange(
                        "http://localhost:8084/admin/realms/togsyn/users?email=" + email,
                        HttpMethod.GET,
                        entity,
                        List.class
                );

        List users = usersResponse.getBody();

        if (users == null || users.isEmpty()) {
            throw new RuntimeException("User not found");
        }

        Map user = (Map) users.get(0);

        String userId = (String) user.get("id");

        HttpHeaders emailHeaders =
                new HttpHeaders();

        emailHeaders.setBearerAuth(adminToken);
        emailHeaders.setContentType(
                MediaType.APPLICATION_JSON);

        HttpEntity<List<String>> emailEntity =
                new HttpEntity<>(
                        List.of("UPDATE_PASSWORD"),
                        emailHeaders
                );

        restTemplate.exchange(
                "http://localhost:8084/admin/realms/togsyn/users/"
                        + userId
                        + "/execute-actions-email",
                HttpMethod.PUT,
                emailEntity,
                Void.class
        );
    }
}
