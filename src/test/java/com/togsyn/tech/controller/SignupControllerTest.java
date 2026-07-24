package com.togsyn.tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.dto.ForgotPasswordRequest;
import com.togsyn.tech.dto.SignupRequestDTO;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.exception.UserAlreadyExistsException;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.service.AuthService;
import com.togsyn.tech.service.SignUpService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * NOTE: This is a "standalone" MockMvc test (no Spring context load), which is
 * why it's fast and doesn't need @WebMvcTest / @MockBean. Because there's no
 * @ControllerAdvice wired here, tests around thrown exceptions are limited -
 * see the note on signup_ShouldPropagateException below. Adding a global
 * @ControllerAdvice is recommended so exceptions map to proper HTTP status codes.
 */
@ExtendWith(MockitoExtension.class)
class SignupControllerTest {

    @Mock
    private UserDetailsRepository userDetailsRepository;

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
                new SignupController(userDetailsRepository, authService, roleRepository, signUpService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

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

        // Without a @ControllerAdvice, MockMvc wraps the thrown exception -
        // this confirms the service exception isn't silently swallowed.
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () ->
                mockMvc.perform(post("/api/auth/signup")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))));
    }

    @Test
    void getRoles_ShouldReturnListOfRoles() throws Exception {
        Role student = new Role();
        student.setRoleCode("STUDENT");

        Role recruiter = new Role();
        recruiter.setRoleCode("RECRUITER");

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

    @Test
    void forgotPassword_ShouldReturnOk_WhenEmailIsValid() throws Exception {
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("jane.doe@example.com");

        doNothing().when(authService).sendResetPasswordEmail(anyString());

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password reset email sent"));

        verify(authService, times(1)).sendResetPasswordEmail("jane.doe@example.com");
    }
}