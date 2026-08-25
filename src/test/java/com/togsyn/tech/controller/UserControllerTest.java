package com.togsyn.tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.Skill;
import com.togsyn.tech.exception.InvalidRequestException;
import com.togsyn.tech.exception.ProfileNotFoundException;
import com.togsyn.tech.exception.RateLimitExceededException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.ContactUnlockRepository;
import com.togsyn.tech.repo.JobSeekerProfileRepository;
import com.togsyn.tech.service.RateLimitService;
import com.togsyn.tech.service.S3Service;
import com.togsyn.tech.service.UserService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtGrantedAuthoritiesConverterAdapter;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.web.servlet.function.RequestPredicates.contentType;

/**
 * NOTE: This class was rewritten to match the CURRENT UserController, which:
 *  - takes 5 constructor args (userService, s3Service, jobSeekerProfileRepository,
 *    rateLimitService, contactUnlockRepository)
 *  - enforces caller==resource-owner checks via @AuthenticationPrincipal Jwt on
 *    almost every endpoint
 *  - has several endpoints that did not exist in the old test file
 *    (getViewCost, deleteResume, uploadProfilePhoto, getProfileViewers, etc.)
 *
 * Requires spring-security-test on the test classpath for the jwt() request
 * post-processor, and AuthenticationPrincipalArgumentResolver registered on
 * the standalone MockMvc builder so @AuthenticationPrincipal resolves.
 */
@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock private UserService userService;
    @Mock private S3Service s3Service;
    @Mock private JobSeekerProfileRepository jobSeekerProfileRepository;
    @Mock private RateLimitService rateLimitService;
    @Mock private ContactUnlockRepository contactUnlockRepository;
    @Mock private Jwt mockJwt;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();



    @BeforeEach
    void setUp() {

        UserController controller =
                new UserController(
                        userService,
                        s3Service,
                        jobSeekerProfileRepository,
                        rateLimitService,
                        contactUnlockRepository);

        HandlerMethodArgumentResolver jwtResolver =
                new HandlerMethodArgumentResolver() {

                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().equals(Jwt.class);
                    }

                    @Override
                    public Object resolveArgument(
                            MethodParameter parameter,
                            ModelAndViewContainer mavContainer,
                            NativeWebRequest webRequest,
                            WebDataBinderFactory binderFactory) {

                        return mockJwt;
                    }
                };

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(
                        new PageableHandlerMethodArgumentResolver(),
                        jwtResolver)
                .build();
    }
    private void stubJwtSubject(String userId) {
        lenient().when(mockJwt.getSubject()).thenReturn(userId);
    }
    // ---------- saveUserProfile ----------

    @Test
    void saveUserProfile_ShouldReturnOk_WhenCallerOwnsProfile() throws Exception {

        stubJwtSubject("u1");

        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");

        doNothing().when(userService)
                .saveUserProfile(any(UserDetailsDTO.class));

        mockMvc.perform(post("/users/more-info")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Profile saved successfully"));
    }

    @Test
    void saveUserProfile_ShouldBlockIDOR_WhenCallerDoesNotOwnProfile() throws Exception {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("victim");

        Exception ex = assertThrows(Exception.class, () -> mockMvc.perform(post("/users/more-info")
                .with(jwt().jwt(j -> j.subject("attacker")))
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(dto))));

        assertThat(ex.getCause()).isInstanceOf(UnauthorizedAccessException.class);
        verify(userService, never()).saveUserProfile(any());
    }

    // ---------- getUserByUserId ----------
    @Test
    void getUserByUserId_ShouldReturnProfile_WhenCallerOwnsIt() throws Exception {

        stubJwtSubject("u1");

        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setFirstName("Jane");

        when(userService.getUserByUserId("u1")).thenReturn(dto);

        mockMvc.perform(get("/users/u1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Jane"));
    }


    @Test
    void getUserByUserId_ShouldReturn403_WhenCallerIsNotOwner() throws Exception {

        stubJwtSubject("someoneElse");

        mockMvc.perform(get("/users/u1"))
                .andExpect(status().isForbidden());

        verify(userService, never()).getUserByUserId(any());
    }

    // ---------- skills / roles ----------

    @Test
    void getAllSkills_ShouldReturnList() throws Exception {
        Skill skill = new Skill();
        skill.setSkillName("Java");
        when(userService.getAllSkills()).thenReturn(List.of(skill));

        mockMvc.perform(get("/users/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].skillName").value("Java"));
    }

    @Test
    void getAllRoles_ShouldReturnList() throws Exception {
        Role role = new Role();
        role.setRoleCode("STUDENT");
        when(userService.getAllRoles()).thenReturn(List.of(role));

        mockMvc.perform(get("/users/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].roleCode").value("STUDENT"));
    }

    // ---------- assignRoles ----------
    @Test
    void assignRoles_ShouldReturnOk_WhenOwnerAndUnderRateLimit() throws Exception {

        stubJwtSubject("u1");

        UserRoleRequest request = new UserRoleRequest();
        request.setUserId("u1");
        request.setRoles(List.of("TEACHER"));

        when(rateLimitService.tryConsumeRoleAssignment("u1"))
                .thenReturn(true);

        doNothing().when(userService)
                .updateUserRoles("u1", List.of("TEACHER"));

        mockMvc.perform(post("/users/assign-roles")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("Roles updated successfully"));
    }
    @Test
    void assignRoles_ShouldBlockIDOR_WhenCallerDoesNotOwnTarget() throws Exception {

        stubJwtSubject("attacker");

        UserRoleRequest request = new UserRoleRequest();
        request.setUserId("victim");
        request.setRoles(List.of("TEACHER"));

        Exception ex = assertThrows(Exception.class,
                () -> mockMvc.perform(post("/users/assign-roles")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request))));

        assertThat(ex.getCause())
                .isInstanceOf(UnauthorizedAccessException.class);

        verify(rateLimitService, never())
                .tryConsumeRoleAssignment(any());

        verify(userService, never())
                .updateUserRoles(any(), any());
    }

    @Test
    void assignRoles_ShouldThrowRateLimitExceeded_WhenTooManyAttempts() throws Exception {

        stubJwtSubject("u1");

        UserRoleRequest request = new UserRoleRequest();
        request.setUserId("u1");
        request.setRoles(List.of("TEACHER"));

        when(rateLimitService.tryConsumeRoleAssignment("u1"))
                .thenReturn(false);

        Exception ex = assertThrows(Exception.class,
                () -> mockMvc.perform(post("/users/assign-roles")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request))));

        assertThat(ex.getCause())
                .isInstanceOf(RateLimitExceededException.class);

        verify(userService, never())
                .updateUserRoles(any(), any());
    }
    // ---------- viewUserProfile / getViewCost ----------

    @Test
    void viewUserProfile_ShouldReturnOk_WhenCallerIsViewer() throws Exception {

        stubJwtSubject("v1");

        ProfileViewResponseDTO resp = new ProfileViewResponseDTO();

        when(userService.viewUserProfile("v1", "t1"))
                .thenReturn(resp);

        mockMvc.perform(get("/users/v1/view/t1"))
                .andExpect(status().isOk());
    }


    @Test
    void viewUserProfile_ShouldBlockIDOR_WhenCallerIsNotTheViewer() throws Exception {
        Exception ex = assertThrows(Exception.class, () -> mockMvc.perform(
                get("/users/v1/view/t1").with(jwt().jwt(j -> j.subject("someoneElse")))));

        assertThat(ex.getCause()).isInstanceOf(UnauthorizedAccessException.class);
        verify(userService, never()).viewUserProfile(any(), any());
    }

    @Test
    void getViewCost_ShouldReturnOk_WhenCallerIsViewer() throws Exception {

        stubJwtSubject("v1");

        ViewCostResponseDTO cost = new ViewCostResponseDTO();

        when(userService.getViewCost("v1", "t1"))
                .thenReturn(cost);

        mockMvc.perform(get("/users/v1/view-cost/t1"))
                .andExpect(status().isOk());
    }

    @Test
    void getViewCost_ShouldBlockIDOR_WhenCallerIsNotTheViewer() throws Exception {
        Exception ex = assertThrows(Exception.class, () -> mockMvc.perform(
                get("/users/v1/view-cost/t1").with(jwt().jwt(j -> j.subject("attacker")))));

        assertThat(ex.getCause()).isInstanceOf(UnauthorizedAccessException.class);
    }

    // ---------- viewsMade ----------

    @Test
    void getViewsMade_ShouldReturnCount() throws Exception {
        when(userService.getViewsMade("v1")).thenReturn(5L);

        mockMvc.perform(get("/users/v1/views-made"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewsMade").value(5));
    }

    // ---------- notifications ----------

    @Test
    void getNotifications_ShouldReturnOk_WhenCallerOwnsThem() throws Exception {

        stubJwtSubject("r1");

        NotificationDTO dto = new NotificationDTO();
        dto.setMessage("Hello");

        when(userService.getNotifications("r1"))
                .thenReturn(List.of(dto));

        mockMvc.perform(get("/users/notifications/r1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].message").value("Hello"));
    }

    @Test
    void getNotifications_ShouldBlockIDOR_WhenCallerIsNotReceiver() throws Exception {

        stubJwtSubject("attacker");

        Exception ex = assertThrows(Exception.class, () ->
                mockMvc.perform(
                        get("/users/notifications/r1")));

        assertThat(ex.getCause())
                .isInstanceOf(UnauthorizedAccessException.class);

        verify(userService, never()).getNotifications(any());
    }
    @Test
    void consumeNotification_ShouldReturnOk() throws Exception {

        stubJwtSubject("u1");

        doNothing().when(userService)
                .consumeNotification("u1", 1L);

        mockMvc.perform(put("/users/notifications/1/consume"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("Notification marked as read"));

        verify(userService).consumeNotification("u1", 1L);
    }


    @Test
    void getCreatedOnFilters_ShouldReturnStaticList() throws Exception {
        mockMvc.perform(get("/users/created-on-filters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    // ---------- dashboard ----------

    @Test
    void getOppositeUsers_ShouldReturnPage() throws Exception {

        stubJwtSubject("u1");

        when(userService.getOppositeUsers(
                eq("u1"),
                eq("role_teacher"),
                any(),
                anyMap()))
                .thenReturn(Page.empty(PageRequest.of(0, 10)));

        mockMvc.perform(get("/users/dashboard")
                        .param("role", "role_teacher")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk());
    }

    // ---------- job seeker profile ----------

    @Test
    void saveJobSeekerProfile_ShouldReturnOk_WhenSuccessful() throws Exception {

        stubJwtSubject("u1");

        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");

        doNothing().when(userService)
                .saveJobSeekerProfile(any(JobSeekerProfileDTO.class), eq("u1"));

        MockMultipartFile profilePart =
                new MockMultipartFile(
                        "profile",
                        "profile.json",
                        "application/json",
                        objectMapper.writeValueAsBytes(dto));

        mockMvc.perform(multipart("/users/job-seeker-profile")
                        .file(profilePart))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void saveJobSeekerProfile_ShouldReturn500_WhenServiceThrows() throws Exception {

        stubJwtSubject("u1");

        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");

        doThrow(new RuntimeException("User not found"))
                .when(userService)
                .saveJobSeekerProfile(any(JobSeekerProfileDTO.class), eq("u1"));

        MockMultipartFile profilePart =
                new MockMultipartFile(
                        "profile",
                        "profile.json",
                        "application/json",
                        objectMapper.writeValueAsBytes(dto));

        mockMvc.perform(multipart("/users/job-seeker-profile")
                        .file(profilePart))
                .andExpect(status().is5xxServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("User not found"));
    }

    @Test
    void getJobSeekerProfile_ShouldReturnProfile() throws Exception {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setHeadLine("Backend Dev");
        when(userService.getJobSeekerProfile("u1")).thenReturn(dto);

        mockMvc.perform(get("/users/job-seeker-profile/u1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headLine").value("Backend Dev"));
    }

    // ---------- resume ----------

    @Test
    void uploadResume_ShouldReturnS3Key() throws Exception {

        stubJwtSubject("u1");

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "resume.pdf",
                "application/pdf",
                "dummy".getBytes());

        when(s3Service.uploadResume(any(), eq("u1")))
                .thenReturn("resumes/u1/resume.pdf");

        mockMvc.perform(multipart("/users/upload-resume")
                        .file(file))
                .andExpect(status().isOk())
                .andExpect(content().string("resumes/u1/resume.pdf"));
    }

    @Test
    void getResume_ShouldReturnPresignedUrl_WhenCallerIsOwner() throws Exception {

        stubJwtSubject("u1");

        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setResumeS3Key("resumes/u1/resume.pdf");

        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1"))
                .thenReturn(Optional.of(profile));

        when(s3Service.generatePresignedUrl("resumes/u1/resume.pdf"))
                .thenReturn("https://signed-url");

        mockMvc.perform(get("/users/resume/u1"))
                .andExpect(status().isOk())
                .andExpect(content().string("https://signed-url"));
    }

    @Test
    void getResume_ShouldReturnPresignedUrl_WhenCallerHasUnlockedContact() throws Exception {

        stubJwtSubject("v1");

        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setResumeS3Key("resumes/target/resume.pdf");

        when(contactUnlockRepository
                .existsByUnlockedBy_UserIdAndTargetUser_UserId("v1", "target"))
                .thenReturn(true);

        when(jobSeekerProfileRepository
                .findByUserDetailsUserId("target"))
                .thenReturn(Optional.of(profile));

        when(s3Service.generatePresignedUrl("resumes/target/resume.pdf"))
                .thenReturn("https://signed-url");

        mockMvc.perform(get("/users/resume/target"))
                .andExpect(status().isOk())
                .andExpect(content().string("https://signed-url"));
    }

    @Test
    void getResume_ShouldBlock_WhenCallerHasNotUnlockedContact() throws Exception {

        stubJwtSubject("v1");

        when(contactUnlockRepository
                .existsByUnlockedBy_UserIdAndTargetUser_UserId("v1", "target"))
                .thenReturn(false);

        Exception ex = assertThrows(Exception.class,
                () -> mockMvc.perform(get("/users/resume/target")));

        assertThat(ex.getCause())
                .isInstanceOf(UnauthorizedAccessException.class);

        verify(jobSeekerProfileRepository, never())
                .findByUserDetailsUserId(any());
    }


    @Test
    void getResume_ShouldThrow_WhenProfileNotFound() throws Exception {

        stubJwtSubject("u1");

        when(jobSeekerProfileRepository
                .findByUserDetailsUserId("u1"))
                .thenReturn(Optional.empty());

        Exception ex = assertThrows(Exception.class,
                () -> mockMvc.perform(get("/users/resume/u1")));

        assertThat(ex.getCause())
                .isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void deleteResume_ShouldReturnOk() throws Exception {

        stubJwtSubject("u1");

        doNothing().when(userService)
                .deleteResume("u1");

        mockMvc.perform(delete("/users/resume"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(userService).deleteResume("u1");
    }

    // ---------- cities ----------

    @Test
    void searchCities_ShouldReturnResults() throws Exception {
        when(userService.searchCities("hyd"))
                .thenReturn(List.of(Map.of("id", 1L, "displayName", "Hyderabad, Telangana, India")));

        mockMvc.perform(get("/users/cities/search").param("keyword", "hyd"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].displayName").value("Hyderabad, Telangana, India"));
    }

    // ---------- delete account ----------

    @Test
    void deleteAccount_ShouldReturnOk_WhenCallerOwnsAccount() throws Exception {

        stubJwtSubject("u1");

        doNothing().when(userService)
                .deleteAccount("u1");

        mockMvc.perform(put("/users/delete-account/u1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("Account Deleted Successfully"));
    }

    @Test
    void deleteAccount_ShouldBlockIDOR_WhenCallerDoesNotOwnAccount() throws Exception {

        stubJwtSubject("attacker");

        Exception ex = assertThrows(Exception.class,
                () -> mockMvc.perform(
                        put("/users/delete-account/u1")));

        assertThat(ex.getCause())
                .isInstanceOf(UnauthorizedAccessException.class);

        verify(userService, never())
                .deleteAccount(any());
    }

    // ---------- profile photo ----------

    @Test
    void uploadProfilePhoto_ShouldReturnS3Key_WhenValid() throws Exception {

        stubJwtSubject("u1");

        MockMultipartFile file =
                new MockMultipartFile(
                        "file",
                        "photo.jpg",
                        "image/jpeg",
                        new byte[1024]);

        when(s3Service.uploadProfilePhoto(any(), eq("u1")))
                .thenReturn("profile-photos/u1/photo.jpg");

        mockMvc.perform(multipart("/users/upload-photo")
                        .file(file)
                        .param("userId", "u1"))
                .andExpect(status().isOk())
                .andExpect(content()
                        .string("profile-photos/u1/photo.jpg"));
    }

    @Test
    void uploadProfilePhoto_ShouldBlockIDOR_WhenCallerDoesNotOwnTarget() throws Exception {

        stubJwtSubject("attacker");

        MockMultipartFile file =
                new MockMultipartFile(
                        "file",
                        "photo.jpg",
                        "image/jpeg",
                        new byte[1024]);

        Exception ex = assertThrows(Exception.class,
                () -> mockMvc.perform(
                        multipart("/users/upload-photo")
                                .file(file)
                                .param("userId", "victim")));

        assertThat(ex.getCause())
                .isInstanceOf(UnauthorizedAccessException.class);

        verify(s3Service, never())
                .uploadProfilePhoto(any(), any());
    }

    @Test
    void uploadProfilePhoto_ShouldReject_WhenFileTooLarge() throws Exception {

        stubJwtSubject("u1");

        MockMultipartFile file =
                new MockMultipartFile(
                        "file",
                        "photo.jpg",
                        "image/jpeg",
                        new byte[21 * 1024]);

        Exception ex = assertThrows(Exception.class,
                () -> mockMvc.perform(
                        multipart("/users/upload-photo")
                                .file(file)
                                .param("userId", "u1")));

        assertThat(ex.getCause())
                .isInstanceOf(InvalidRequestException.class);
    }


    @Test
    void uploadProfilePhoto_ShouldReject_WhenContentTypeNotAllowed() throws Exception {

        stubJwtSubject("u1");

        MockMultipartFile file =
                new MockMultipartFile(
                        "file",
                        "photo.gif",
                        "image/gif",
                        new byte[1024]);

        Exception ex = assertThrows(Exception.class,
                () -> mockMvc.perform(
                        multipart("/users/upload-photo")
                                .file(file)
                                .param("userId", "u1")));

        assertThat(ex.getCause())
                .isInstanceOf(InvalidRequestException.class);
    }


    // ---------- profile viewers ----------

    @Test
    void getProfileViewers_ShouldReturnList() throws Exception {
        ProfileViewerDTO viewer = new ProfileViewerDTO();
        viewer.setUserId("v1");
        viewer.setName("Viewer One");
        when(userService.getProfileViewers("u1")).thenReturn(List.of(viewer));

        mockMvc.perform(get("/users/profile-viewers/u1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value("v1"))
                .andExpect(jsonPath("$[0].name").value("Viewer One"));
    }
}