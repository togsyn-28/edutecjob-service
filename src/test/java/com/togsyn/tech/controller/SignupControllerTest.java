package com.togsyn.tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.dto.ForgotPasswordRequest;
import com.togsyn.tech.dto.SignupRequestDTO;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.exception.UserAlreadyExistsException;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.service.AuthService;
import com.togsyn.tech.service.SignUpService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Standalone MockMvc test (no Spring context, no @ControllerAdvice wired) — consistent
 * with the existing style. ClientIpUtil.resolveClientIp() is a static utility, so we let
 * it run against MockMvc's real HttpServletRequest rather than mocking it; the IP value
 * itself isn't asserted on since resolution logic lives in ClientIpUtil, not the controller.
 */
@ExtendWith(MockitoExtension.class)
class SignupControllerTest {

    @Mock
    private AuthService authService;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private SignUpService signUpService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        SignupController controller =
                new SignupController(authService, roleRepository, signUpService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    // ---------- signup ----------

    @Test
    void signup_ShouldReturnOk_WhenRequestIsValid() throws Exception {
        SignupRequestDTO request = new SignupRequestDTO();
        request.setFirstName("Jane");
        request.setLastName("Doe");
        request.setEmail("jane.doe@example.com");
        request.setPassword("Str0ngP@ss");
        request.setPhone("9999999999");
        request.setMobileCountryId(1L);
        request.setRole(List.of("STUDENT"));

        doNothing().when(signUpService).signup(any(SignupRequestDTO.class));

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User registered successfully"));

        verify(signUpService, times(1)).signup(any(SignupRequestDTO.class));
    }

    @Test
    void signup_ShouldPropagateException_WhenServiceThrowsUserAlreadyExists() {
        SignupRequestDTO request = new SignupRequestDTO();
        request.setEmail("existing@example.com");

        doThrow(new UserAlreadyExistsException("Email already exists"))
                .when(signUpService).signup(any(SignupRequestDTO.class));

        // No @ControllerAdvice in this standalone setup, so the exception surfaces as a
        // servlet exception rather than a mapped HTTP status — this just confirms it
        // isn't silently swallowed.
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () ->
                mockMvc.perform(post("/api/auth/signup")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))));
    }

    // ---------- roles ----------

    @Test
    void getRoles_ShouldReturnListOfRoles() throws Exception {
        Role student = mock(Role.class);
        when(student.getRoleId()).thenReturn(1L);
        when(student.getRoleName()).thenReturn("Student");
        when(student.getRoleCode()).thenReturn("STUDENT");

        Role recruiter = mock(Role.class);
        when(recruiter.getRoleId()).thenReturn(2L);
        when(recruiter.getRoleName()).thenReturn("Recruiter");
        when(recruiter.getRoleCode()).thenReturn("RECRUITER");

        when(roleRepository.findAll()).thenReturn(List.of(student, recruiter));

        mockMvc.perform(get("/api/auth/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].roleCode").value("STUDENT"))
                .andExpect(jsonPath("$[1].roleCode").value("RECRUITER"));
    }

    @Test
    void getRoles_ShouldReturnEmptyList_WhenNoRolesExist() throws Exception {
        when(roleRepository.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/auth/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ---------- forgot password ----------

    @Test
    void forgotPassword_ShouldReturnGenericMessage_AndPassClientIpToService() throws Exception {
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("jane.doe@example.com");

        doNothing().when(authService).sendResetPasswordEmail(anyString(), anyString());

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("If an account exists for this email, a password reset link has been sent."));

        ArgumentCaptor<String> emailCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> ipCaptor = ArgumentCaptor.forClass(String.class);
        verify(authService, times(1)).sendResetPasswordEmail(emailCaptor.capture(), ipCaptor.capture());

        assertThat(emailCaptor.getValue()).isEqualTo("jane.doe@example.com");
        assertThat(ipCaptor.getValue()).isNotNull();
    }

    @Test
    void forgotPassword_ShouldReturnSameGenericMessage_WhenEmailDoesNotExist() throws Exception {
        // Anti-enumeration: AuthService is expected to swallow the "not found" case internally
        // and never throw, so the controller's response must be identical regardless.
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("unknown@example.com");

        doNothing().when(authService).sendResetPasswordEmail(anyString(), anyString());

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("If an account exists for this email, a password reset link has been sent."));
    }
}