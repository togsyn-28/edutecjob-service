package com.togsyn.tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.dto.JobSeekerProfileDTO;
import com.togsyn.tech.dto.NotificationDTO;
import com.togsyn.tech.dto.UserDetailsDTO;
import com.togsyn.tech.dto.UserRoleRequest;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.Skill;
import com.togsyn.tech.repo.JobSeekerProfileRepository;
import com.togsyn.tech.service.S3Service;
import com.togsyn.tech.service.UserService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private UserService userService;

    @Mock
    private S3Service s3Service;

    @Mock
    private JobSeekerProfileRepository jobSeekerProfileRepository;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        UserController controller = new UserController(userService, s3Service, jobSeekerProfileRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    void saveUserProfile_ShouldReturnOk() throws Exception {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        doNothing().when(userService).saveUserProfile(any(UserDetailsDTO.class));

        mockMvc.perform(post("/users/more-info")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Profile saved successfully"));
    }

    @Test
    void getUserByUserId_ShouldReturnUser() throws Exception {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setFirstName("Jane");
        when(userService.getUserByUserId("u1")).thenReturn(dto);

        mockMvc.perform(get("/users/u1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Jane"));
    }

    @Test
    void getAllSkills_ShouldReturnList() throws Exception {
        Skill skill = new Skill();
        skill.setSkillName("Java");
        when(userService.getAllSkills()).thenReturn(List.of(skill));

        mockMvc.perform(get("/users/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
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

    @Test
    void assignRoles_ShouldReturnOk() throws Exception {
        UserRoleRequest request = new UserRoleRequest();
        request.setUserId("u1");
        request.setRoles(List.of("TEACHER"));

        doNothing().when(userService).updateUserRoles("u1", List.of("TEACHER"));

        mockMvc.perform(post("/users/assign-roles")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(content().string("Roles updated successfully"));
    }

    @Test
    void viewUserProfile_ShouldReturnTargetProfile() throws Exception {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("t1");
        when(userService.viewUserProfile("v1", "t1")).thenReturn(dto);

        mockMvc.perform(get("/users/v1/view/t1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("t1"));
    }

    @Test
    void getViewsMade_ShouldReturnCount() throws Exception {
        when(userService.getViewsMade("v1")).thenReturn(5L);

        mockMvc.perform(get("/users/v1/views-made"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewsMade").value(5));
    }

    @Test
    void getNotifications_ShouldReturnList() throws Exception {
        NotificationDTO dto = new NotificationDTO();
        dto.setMessage("Hello");
        when(userService.getNotifications("r1")).thenReturn(List.of(dto));

        mockMvc.perform(get("/users/notifications/r1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].message").value("Hello"));
    }

    @Test
    void consumeNotification_ShouldReturnOk() throws Exception {
        doNothing().when(userService).consumeNotification(1L);

        mockMvc.perform(put("/users/notifications/1/consume"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void getCreatedOnFilters_ShouldReturnStaticList() throws Exception {
        mockMvc.perform(get("/users/created-on-filters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8));
    }

    @Test
    void getOppositeUsers_ShouldReturnPage() throws Exception {
        when(userService.getOppositeUsers(eq("role_teacher"), any(), anyMap()))
                .thenReturn(Page.empty(org.springframework.data.domain.PageRequest.of(0, 10)));

        mockMvc.perform(get("/users/dashboard")
                        .param("role", "role_teacher")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk());
    }

    @Test
    void saveJobSeekerProfile_ShouldReturnOk_WhenSuccessful() throws Exception {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");

        doNothing().when(userService).saveJobSeekerProfile(any(JobSeekerProfileDTO.class));

        MockMultipartFile profilePart = new MockMultipartFile(
                "profile", "profile.json", "application/json",
                objectMapper.writeValueAsBytes(dto));

        mockMvc.perform(multipart("/users/job-seeker-profile").file(profilePart))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Profile Saved Successfully"));
    }

    @Test
    void saveJobSeekerProfile_ShouldReturnServerError_WhenServiceThrows() throws Exception {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");

        doThrow(new RuntimeException("User not found"))
                .when(userService).saveJobSeekerProfile(any(JobSeekerProfileDTO.class));

        MockMultipartFile profilePart = new MockMultipartFile(
                "profile", "profile.json", "application/json",
                objectMapper.writeValueAsBytes(dto));

        mockMvc.perform(multipart("/users/job-seeker-profile").file(profilePart))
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

    @Test
    void uploadResume_ShouldReturnS3Key() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "dummy content".getBytes());

        when(s3Service.uploadResume(any(), eq("u1"))).thenReturn("resumes/u1/resume.pdf");

        mockMvc.perform(multipart("/users/upload-resume")
                        .file(file)
                        .param("userId", "u1"))
                .andExpect(status().isOk())
                .andExpect(content().string("resumes/u1/resume.pdf"));
    }

    @Test
    void getResume_ShouldReturnPresignedUrl() throws Exception {
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setResumeS3Key("resumes/u1/resume.pdf");

        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1"))
                .thenReturn(java.util.Optional.of(profile));
        when(s3Service.generatePresignedUrl("resumes/u1/resume.pdf"))
                .thenReturn("https://signed-url");

        mockMvc.perform(get("/users/resume/u1"))
                .andExpect(status().isOk())
                .andExpect(content().string("https://signed-url"));
    }

    @Test
    void getResume_ShouldThrow_WhenProfileNotFound() throws Exception {
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1"))
                .thenReturn(java.util.Optional.empty());

        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () ->
                mockMvc.perform(get("/users/resume/u1")));
    }

    @Test
    void searchCities_ShouldReturnResults() throws Exception {
        when(userService.searchCities("hyd"))
                .thenReturn(List.of(java.util.Map.of("id", 1L, "displayName", "Hyderabad, Telangana, India")));

        mockMvc.perform(get("/users/cities/search").param("keyword", "hyd"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].displayName").value("Hyderabad, Telangana, India"));
    }
}