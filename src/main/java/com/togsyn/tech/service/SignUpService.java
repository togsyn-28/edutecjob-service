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
import com.togsyn.tech.utility.KeycloakRoleMapper;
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
    private final KeycloakService keycloakService;
    private final CountryRepository countryRepository;
    private final WalletRepository walletRepository;
    private final RestTemplate restTemplate;
    private final EmailVerificationNotificationService emailVerificationNotificationService;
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
        // Funnel visibility (launch-readiness Priority 6) -- no email/PII,
        // just the roles requested, so registrations can be counted by role
        // without a DB join. See the SUCCESS line below for the matching
        // completion event.
        log.info("FUNNEL_EVENT event=REGISTRATION_ATTEMPT roles={}", request.getRole());
        // Fail fast on things Bean Validation can't check (relational lookups)
        validateUserDoesNotExist(normalizedEmail);
        Country country = countryRepository.findById(request.getMobileCountryId()).orElseThrow(() -> new CountryNotFoundException("Selected country is invalid"));
        List<Role> resolvedRoles = resolveRoles(request.getRole());
        // External call happens BEFORE local persistence, so we know exactly
        // what to compensate if the next step fails.
        String keycloakUserId = createUserInKeycloak(request);
        try {
            // Keycloak previously only got the user account itself -- the
            // role was assigned in our own DB and never pushed to Keycloak's
            // role-mappings, so the Keycloak admin console showed every new
            // signup with no role at all. Assigning it here, inside the same
            // external-side-effect phase as user creation, keeps Keycloak
            // and the local DB in agreement from the moment of signup,
            // instead of only syncing later via the separate /assign-roles
            // endpoint (used today for the zero-role "pick your profile"
            // follow-up screen and admin role changes, not initial signup).
            assignRolesInKeycloak(keycloakUserId, resolvedRoles);
        } catch (Exception ex) {
            log.error("Keycloak role assignment failed for user {}; rolling back", keycloakUserId, ex);
            compensateKeycloakUser(keycloakUserId);
            throw new KeycloakProvisioningException("Registration failed. Please try again.", ex);
        }
        try {
            UserDetails user = buildUser(request, country);
            user.setUserId(keycloakUserId);
            user.setAuthProvider("LOCAL");
            // Sweep-eligible: EmailVerificationEnforcementService will pick this
            // account up once the 48h grace period elapses (see that class).
            user.setEmailVerificationEnforced(false);
            user.setUserRoles(buildUserRoles(user, resolvedRoles));
            user = userDetailsRepository.save(user);
            Wallet wallet = new Wallet();
            wallet.setUserDetails(user);
            wallet.setBalance(BigDecimal.ZERO);
            wallet.setCurrencyCode(country.getCurrencyCode());
            walletRepository.save(wallet);
            log.info("Wallet created successfully for userId:{}", user.getId());
            log.info("User registered successfully. userId: {}", keycloakUserId);
            log.info("FUNNEL_EVENT event=REGISTRATION_SUCCESS userDetailsId={} roles={}", user.getId(), request.getRole());
            // New signups only (see buildUserPayload) — existing accounts and
            // Google-federated logins are untouched by this requirement.
            emailVerificationNotificationService.triggerAsync(normalizedEmail);
        } catch (DataIntegrityViolationException dive) {
            compensateKeycloakUser(keycloakUserId);
            throw new UserAlreadyExistsException("Email already exists");
        } catch (Exception ex) {
            log.error("Local signup persistence failed after Keycloak user {} was created; rolling back", keycloakUserId, ex);
            compensateKeycloakUser(keycloakUserId);
            throw new KeycloakProvisioningException("Registration failed. Please try again.", ex);
        }
    }

    /**
     * Provisions the local profile + wallet for a user who authenticated via
     * a federated identity provider (e.g. Google) instead of our own signup
     * form. Keycloak already created the identity itself via first-broker-
     * login before this is ever called — unlike signup(), there's no
     * Keycloak user to create here. Idempotent: a repeat call for a userId
     * that already has a profile (e.g. the browser retries after a network
     * blip) returns the existing row instead of erroring.
     */
    public UserDetails provisionSocialUser(String userId, String email, String firstName, String lastName, String phone, Long mobileCountryId) {
        UserDetails existing = userDetailsRepository.findByUserId(userId);
        if (existing != null) {
            return existing;
        }
        Country country = countryRepository.findById(mobileCountryId).orElseThrow(() -> new CountryNotFoundException("Selected country is invalid"));
        UserDetails user = new UserDetails();
        user.setUserId(userId);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email == null ? null : email.trim().toLowerCase());
        user.setPhone(phone.trim());
        user.setMobileCountry(country);
        // Google-federated identity — permanently exempt from the email
        // verification grace-period sweep (emailVerificationEnforced stays
        // at its default true).
        user.setAuthProvider("GOOGLE");
        try {
            user = userDetailsRepository.save(user);
            Wallet wallet = new Wallet();
            wallet.setUserDetails(user);
            wallet.setBalance(BigDecimal.ZERO);
            wallet.setCurrencyCode(country.getCurrencyCode());
            walletRepository.save(wallet);
            log.info("Social profile provisioned successfully. userId: {}", userId);
            return user;
        } catch (DataIntegrityViolationException dive) {
            throw new UserAlreadyExistsException("Email already exists");
        }
    }

    private void validateUserDoesNotExist(String email) {
        UserDetails existingUser = userDetailsRepository.findByEmail(email);
        if (existingUser != null) {
            throw new UserAlreadyExistsException("Email already exists");
        }
    }

    private List<Role> resolveRoles(List<String> roleCodes) {
        return roleCodes.stream().distinct().map(code -> roleRepository.findByRoleCode(code).orElseThrow(() -> new RoleNotFoundException("Invalid role: " + code))).toList();
    }

    private UserDetails buildUser(SignupRequestDTO request, Country country) {
        log.info("SIGNUP REQUEST => EMAIL={} FIRSTNAME={} LASTNAME ={}", maskEmail(request.getEmail()), request.getFirstName(), request.getLastName());
        UserDetails user = new UserDetails();
        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        user.setPhone(request.getPhone().trim());
        user.setMobileCountry(country);
        user.setEmail(request.getEmail());
        user.setSignupSource(request.getSignupSource());
        user.setSignupMedium(request.getSignupMedium());
        user.setSignupCampaign(request.getSignupCampaign());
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

    private void assignRolesInKeycloak(String keycloakUserId, List<Role> roles) {
        for (Role role : roles) {
            String keycloakRoleName = KeycloakRoleMapper.toKeycloakRoleName(role.getRoleCode());
            keycloakService.addRealmRoleToUser(keycloakUserId, keycloakRoleName);
        }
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
            log.error("CRITICAL: failed to roll back Keycloak user {} after local signup failure. " + "Manual cleanup required — this email is likely stuck.", keycloakUserId, ex);
        }
    }

    private Map<String, Object> buildUserPayload(SignupRequestDTO request) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("username", request.getEmail());
        payload.put("email", request.getEmail());
        payload.put("firstName", request.getFirstName());
        payload.put("lastName", request.getLastName());
        payload.put("enabled", true);
        payload.put("emailVerified", false);
        // requiredActions intentionally NOT set to ["VERIFY_EMAIL"] right now —
        // that's what makes Keycloak hard-block direct-grant login for unverified
        // accounts, and AWS SES is still in sandbox mode (only delivers to
        // pre-verified addresses), so real users would get locked out with no
        // way to receive the verification email at all. The verification email
        // still gets sent (see signup() -> emailVerificationNotificationService)
        // so the emailVerified flag can catch up once SES production access is
        // confirmed — re-add "requiredActions" here once that's verified.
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