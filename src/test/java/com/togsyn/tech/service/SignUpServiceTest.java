package com.togsyn.tech.service;

import com.togsyn.tech.dto.SignupRequestDTO;
import com.togsyn.tech.entity.Country;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.Wallet;
import com.togsyn.tech.exception.CountryNotFoundException;
import com.togsyn.tech.exception.KeycloakProvisioningException;
import com.togsyn.tech.exception.RoleNotFoundException;
import com.togsyn.tech.exception.UserAlreadyExistsException;
import com.togsyn.tech.repo.CountryRepository;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.repo.WalletRepository;
import com.togsyn.tech.utility.KeycloakUtility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * NOTE ON ASSUMPTION: Country is assumed to expose getCurrencyCode()/setCurrencyCode(String)
 * since SignUpService.signup() reads country.getCurrencyCode() when creating the wallet.
 * If the actual field name differs, adjust the two setter calls in setUp() only — nothing
 * else in this file depends on it.
 */
@ExtendWith(MockitoExtension.class)
class SignUpServiceTest {

    @Mock
    private UserDetailsRepository userDetailsRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private KeycloakUtility keycloakUtility;
    @Mock
    private CountryRepository countryRepository;
    @Mock
    private WalletRepository walletRepository;
    @Mock
    private RestTemplate restTemplate;
    @Mock
    private EmailVerificationNotificationService emailVerificationNotificationService;
    @Mock
    private KeycloakService keycloakService;
    @InjectMocks
    private SignUpService signUpService;
    private SignupRequestDTO request;
    private Country country;
    private Role role;
    private static final String KEYCLOAK_BASE_URL = "http://keycloak-host";
    private static final String REALM = "edutecjob-realm";
    private static final String KEYCLOAK_USER_ID = "abc-123-xyz";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(signUpService, "keycloakBaseUrl", KEYCLOAK_BASE_URL);
        ReflectionTestUtils.setField(signUpService, "targetRealm", REALM);
        request = new SignupRequestDTO();
        request.setFirstName("Jane");
        request.setLastName("Doe");
        request.setEmail("  Jane.Doe@Example.com  ");
        request.setPhone("9999999999");
        request.setPassword("Str0ngP@ss");
        request.setMobileCountryId(1L);
        request.setRole(List.of("STUDENT"));
        country = new Country();
        country.setId(1L);
        country.setCurrencyCode("INR");
        role = new Role();
        role.setRoleCode("STUDENT");
    }
    // ---------- helpers ----------

    private ResponseEntity<String> keycloakCreatedResponse(String locationHeader) {
        HttpHeaders headers = new HttpHeaders();
        if (locationHeader != null) {
            headers.set("Location", locationHeader);
        }
        return new ResponseEntity<>(headers, HttpStatus.CREATED);
    }

    private void mockHappyPathUpToKeycloak() {
        when(userDetailsRepository.findByEmail(anyString())).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(country));
        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.of(role));
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class))).thenReturn(keycloakCreatedResponse(KEYCLOAK_BASE_URL + "/admin/realms/" + REALM + "/users/" + KEYCLOAK_USER_ID));
    }
    // ---------- happy path ----------

    @Test
    void signup_ShouldRegisterUserAndCreateWallet_WhenRequestIsValid() {
        mockHappyPathUpToKeycloak();
        when(userDetailsRepository.save(any(UserDetails.class))).thenAnswer(invocation -> invocation.getArgument(0));
        signUpService.signup(request);
        ArgumentCaptor<UserDetails> userCaptor = ArgumentCaptor.forClass(UserDetails.class);
        verify(userDetailsRepository).save(userCaptor.capture());
        UserDetails saved = userCaptor.getValue();
        assertThat(saved.getUserId()).isEqualTo(KEYCLOAK_USER_ID);
        assertThat(saved.getEmail()).isEqualTo("jane.doe@example.com"); // trimmed + lowercased
        assertThat(saved.getAuthProvider()).isEqualTo("LOCAL");
        assertThat(saved.getEmailVerificationEnforced()).isFalse();
        assertThat(saved.getUserRoles()).hasSize(1);
        assertThat(saved.getUserRoles().get(0).getRole().getRoleCode()).isEqualTo("STUDENT");
        ArgumentCaptor<Wallet> walletCaptor = ArgumentCaptor.forClass(Wallet.class);
        verify(walletRepository).save(walletCaptor.capture());
        Wallet wallet = walletCaptor.getValue();
        assertThat(wallet.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(wallet.getCurrencyCode()).isEqualTo("INR");
        assertThat(wallet.getUserDetails()).isEqualTo(saved);
        verify(keycloakUtility, times(1)).getAdminToken();
        verify(restTemplate, never()).exchange(anyString(), eq(HttpMethod.DELETE), any(), eq(Void.class));
        verify(emailVerificationNotificationService).triggerAsync("jane.doe@example.com");
        // The role is pushed into Keycloak's own role-mappings (not just the
        // local DB) at signup time now -- "STUDENT" normalizes to "student"
        // via KeycloakRoleMapper (lowercased, legacy "role_" prefix stripped
        // if present).
        verify(keycloakService).addRealmRoleToUser(KEYCLOAK_USER_ID, "student");
    }

    @Test
    void signup_ShouldPersistUtmAttribution_WhenPresentOnRequest() {
        mockHappyPathUpToKeycloak();
        request.setSignupSource("instagram");
        request.setSignupMedium("social");
        request.setSignupCampaign("launch-2026");
        when(userDetailsRepository.save(any(UserDetails.class))).thenAnswer(invocation -> invocation.getArgument(0));
        signUpService.signup(request);
        ArgumentCaptor<UserDetails> userCaptor = ArgumentCaptor.forClass(UserDetails.class);
        verify(userDetailsRepository).save(userCaptor.capture());
        UserDetails saved = userCaptor.getValue();
        assertThat(saved.getSignupSource()).isEqualTo("instagram");
        assertThat(saved.getSignupMedium()).isEqualTo("social");
        assertThat(saved.getSignupCampaign()).isEqualTo("launch-2026");
    }

    @Test
    void signup_ShouldLeaveUtmAttributionNull_WhenAbsentFromRequest() {
        // A direct visit (no UTM parameters) must not synthesize values --
        // null stays null, distinguishable from an explicit "direct" tag.
        mockHappyPathUpToKeycloak();
        when(userDetailsRepository.save(any(UserDetails.class))).thenAnswer(invocation -> invocation.getArgument(0));
        signUpService.signup(request);
        ArgumentCaptor<UserDetails> userCaptor = ArgumentCaptor.forClass(UserDetails.class);
        verify(userDetailsRepository).save(userCaptor.capture());
        UserDetails saved = userCaptor.getValue();
        assertThat(saved.getSignupSource()).isNull();
        assertThat(saved.getSignupMedium()).isNull();
        assertThat(saved.getSignupCampaign()).isNull();
    }

    @Test
    void signup_ShouldDeduplicateRoles_WhenDuplicateRoleCodesProvided() {
        request.setRole(List.of("STUDENT", "STUDENT"));
        mockHappyPathUpToKeycloak();
        when(userDetailsRepository.save(any(UserDetails.class))).thenAnswer(invocation -> invocation.getArgument(0));
        signUpService.signup(request);
        verify(roleRepository, times(1)).findByRoleCode("STUDENT");
    }

    @Test
    void signup_ShouldSendCorrectPayload_ToKeycloak() {
        mockHappyPathUpToKeycloak();
        when(userDetailsRepository.save(any(UserDetails.class))).thenAnswer(invocation -> invocation.getArgument(0));
        signUpService.signup(request);
        ArgumentCaptor<HttpEntity<Map<String, Object>>> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).postForEntity(eq(KEYCLOAK_BASE_URL + "/admin/realms/" + REALM + "/users"), entityCaptor.capture(), eq(String.class));
        Map<String, Object> payload = entityCaptor.getValue().getBody();
        assertThat(payload.get("username")).isEqualTo("jane.doe@example.com");
        assertThat(payload.get("email")).isEqualTo("jane.doe@example.com");
        assertThat(payload.get("enabled")).isEqualTo(true);
        // New signups are flagged unverified, but requiredActions is
        // deliberately NOT set while AWS SES is in sandbox mode — see
        // SignUpService.buildUserPayload for why.
        assertThat(payload.get("emailVerified")).isEqualTo(false);
        assertThat(payload).doesNotContainKey("requiredActions");
        @SuppressWarnings("unchecked") List<Map<String, Object>> credentials = (List<Map<String, Object>>) payload.get("credentials");
        assertThat(credentials).hasSize(1);
        assertThat(credentials.get(0).get("type")).isEqualTo("password");
        assertThat(credentials.get(0).get("value")).isEqualTo("Str0ngP@ss");
        assertThat(credentials.get(0).get("temporary")).isEqualTo(false);
        assertThat(entityCaptor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer admin-token");
    }
    // ---------- pre-Keycloak validation failures (no external call, no compensation) ----------

    @Test
    void signup_ShouldThrowUserAlreadyExistsException_WhenEmailIsTaken() {
        when(userDetailsRepository.findByEmail("jane.doe@example.com")).thenReturn(new UserDetails());
        assertThrows(UserAlreadyExistsException.class, () -> signUpService.signup(request));
        verify(countryRepository, never()).findById(anyLong());
        verify(keycloakUtility, never()).getAdminToken();
        verify(userDetailsRepository, never()).save(any());
    }

    @Test
    void signup_ShouldThrowCountryNotFoundException_WhenCountryInvalid() {
        when(userDetailsRepository.findByEmail(anyString())).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(CountryNotFoundException.class, () -> signUpService.signup(request));
        verify(roleRepository, never()).findByRoleCode(anyString());
        verify(keycloakUtility, never()).getAdminToken();
    }

    @Test
    void signup_ShouldThrowRoleNotFoundException_WhenRoleInvalid_AndNeverCallKeycloak() {
        when(userDetailsRepository.findByEmail(anyString())).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(country));
        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.empty());
        assertThrows(RoleNotFoundException.class, () -> signUpService.signup(request));
        // Role resolution happens before the Keycloak call in the current implementation.
        verify(keycloakUtility, never()).getAdminToken();
        verify(restTemplate, never()).postForEntity(anyString(), any(), eq(String.class));
        verify(userDetailsRepository, never()).save(any());
    }
    // ---------- Keycloak call failures ----------

    @Test
    void signup_ShouldThrowKeycloakProvisioningException_WhenKeycloakCallThrows() {
        when(userDetailsRepository.findByEmail(anyString())).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(country));
        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.of(role));
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class))).thenThrow(new RestClientException("Keycloak down"));
        assertThrows(KeycloakProvisioningException.class, () -> signUpService.signup(request));
        verify(userDetailsRepository, never()).save(any());
        verify(walletRepository, never()).save(any());
    }

    @Test
    void signup_ShouldThrowKeycloakProvisioningException_WhenLocationHeaderMissing() {
        when(userDetailsRepository.findByEmail(anyString())).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(country));
        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.of(role));
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class))).thenReturn(keycloakCreatedResponse(null));
        assertThrows(KeycloakProvisioningException.class, () -> signUpService.signup(request));
        verify(userDetailsRepository, never()).save(any());
    }
    // ---------- Keycloak role-sync failures -> compensation ----------

    @Test
    void signup_ShouldCompensateKeycloakUser_AndThrowKeycloakProvisioningException_WhenRoleAssignmentFails() {
        mockHappyPathUpToKeycloak();
        doThrow(new RuntimeException("role not found in realm"))
                .when(keycloakService).addRealmRoleToUser(KEYCLOAK_USER_ID, "student");
        assertThrows(KeycloakProvisioningException.class, () -> signUpService.signup(request));
        verify(restTemplate).exchange(eq(KEYCLOAK_BASE_URL + "/admin/realms/" + REALM + "/users/" + KEYCLOAK_USER_ID), eq(HttpMethod.DELETE), any(HttpEntity.class), eq(Void.class));
        // Role-sync happens before any local persistence, same phase as
        // Keycloak user creation -- a failure here should never reach the DB.
        verify(userDetailsRepository, never()).save(any());
        verify(walletRepository, never()).save(any());
    }

    // ---------- post-Keycloak persistence failures -> compensation ----------

    @Test
    void signup_ShouldCompensateKeycloakUser_AndThrowUserAlreadyExists_OnDataIntegrityViolation() {
        mockHappyPathUpToKeycloak();
        when(userDetailsRepository.save(any(UserDetails.class))).thenThrow(new DataIntegrityViolationException("duplicate email"));
        assertThrows(UserAlreadyExistsException.class, () -> signUpService.signup(request));
        verify(restTemplate).exchange(eq(KEYCLOAK_BASE_URL + "/admin/realms/" + REALM + "/users/" + KEYCLOAK_USER_ID), eq(HttpMethod.DELETE), any(HttpEntity.class), eq(Void.class));
        verify(walletRepository, never()).save(any());
    }

    @Test
    void signup_ShouldCompensateKeycloakUser_AndThrowKeycloakProvisioningException_OnUnexpectedFailure() {
        mockHappyPathUpToKeycloak();
        when(userDetailsRepository.save(any(UserDetails.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(walletRepository.save(any(Wallet.class))).thenThrow(new RuntimeException("DB connection lost"));
        assertThrows(KeycloakProvisioningException.class, () -> signUpService.signup(request));
        verify(restTemplate).exchange(eq(KEYCLOAK_BASE_URL + "/admin/realms/" + REALM + "/users/" + KEYCLOAK_USER_ID), eq(HttpMethod.DELETE), any(HttpEntity.class), eq(Void.class));
    }

    @Test
    void signup_ShouldStillThrowOriginalException_WhenCompensationDeleteItselfFails() {
        mockHappyPathUpToKeycloak();
        when(userDetailsRepository.save(any(UserDetails.class))).thenThrow(new DataIntegrityViolationException("duplicate email"));
        when(restTemplate.exchange(anyString(), eq(HttpMethod.DELETE), any(HttpEntity.class), eq(Void.class))).thenThrow(new RestClientException("Keycloak unreachable during rollback"));
        // Compensation failure must be swallowed/logged, not surface instead of the original error.
        assertThrows(UserAlreadyExistsException.class, () -> signUpService.signup(request));
    }

    @Test
    void signup_ShouldNotAttemptCompensation_WhenKeycloakUserIdIsNull() {
        // Location header missing -> keycloakUserId is effectively not obtained via the happy path;
        // simulate downstream failure never reaching persistence, so no compensation call should occur.
        when(userDetailsRepository.findByEmail(anyString())).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(country));
        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.of(role));
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class))).thenReturn(keycloakCreatedResponse(null));
        assertThrows(KeycloakProvisioningException.class, () -> signUpService.signup(request));
        verify(restTemplate, never()).exchange(anyString(), eq(HttpMethod.DELETE), any(), eq(Void.class));
    }
    // ---------- provisionSocialUser ----------

    @Test
    void provisionSocialUser_ShouldCreateProfileAndWallet_WhenNoExistingRow() {
        when(userDetailsRepository.findByUserId("google-user-1")).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(country));
        when(userDetailsRepository.save(any(UserDetails.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserDetails result = signUpService.provisionSocialUser("google-user-1", "Jane.Doe@Example.com", "Jane", "Doe", "9999999999", 1L);

        assertThat(result.getUserId()).isEqualTo("google-user-1");
        assertThat(result.getEmail()).isEqualTo("jane.doe@example.com");
        assertThat(result.getAuthProvider()).isEqualTo("GOOGLE");
        // emailVerificationEnforced stays at its default (true) — Google
        // accounts are never subject to the grace-period sweep.
        assertThat(result.getEmailVerificationEnforced()).isTrue();
        ArgumentCaptor<Wallet> walletCaptor = ArgumentCaptor.forClass(Wallet.class);
        verify(walletRepository).save(walletCaptor.capture());
        assertThat(walletCaptor.getValue().getCurrencyCode()).isEqualTo("INR");
        assertThat(walletCaptor.getValue().getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(keycloakUtility, never()).getAdminToken();
    }

    @Test
    void provisionSocialUser_ShouldReturnExistingRow_WithoutCreatingWallet_WhenAlreadyProvisioned() {
        UserDetails existing = new UserDetails();
        existing.setUserId("google-user-1");
        when(userDetailsRepository.findByUserId("google-user-1")).thenReturn(existing);

        UserDetails result = signUpService.provisionSocialUser("google-user-1", "jane@example.com", "Jane", "Doe", "9999999999", 1L);

        assertThat(result).isSameAs(existing);
        verify(countryRepository, never()).findById(anyLong());
        verify(userDetailsRepository, never()).save(any());
        verify(walletRepository, never()).save(any());
    }

    @Test
    void provisionSocialUser_ShouldThrowCountryNotFoundException_WhenCountryInvalid() {
        when(userDetailsRepository.findByUserId("google-user-1")).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(CountryNotFoundException.class, () -> signUpService.provisionSocialUser("google-user-1", "jane@example.com", "Jane", "Doe", "9999999999", 1L));
        verify(userDetailsRepository, never()).save(any());
    }

    @Test
    void provisionSocialUser_ShouldThrowUserAlreadyExists_OnDataIntegrityViolation() {
        when(userDetailsRepository.findByUserId("google-user-1")).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(country));
        when(userDetailsRepository.save(any(UserDetails.class))).thenThrow(new DataIntegrityViolationException("duplicate email"));

        assertThrows(UserAlreadyExistsException.class, () -> signUpService.provisionSocialUser("google-user-1", "existing@example.com", "Jane", "Doe", "9999999999", 1L));
        verify(walletRepository, never()).save(any());
    }

    // ---------- private helper coverage ----------

    @Test
    void maskEmail_ShouldMaskNormalEmail() {
        String masked = ReflectionTestUtils.invokeMethod(signUpService, "maskEmail", "john@example.com");
        assertThat(masked).isEqualTo("j***n@example.com");
    }

    @Test
    void maskEmail_ShouldFullyMaskLocalPart_WhenTwoCharsOrFewer() {
        String masked = ReflectionTestUtils.invokeMethod(signUpService, "maskEmail", "jo@example.com");
        assertThat(masked).isEqualTo("**@example.com");
    }

    @Test
    void maskEmail_ShouldReturnPlaceholder_WhenEmailIsInvalidOrNull() {
        assertThat((String) ReflectionTestUtils.invokeMethod(signUpService, "maskEmail", (Object) null)).isEqualTo("***");
        assertThat((String) ReflectionTestUtils.invokeMethod(signUpService, "maskEmail", "not-an-email")).isEqualTo("***");
    }
}