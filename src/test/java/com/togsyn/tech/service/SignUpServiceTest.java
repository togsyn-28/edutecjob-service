package com.togsyn.tech.service;

import com.togsyn.tech.dto.SignupRequestDTO;
import com.togsyn.tech.entity.Country;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.UserAlreadyExistsException;
import com.togsyn.tech.repo.CountryRepository;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.utility.KeycloakUtility;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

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
    private RestTemplate restTemplate;

    @InjectMocks
    private SignUpService signUpService;

    private SignupRequestDTO request;
    private Country country;
    private Role role;

    @BeforeEach
    void setUp() {
        // @Value fields aren't populated by Mockito - set them manually
        ReflectionTestUtils.setField(signUpService, "keycloakBaseUrl", "http://keycloak-host");
        ReflectionTestUtils.setField(signUpService, "realm", "edutecjob-realm");

        request = new SignupRequestDTO();
        request.setFirstName("Jane");
        request.setLastName("Doe");
        request.setEmail("jane.doe@example.com");
        request.setPhone("9999999999");
        request.setPassword("Str0ngP@ss");
        request.setMobileCountryId(1L);
        request.setRole(List.of("STUDENT"));

        country = new Country();
        country.setId(1L);

        role = new Role();
        role.setRoleCode("STUDENT");
    }

    @Test
    void signup_ShouldRegisterUserSuccessfully_WhenRequestIsValid() {
        when(userDetailsRepository.findByEmail(request.getEmail())).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(country));
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");

        HttpHeaders headers = new HttpHeaders();
        headers.set("Location", "http://keycloak-host/admin/realms/edutecjob-realm/users/abc-123-xyz");
        ResponseEntity<String> keycloakResponse = new ResponseEntity<>(headers, org.springframework.http.HttpStatus.CREATED);

        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(keycloakResponse);
        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.of(role));
        when(userDetailsRepository.save(any(UserDetails.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        signUpService.signup(request);

        ArgumentCaptor<UserDetails> captor = ArgumentCaptor.forClass(UserDetails.class);
        verify(userDetailsRepository).save(captor.capture());

        UserDetails saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo("abc-123-xyz");
        assertThat(saved.getEmail()).isEqualTo("jane.doe@example.com");
        assertThat(saved.getUserRoles()).hasSize(1);
        assertThat(saved.getUserRoles().get(0).getRole().getRoleCode()).isEqualTo("STUDENT");
    }

    @Test
    void signup_ShouldThrowUserAlreadyExistsException_WhenEmailIsTaken() {
        when(userDetailsRepository.findByEmail(request.getEmail()))
                .thenReturn(new UserDetails());

        assertThrows(UserAlreadyExistsException.class, () -> signUpService.signup(request));

        verify(countryRepository, never()).findById(anyLong());
        verify(userDetailsRepository, never()).save(any());
    }

    @Test
    void signup_ShouldThrowException_WhenCountryNotFound() {
        when(userDetailsRepository.findByEmail(request.getEmail())).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class, () -> signUpService.signup(request));

        verify(keycloakUtility, never()).getAdminToken();
        verify(userDetailsRepository, never()).save(any());
    }

    @Test
    void signup_ShouldThrowRuntimeException_WhenKeycloakCallFails() {
        when(userDetailsRepository.findByEmail(request.getEmail())).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(country));
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenThrow(new RestClientException("Keycloak down"));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> signUpService.signup(request));

        assertThat(ex.getMessage()).isEqualTo("Failed to create user in Keycloak");
        verify(userDetailsRepository, never()).save(any());
    }

    @Test
    void signup_ShouldThrowException_WhenRoleNotFound() {
        when(userDetailsRepository.findByEmail(request.getEmail())).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(country));
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");

        HttpHeaders headers = new HttpHeaders();
        headers.set("Location", "http://keycloak-host/admin/realms/edutecjob-realm/users/abc-123-xyz");
        ResponseEntity<String> keycloakResponse = new ResponseEntity<>(headers, org.springframework.http.HttpStatus.CREATED);
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(keycloakResponse);

        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> signUpService.signup(request));

        assertThat(ex.getMessage()).contains("Role not found");
        verify(userDetailsRepository, never()).save(any());
    }

    @Test
    void signup_ShouldReturnNullUserId_WhenKeycloakLocationHeaderMissing() {
        when(userDetailsRepository.findByEmail(request.getEmail())).thenReturn(null);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(country));
        when(keycloakUtility.getAdminToken()).thenReturn("admin-token");

        ResponseEntity<String> keycloakResponse = new ResponseEntity<>(new HttpHeaders(), org.springframework.http.HttpStatus.CREATED);
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(keycloakResponse);
        when(roleRepository.findByRoleCode("STUDENT")).thenReturn(Optional.of(role));
        when(userDetailsRepository.save(any(UserDetails.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        signUpService.signup(request);

        ArgumentCaptor<UserDetails> captor = ArgumentCaptor.forClass(UserDetails.class);
        verify(userDetailsRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isNull();
    }
}
