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

            Map<String, Object> userPayload = new HashMap<>();

            userPayload.put("username", request.getEmail());
            userPayload.put("email", request.getEmail());
            userPayload.put("firstName",
                    request.getFirstName());
            userPayload.put("lastName",
                    request.getLastName());
            userPayload.put("enabled", true);

            userPayload.put(
                    "credentials",
                    List.of(
                            Map.of(
                                    "type", "password",
                                    "value", request.getPassword(),
                                    "temporary", false
                            )
                    )
            );

            HttpEntity<Map<String, Object>> entity =
                    new HttpEntity<>(userPayload, headers);

            RestTemplate restTemplate = new RestTemplate();

            ResponseEntity<String> response =
                    restTemplate.postForEntity(
                            "http://localhost:8084/admin/realms/togsyn/users",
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
}