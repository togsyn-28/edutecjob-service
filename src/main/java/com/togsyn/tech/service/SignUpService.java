package com.togsyn.tech.service;

import com.togsyn.tech.dto.SignupRequestDTO;
import com.togsyn.tech.entity.Country;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserRole;
import com.togsyn.tech.exception.CountryNotFoundException;
import com.togsyn.tech.exception.KeycloakProvisioningException;
import com.togsyn.tech.exception.RoleNotFoundException;
import com.togsyn.tech.exception.UserAlreadyExistsException;
import com.togsyn.tech.repo.CountryRepository;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.repo.WalletRepository;
import com.togsyn.tech.utility.KeycloakUtility;
import com.togsyn.tech.entity.Wallet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class SignUpService {

    private final UserDetailsRepository userDetailsRepository;
    private final RoleRepository roleRepository;
    private final KeycloakUtility keycloakUtility;
    private final CountryRepository countryRepository;
    private final WalletRepository walletRepository;
    private final RestTemplate restTemplate;

    private static final String CREDENTIAL_TYPE_PASSWORD = "password";

    @Value("${keycloak.base-url}")
    private String keycloakBaseUrl;

    @Value("${keycloak.target-realm}")
    private String targetRealm;

    /**
     * NOTE: intentionally NOT @Transactional at the method level.
     * The Keycloak call is an external side effect that a DB rollback
     * cannot undo — so instead of relying on transactional rollback,
     * we manually compensate (delete the Keycloak user) if the local
     * DB save fails after Keycloak succeeds. See compensateKeycloakUser().
     */
    public void signup(SignupRequestDTO request) {

        String normalizedEmail = request.getEmail().trim().toLowerCase();
        request.setEmail(normalizedEmail);

        log.info("Signup requested for email: {}", maskEmail(normalizedEmail));

        // Fail fast on things Bean Validation can't check (relational lookups)
        validateUserDoesNotExist(normalizedEmail);

        Country country = countryRepository.findById(request.getMobileCountryId())
                .orElseThrow(() -> new CountryNotFoundException("Selected country is invalid"));

        List<Role> resolvedRoles = resolveRoles(request.getRole());

        // External call happens BEFORE local persistence, so we know exactly
        // what to compensate if the next step fails.
        String keycloakUserId = createUserInKeycloak(request);

        try {
            UserDetails user = buildUser(request, country);
            user.setUserId(keycloakUserId);
            user.setUserRoles(buildUserRoles(user, resolvedRoles));

            user = userDetailsRepository.save(user);
            Wallet wallet = new Wallet();
            wallet.setUserDetails(user);
            wallet.setBalance(BigDecimal.ZERO);
            wallet.setCurrencyCode(country.getCurrencyCode());
            walletRepository.save(wallet);
            log.info("Wallet created successfully for userId:{}", user.getId());

            log.info("User registered successfully. userId: {}", keycloakUserId);

        } catch (DataIntegrityViolationException dive) {
            // Most likely a duplicate email race condition slipping past the
            // earlier check (requires a DB-level UNIQUE constraint on email).
            compensateKeycloakUser(keycloakUserId);
            throw new UserAlreadyExistsException("Email already exists");

        } catch (Exception ex) {
            log.error("Local signup persistence failed after Keycloak user {} was created; rolling back",
                    keycloakUserId, ex);
            compensateKeycloakUser(keycloakUserId);
            throw new KeycloakProvisioningException("Registration failed. Please try again.", ex);
        }
    }

    private void validateUserDoesNotExist(String email) {
        UserDetails existingUser = userDetailsRepository.findByEmail(email);
        if (existingUser != null) {
            throw new UserAlreadyExistsException("Email already exists");
        }
    }

    private List<Role> resolveRoles(List<String> roleCodes) {
        return roleCodes.stream()
                .distinct()
                .map(code -> roleRepository.findByRoleCode(code)
                        .orElseThrow(() -> new RoleNotFoundException("Invalid role: " + code)))
                .toList();
    }

    private UserDetails buildUser(SignupRequestDTO request, Country country) {
        log.info("SIGNUP REQUEST => EMAIL={} FIRSTNAME={} LASTNAME ={}", request.getEmail(),request.getFirstName(),request.getLastName());
        UserDetails user = new UserDetails();
        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        user.setPhone(request.getPhone().trim());
        user.setMobileCountry(country);
        user.setEmail(request.getEmail());
        return user;
    }

    private List<UserRole> buildUserRoles(UserDetails user, List<Role> roles) {
        return roles.stream().map(role -> {
            UserRole userRole = new UserRole();
            userRole.setUserDetails(user);
            userRole.setRole(role);
            return userRole;
        }).toList();
    }

    private String createUserInKeycloak(SignupRequestDTO request) {
        try {
            String token = keycloakUtility.getAdminToken();

            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);
            headers.setContentType(MediaType.APPLICATION_JSON);

            Map<String, Object> userPayload = buildUserPayload(request);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(userPayload, headers);

            String url = String.format("%s/admin/realms/%s/users", keycloakBaseUrl, targetRealm);

            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);

            String location = response.getHeaders().getFirst("Location");
            if (location == null) {
                throw new KeycloakProvisioningException("Identity provider did not confirm user creation");
            }
            return location.substring(location.lastIndexOf("/") + 1);

        } catch (RestClientException ex) {
            throw new KeycloakProvisioningException("Failed to create user in identity provider", ex);
        }
    }

    /**
     * Compensating action: deletes the Keycloak user that was just created
     * if the local DB save afterwards fails, preventing a permanently
     * orphaned account (email stuck forever, unable to re-signup).
     * Deliberately swallows its own errors — we're already in an error
     * path and must not mask the original failure. Logs loudly instead
     * so ops can alert on it / clean up manually if the delete itself fails.
     */
    private void compensateKeycloakUser(String keycloakUserId) {
        if (keycloakUserId == null) {
            return;
        }
        try {
            String token = keycloakUtility.getAdminToken();
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);

            String url = String.format("%s/admin/realms/%s/users/%s", keycloakBaseUrl, targetRealm, keycloakUserId);
            restTemplate.exchange(url, HttpMethod.DELETE, new HttpEntity<>(headers), Void.class);

            log.warn("Compensating delete succeeded for orphaned Keycloak user {}", keycloakUserId);

        } catch (Exception ex) {
            log.error("CRITICAL: failed to roll back Keycloak user {} after local signup failure. " +
                    "Manual cleanup required — this email is likely stuck.", keycloakUserId, ex);
        }
    }

    private Map<String, Object> buildUserPayload(SignupRequestDTO request) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("username", request.getEmail());
        payload.put("email", request.getEmail());
        payload.put("firstName", request.getFirstName());
        payload.put("lastName", request.getLastName());
        payload.put("enabled", true);
        payload.put("credentials", List.of(buildCredentialPayload(request.getPassword())));
        return payload;
    }

    private Map<String, Object> buildCredentialPayload(String rawPassword) {
        Map<String, Object> credential = new HashMap<>();
        credential.put("type", CREDENTIAL_TYPE_PASSWORD);
        credential.put("value", rawPassword);
        credential.put("temporary", false);
        return credential;
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int at = email.indexOf('@');
        String name = email.substring(0, at);
        String domain = email.substring(at);
        if (name.length() <= 2) return "**" + domain;
        return name.charAt(0) + "***" + name.charAt(name.length() - 1) + domain;
    }
}