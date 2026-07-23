package com.togsyn.tech.service;

import com.togsyn.tech.dto.SignupRequestDTO;
import com.togsyn.tech.entity.Country;
import com.togsyn.tech.entity.UserRole;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.exception.UserAlreadyExistsException;
import com.togsyn.tech.repo.CountryRepository;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.togsyn.tech.utility.KeycloakUtility;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.ResponseEntity;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class SignUpService {

    private final UserDetailsRepository userDetailsRepository;
    private final RoleRepository roleRepository;
    private final KeycloakUtility keycloakUtility;
    private final CountryRepository countryRepository;
    private final RestTemplate restTemplate;

    private static final String CREDENTIAL_TYPE_PASSWORD = "password";

    @Value("${keycloak.base-url}")
    private String keycloakBaseUrl;

    @Value("${keycloak.admin.realm}")
    private String realm;

    public void signup(SignupRequestDTO request) {

        log.info("SIGNUP API HIT");
        log.info("Signup request received for email: {}", request.getEmail());
        log.info("Roles received: {}", request.getRole());

        validateUser(request.getEmail());

        UserDetails user = buildUser(request);

        String keycloakUserId = createUserInKeycloak(request);

        user.setUserId(keycloakUserId);

        List<UserRole> userRoles = buildUserRoles(user, request.getRole());

        user.setUserRoles(userRoles);

        UserDetails savedUser = userDetailsRepository.save(user);

        log.info(
                "User registered successfully. userId: {} email: {}",
                savedUser.getUserId(),
                savedUser.getEmail()
        );
    }

    private void validateUser(String email) {

        UserDetails existingUser =
                userDetailsRepository.findByEmail(email);

        if (existingUser != null) {
            throw new UserAlreadyExistsException(
                    "Email already exists"
            );
        }
    }

    private UserDetails buildUser(SignupRequestDTO request) {

        UserDetails user = new UserDetails();

        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setPhone(request.getPhone());
        Country country = countryRepository
                        .findById(
                                request.getMobileCountryId()
                        )
                        .orElseThrow();

        user.setMobileCountry(country);
        user.setEmail(request.getEmail());

        return user;
    }

    private List<UserRole> buildUserRoles(
            UserDetails user,
            List<String> roleCodes
    ) {

        roleCodes.forEach(roleCode -> {

            Role role = roleRepository
                    .findByRoleCode(roleCode)
                    .orElseThrow(() ->
                            new RuntimeException("Role not found: " + roleCode));

            UserRole userRole = new UserRole();
            userRole.setUserDetails(user);
            userRole.setRole(role);

            user.getUserRoles().add(userRole);
        });

        return user.getUserRoles();
    }

    private String createUserInKeycloak(
            SignupRequestDTO request
    ) {

        try {

            String token = keycloakUtility.getAdminToken();

            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);
            headers.setContentType(MediaType.APPLICATION_JSON);

            Map<String, Object> userPayload = buildUserPayload(request);

            HttpEntity<Map<String, Object>> entity =
                    new HttpEntity<>(userPayload, headers);

            String url = String.format(
                    "%s/admin/realms/%s/users",
                    keycloakBaseUrl,
                    realm
            );

            ResponseEntity<String> response =
                    restTemplate.postForEntity(
                            url,
                            entity,
                            String.class
                    );

            String location =
                    response.getHeaders().getFirst("Location");

            return location != null
                    ? location.substring(
                    location.lastIndexOf("/") + 1)
                    : null;

        } catch (Exception ex) {

            throw new RuntimeException(
                    "Failed to create user in Keycloak",
                    ex
            );
        }
    }

    private Map<String, Object> buildUserPayload(SignupRequestDTO request) {

        Map<String, Object> payload = new HashMap<>();

        payload.put("username", request.getEmail());
        payload.put("email", request.getEmail());
        payload.put("firstName", request.getFirstName());
        payload.put("lastName", request.getLastName());
        payload.put("enabled", true);
        payload.put(
                "credentials",
                List.of(buildCredentialPayload(request.getPassword()))
        );

        return payload;
    }

    private Map<String, Object> buildCredentialPayload(String rawPassword) {
        Map<String, Object> credential = new HashMap<>();
        credential.put("type", CREDENTIAL_TYPE_PASSWORD);
        credential.put("value", rawPassword);
        credential.put("temporary", false);
        return credential;
    }
}