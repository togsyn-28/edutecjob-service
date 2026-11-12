package com.togsyn.tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.dto.ForgotPasswordRequest;
import com.togsyn.tech.dto.SignupRequestDTO;
import com.togsyn.tech.dto.SocialProvisionRequestDTO;
import com.togsyn.tech.dto.UserDetailsDTO;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.UserAlreadyExistsException;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.service.AuthService;
import com.togsyn.tech.service.RateLimitService;
import com.togsyn.tech.service.SignUpService;
import com.togsyn.tech.service.UserQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class SignupControllerTest {

    private static final String CALLER_ID = "google-federated-user-1";

    @Mock
    private AuthService authService;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private SignUpService signUpService;
    @Mock
    private UserQueryService userQueryService;
    @Mock
    private RateLimitService rateLimitService;
    @Mock
    private Jwt mockJwt;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        SignupController controller = new SignupController(authService, roleRepository, signUpService, userQueryService, rateLimitService);
        HandlerMethodArgumentResolver jwtResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().equals(Jwt.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer, NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                return mockJwt;
            }
        };
        mockMvc = MockMvcBuilders.standaloneSetup(controller).setCustomArgumentResolvers(jwtResolver).build();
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
        when(rateLimitService.tryConsumeSignup(anyString(), anyString())).thenReturn(true);
        doNothing().when(signUpService).signup(any(SignupRequestDTO.class));
        mockMvc.perform(post("/api/auth/signup").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request))).andExpect(status().isOk()).andExpect(jsonPath("$.message").value("User registered successfully"));
        verify(signUpService, times(1)).signup(any(SignupRequestDTO.class));
    }

    @Test
    void signup_ShouldPropagateException_WhenServiceThrowsUserAlreadyExists() {
        SignupRequestDTO request = new SignupRequestDTO();
        request.setFirstName("Jane");
        request.setLastName("Doe");
        request.setEmail("existing@example.com");
        request.setPassword("Str0ngP@ss");
        request.setPhone("9999999999");
        request.setMobileCountryId(1L);
        request.setRole(List.of("STUDENT"));
        when(rateLimitService.tryConsumeSignup(anyString(), anyString())).thenReturn(true);
        doThrow(new UserAlreadyExistsException("Email already exists")).when(signUpService).signup(any(SignupRequestDTO.class));
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> mockMvc.perform(post("/api/auth/signup").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request))));
    }

    // ---------- signup rate limiting (Priority 3) ----------

    @Test
    void signup_ShouldBlockAndNeverCallService_WhenRateLimitExceeded() {
        SignupRequestDTO request = new SignupRequestDTO();
        request.setFirstName("Jane");
        request.setLastName("Doe");
        request.setEmail("jane.doe@example.com");
        request.setPassword("Str0ngP@ss");
        request.setPhone("9999999999");
        request.setMobileCountryId(1L);
        request.setRole(List.of("STUDENT"));
        when(rateLimitService.tryConsumeSignup(anyString(), anyString())).thenReturn(false);

        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> mockMvc.perform(post("/api/auth/signup").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request))));

        verify(signUpService, never()).signup(any(SignupRequestDTO.class));
    }

    @Test
    void signup_ShouldPassRequestEmailAndClientIp_ToRateLimiter() throws Exception {
        SignupRequestDTO request = new SignupRequestDTO();
        request.setFirstName("Jane");
        request.setLastName("Doe");
        request.setEmail("jane.doe@example.com");
        request.setPassword("Str0ngP@ss");
        request.setPhone("9999999999");
        request.setMobileCountryId(1L);
        request.setRole(List.of("STUDENT"));
        when(rateLimitService.tryConsumeSignup(anyString(), anyString())).thenReturn(true);
        doNothing().when(signUpService).signup(any(SignupRequestDTO.class));

        mockMvc.perform(post("/api/auth/signup").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request))).andExpect(status().isOk());

        ArgumentCaptor<String> emailCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> ipCaptor = ArgumentCaptor.forClass(String.class);
        verify(rateLimitService, times(1)).tryConsumeSignup(emailCaptor.capture(), ipCaptor.capture());
        assertThat(emailCaptor.getValue()).isEqualTo("jane.doe@example.com");
        assertThat(ipCaptor.getValue()).isNotNull();
    }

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
        mockMvc.perform(get("/api/auth/roles")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[0].roleCode").value("STUDENT")).andExpect(jsonPath("$[1].roleCode").value("RECRUITER"));
    }

    @Test
    void getRoles_ShouldReturnEmptyList_WhenNoRolesExist() throws Exception {
        when(roleRepository.findAll()).thenReturn(List.of());
        mockMvc.perform(get("/api/auth/roles")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void provisionSocialUser_ShouldCreateProfile_UsingClaimsFromJwt_NotRequestBody() throws Exception {
        when(mockJwt.getSubject()).thenReturn(CALLER_ID);
        when(mockJwt.getClaimAsString("email")).thenReturn("jane.doe@gmail.com");
        when(mockJwt.getClaimAsString("given_name")).thenReturn("Jane");
        when(mockJwt.getClaimAsString("family_name")).thenReturn("Doe");

        SocialProvisionRequestDTO request = new SocialProvisionRequestDTO();
        request.setPhone("9999999999");
        request.setMobileCountryId(1L);

        UserDetailsDTO responseDto = new UserDetailsDTO();
        responseDto.setUserId(CALLER_ID);
        when(userQueryService.getUserByUserId(CALLER_ID)).thenReturn(responseDto);

        mockMvc.perform(post("/api/auth/provision-social-user")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(CALLER_ID));

        verify(signUpService, times(1)).provisionSocialUser(CALLER_ID, "jane.doe@gmail.com", "Jane", "Doe", "9999999999", 1L);
    }

    @Test
    void forgotPassword_ShouldReturnGenericMessage_AndPassClientIpToService() throws Exception {
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("jane.doe@example.com");
        doNothing().when(authService).sendResetPasswordEmail(anyString(), anyString());
        mockMvc.perform(post("/api/auth/forgot-password").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request))).andExpect(status().isOk()).andExpect(jsonPath("$.message").value("If an account exists for this email, a password reset link has been sent."));
        ArgumentCaptor<String> emailCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> ipCaptor = ArgumentCaptor.forClass(String.class);
        verify(authService, times(1)).sendResetPasswordEmail(emailCaptor.capture(), ipCaptor.capture());
        assertThat(emailCaptor.getValue()).isEqualTo("jane.doe@example.com");
        assertThat(ipCaptor.getValue()).isNotNull();
    }

    @Test
    void forgotPassword_ShouldReturnSameGenericMessage_WhenEmailDoesNotExist() throws Exception {
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("unknown@example.com");
        doNothing().when(authService).sendResetPasswordEmail(anyString(), anyString());
        mockMvc.perform(post("/api/auth/forgot-password").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request))).andExpect(status().isOk()).andExpect(jsonPath("$.message").value("If an account exists for this email, a password reset link has been sent."));
    }

    @Test
    void resendVerificationEmail_ShouldReturnGenericMessage_AndPassClientIpToService() throws Exception {
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("jane.doe@example.com");
        doNothing().when(authService).resendVerificationEmail(anyString(), anyString());
        mockMvc.perform(post("/api/auth/resend-verification-email").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request))).andExpect(status().isOk()).andExpect(jsonPath("$.message").value("If an account exists for this email, a verification link has been sent."));
        ArgumentCaptor<String> emailCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> ipCaptor = ArgumentCaptor.forClass(String.class);
        verify(authService, times(1)).resendVerificationEmail(emailCaptor.capture(), ipCaptor.capture());
        assertThat(emailCaptor.getValue()).isEqualTo("jane.doe@example.com");
        assertThat(ipCaptor.getValue()).isNotNull();
    }

    @Test
    void resendVerificationEmail_ShouldReturnSameGenericMessage_WhenEmailDoesNotExist() throws Exception {
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("unknown@example.com");
        doNothing().when(authService).resendVerificationEmail(anyString(), anyString());
        mockMvc.perform(post("/api/auth/resend-verification-email").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request))).andExpect(status().isOk()).andExpect(jsonPath("$.message").value("If an account exists for this email, a verification link has been sent."));
    }
}