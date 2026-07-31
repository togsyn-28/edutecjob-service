package com.togsyn.tech.service;

import com.togsyn.tech.utility.KeycloakUtility;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import java.util.List;
import java.util.Map;

@Service
public class KeycloakService {

    @Value("${keycloak.base-url}")
    private String keycloakUrl;

    @Value("${keycloak.admin.realm}")
    private String realm;

    @Value("${keycloak.target-realm}")
    private String targetRealm;

    private final KeycloakUtility keycloakUtility;

    private final RestTemplate restTemplate;

    public KeycloakService(KeycloakUtility keycloakUtility, RestTemplate restTemplate){
        this.keycloakUtility = keycloakUtility;
        this.restTemplate = restTemplate;
    }

    public void sendPasswordResetEmail(
            String email) {

        String token =
                keycloakUtility.getAdminToken();



        HttpHeaders headers =
                new HttpHeaders();

        headers.setBearerAuth(token);

        HttpEntity<?> request =
                new HttpEntity<>(headers);

        ResponseEntity<List> response =
                restTemplate.exchange(
                        keycloakUrl +
                                "/admin/realms/" +
                                realm +
                                "/users?email=" +
                                email,
                        HttpMethod.GET,
                        request,
                        List.class);

        List<?> users =
                response.getBody();

        if (users == null ||
                users.isEmpty()) {

            throw new RuntimeException(
                    "User not found");
        }

        Map<?, ?> user =
                (Map<?, ?>) users.get(0);

        String userId =
                (String) user.get("id");

        HttpHeaders emailHeaders =
                new HttpHeaders();

        emailHeaders.setBearerAuth(token);
        emailHeaders.setContentType(
                MediaType.APPLICATION_JSON);

        List<String> actions =
                List.of("UPDATE_PASSWORD");

        HttpEntity<List<String>>
                emailEntity =
                new HttpEntity<>(
                        actions,
                        emailHeaders);

        restTemplate.put(
                keycloakUrl +
                        "/admin/realms/" +
                        realm +
                        "/users/" +
                        userId +
                        "/execute-actions-email",
                emailEntity);

    }

    public void deleteUserFromKeycloak(
            String userId) {

        String token =
                keycloakUtility.getAdminToken();

        HttpHeaders headers =
                new HttpHeaders();

        headers.setBearerAuth(token);

        HttpEntity<?> request =
                new HttpEntity<>(headers);

        System.out.println(
                "DELETE URL = "
                        + keycloakUrl
                        + "/admin/realms/"
                        + targetRealm
                        + "/users/"
                        + userId
        );

        restTemplate.exchange(
                keycloakUrl +
                        "/admin/realms/" +
                        targetRealm +
                        "/users/" +
                        userId,
                HttpMethod.DELETE,
                request,
                Void.class
        );
    }
}