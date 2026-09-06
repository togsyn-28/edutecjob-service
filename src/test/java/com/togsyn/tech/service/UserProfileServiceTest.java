package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.event.ProfileSkillsUpdatedEvent;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

    @Mock
    private TeacherProfileRepository teacherProfileRepository;
    @Mock
    private TeacherProfileSkillRepository teacherProfileSkillRepository;
    @Mock
    private StudentProfileRepository studentProfileRepository;
    @Mock
    private StudentProfileInterestRepository studentProfileInterestRepository;
    @Mock
    private JobSeekerProfileRepository jobSeekerProfileRepository;
    @Mock
    private RecruiterProfileRepository recruiterProfileRepository;
    @Mock
    private UserDetailsRepository userDetailsRepository;
    @Mock
    private SubSkillRepository subSkillRepository;
    @Mock
    private QualificationRepository qualificationRepository;
    @Mock
    private S3Service s3Service;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private KeycloakService keycloakService;
    private UserProfileService userProfileService;

    @BeforeEach
    void setUp() {
        userProfileService = new UserProfileService(teacherProfileRepository, teacherProfileSkillRepository, studentProfileRepository, studentProfileInterestRepository, jobSeekerProfileRepository, recruiterProfileRepository, userDetailsRepository, subSkillRepository, qualificationRepository, s3Service, eventPublisher, keycloakService);
        ReflectionTestUtils.setField(userProfileService, "teacherProfileRepository", teacherProfileRepository);
        ReflectionTestUtils.setField(userProfileService, "teacherProfileSkillRepository", teacherProfileSkillRepository);
        ReflectionTestUtils.setField(userProfileService, "studentProfileRepository", studentProfileRepository);
        ReflectionTestUtils.setField(userProfileService, "studentProfileInterestRepository", studentProfileInterestRepository);
        ReflectionTestUtils.setField(userProfileService, "jobSeekerProfileRepository", jobSeekerProfileRepository);
        ReflectionTestUtils.setField(userProfileService, "recruiterProfileRepository", recruiterProfileRepository);
        ReflectionTestUtils.setField(userProfileService, "userDetailsRepository", userDetailsRepository);
        ReflectionTestUtils.setField(userProfileService, "subSkillRepository", subSkillRepository);
        ReflectionTestUtils.setField(userProfileService, "qualificationRepository", qualificationRepository);
        ReflectionTestUtils.setField(userProfileService, "s3Service", s3Service);
        ReflectionTestUtils.setField(userProfileService, "eventPublisher", eventPublisher);
        ReflectionTestUtils.setField(userProfileService, "keycloakService", keycloakService);
    }

    private UserDetails buildUser(Long id, String userId) {
        UserDetails user = new UserDetails();
        user.setId(id);
        user.setUserId(userId);
        user.setEmail(userId + "@example.com");
        return user;
    }

    private AddressDTO buildAddressDto() {
        AddressDTO dto = new AddressDTO();
        dto.setAddressLine1("123 Main St");
        dto.setCountryCode("1");
        dto.setStateCode("2");
        dto.setCity("3");
        dto.setZipCode("500001");
        return dto;
    }

    private TeacherProfileDTO buildTeacherProfileDto() {
        TeacherProfileDTO dto = new TeacherProfileDTO();
        dto.setHeadline("Math Tutor");
        dto.setExperienceYears(5);
        dto.setBudget(BigDecimal.valueOf(1000));
        dto.setCurrency("INR");
        dto.setMode("ONLINE");
        dto.setQualification("MSc");
        dto.setGender("FEMALE");
        dto.setAboutMe("Experienced tutor");
        dto.setBudgetType("HOURLY");
        dto.setLanguagesKnown("English,Hindi");
        TeacherProfileSkillDTO skillDto = new TeacherProfileSkillDTO();
        skillDto.setSubSkillId(2L);
        skillDto.setYearsOfExperience(3);
        skillDto.setPrimarySkill(true);
        dto.setSkills(List.of(skillDto));
        return dto;
    }

    private StudentProfileDTO buildStudentProfileDto() {
        StudentProfileDTO dto = new StudentProfileDTO();
        dto.setQualification("BSc");
        dto.setMode("OFFLINE");
        dto.setAboutMe("Looking to learn");
        dto.setBudget(BigDecimal.valueOf(500));
        dto.setCurrency("INR");
        dto.setGender("MALE");
        dto.setBudgetType("MONTHLY");
        dto.setHeadLine("Eager Learner");
        StudentProfileInterestDTO interestDto = new StudentProfileInterestDTO();
        interestDto.setSubSkillId(3L);
        dto.setInterests(List.of(interestDto));
        return dto;
    }

    private RecruiterProfileDTO buildRecruiterProfileDto() {
        RecruiterProfileDTO dto = new RecruiterProfileDTO();
        dto.setCompanyName("Acme Corp");
        dto.setCompanyLogo("logos/acme.png");
        dto.setWebsite("https://acme.com");
        dto.setIndustry("IT");
        dto.setCompanySize("100-500");
        dto.setAboutCompany("We build things");
        dto.setHeadLine("Hiring now");
        return dto;
    }

    private JobSeekerProfileDTO buildJobSeekerProfileDtoForPrivateOverload() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setHeadLine("Backend Dev");
        dto.setCurrentLocation("Hyderabad");
        dto.setAboutMe("Looking for opportunities");
        dto.setResumeUrl("https://s3.example.com/resume.pdf");
        dto.setYearsOfExperience(4);
        dto.setSpecialization("Java");
        dto.setYearOfPassing(2020);
        JobSeekerSkillDTO skillDto = new JobSeekerSkillDTO();
        skillDto.setSkillId(1L);
        dto.setJobSeekerSkill(List.of(skillDto));
        return dto;
    }

    private SubSkill buildSubSkill(Long id, String name) {
        SubSkill s = new SubSkill();
        s.setId(id);
        s.setName(name);
        return s;
    }
    // ---------- saveJobSeekerProfile(dto, callerUserId) — the trusted-caller overload ----------

    @Test
    void saveJobSeekerProfile_WithCaller_ShouldThrow_WhenUserNotFound() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> userProfileService.saveJobSeekerProfile(dto, "u1"));
        verify(jobSeekerProfileRepository, never()).save(any());
    }

    @Test
    void saveJobSeekerProfile_WithCaller_ShouldIgnoreDtoUserId_AndUseCallerInstead() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("someone-else"); // must be ignored in favor of callerUserId
        dto.setHeadLine("Backend Dev");
        dto.setResumeS3Key("resumes/u1.pdf");
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        userProfileService.saveJobSeekerProfile(dto, "u1");
        ArgumentCaptor<JobSeekerProfile> captor = ArgumentCaptor.forClass(JobSeekerProfile.class);
        verify(jobSeekerProfileRepository).save(captor.capture());
        assertThat(captor.getValue().getUserDetails().getUserId()).isEqualTo("u1");
        assertThat(captor.getValue().getHeadLine()).isEqualTo("Backend Dev");
    }

    @Test
    void saveJobSeekerProfile_WithCaller_ShouldUpdatePhone_WhenChanged() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setPhone("9998887777");
        UserDetails user = buildUser(1L, "u1");
        user.setPhone("1112223333");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        userProfileService.saveJobSeekerProfile(dto, "u1");
        assertThat(user.getPhone()).isEqualTo("9998887777");
        verify(userDetailsRepository).save(user);
    }

    @Test
    void saveJobSeekerProfile_WithCaller_ShouldThrow_WhenSkillNotFound() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        JobSeekerSkillDTO skillDto = new JobSeekerSkillDTO();
        skillDto.setSkillId(99L);
        dto.setJobSeekerSkill(List.of(skillDto));
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        when(subSkillRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(SkillNotFoundException.class, () -> userProfileService.saveJobSeekerProfile(dto, "u1"));
    }

    @Test
    void saveJobSeekerProfile_WithCaller_ShouldPersistResumeOriginalName_WhenResumeUploaded() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setResumeS3Key("resumes/u1/generated-uuid.pdf");
        dto.setResumeOriginalName("My Resume.pdf");
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        userProfileService.saveJobSeekerProfile(dto, "u1");
        ArgumentCaptor<JobSeekerProfile> captor = ArgumentCaptor.forClass(JobSeekerProfile.class);
        verify(jobSeekerProfileRepository).save(captor.capture());
        assertThat(captor.getValue().getResumeOriginalName()).isEqualTo("My Resume.pdf");
    }
    // ---------- deleteResume ----------

    @Test
    void deleteResume_ShouldClearS3KeyAndTimestamp() {
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setResumeS3Key("resumes/u1.pdf");
        profile.setResumeOriginalName("My Resume.pdf");
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));
        userProfileService.deleteResume("u1");
        assertThat(profile.getResumeS3Key()).isNull();
        assertThat(profile.getResumeUpdatedAt()).isNull();
        assertThat(profile.getResumeOriginalName()).isNull();
        verify(jobSeekerProfileRepository).save(profile);
    }

    @Test
    void deleteResume_ShouldThrow_WhenProfileNotFound() {
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        assertThrows(ProfileNotFoundException.class, () -> userProfileService.deleteResume("u1"));
    }
    // ---------- deleteAccount ----------

    @Test
    void deleteAccount_ShouldThrow_WhenUserNotFound() {
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> userProfileService.deleteAccount("u1"));
    }

    @Test
    void deleteAccount_ShouldThrow_WhenAlreadyDeleted() {
        UserDetails user = buildUser(1L, "u1");
        user.setDeleted(true);
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        assertThrows(AccountDeletedException.class, () -> userProfileService.deleteAccount("u1"));
    }

    @Test
    void deleteAccount_ShouldMarkDeletedLocally_EvenIfKeycloakFails() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        doThrow(new RuntimeException("Keycloak unreachable")).when(keycloakService).deleteUserFromKeycloak("u1");
        userProfileService.deleteAccount("u1"); // should not throw — local state wins
        assertThat(user.getDeleted()).isTrue();
        assertThat(user.getActive()).isFalse();
        verify(userDetailsRepository).save(user);
    }

    // Regression: email has a DB-level unique constraint. Without freeing it
    // on delete, the original address is squatted forever and re-signup
    // with that same email throws UserAlreadyExistsException indefinitely,
    // even though the account is gone from both the app DB and Keycloak.
    @Test
    void deleteAccount_ShouldMutateEmail_SoItCanBeReusedOnResignup() {
        UserDetails user = buildUser(1L, "u1");
        String originalEmail = user.getEmail();
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        userProfileService.deleteAccount("u1");
        assertThat(user.getEmail()).isNotEqualTo(originalEmail);
        assertThat(user.getEmail()).contains(originalEmail).contains("u1");
    }
    // ================= saveUserProfile — full orchestration =================

    @Test
    void saveUserProfile_ShouldUpdateBasicInfoAndCreateNewAddress_WhenNoAddressExisted() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setPhone("9998887777");
        dto.setProfilePhoto("profile-photos/u1/photo.jpg");
        dto.setAddress(buildAddressDto());
        UserDetails user = buildUser(1L, "u1");
        // no existing address, no sub-profiles
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        userProfileService.saveUserProfile(dto);
        assertThat(user.getPhone()).isEqualTo("9998887777");
        assertThat(user.getProfilePhoto()).isEqualTo("profile-photos/u1/photo.jpg");
        assertThat(user.getActive()).isTrue();
        assertThat(user.getAddress()).isNotNull();
        assertThat(user.getAddress().getAddressLine1()).isEqualTo("123 Main St");
        assertThat(user.getAddress().getUserDetails()).isEqualTo(user);
        verify(userDetailsRepository).save(user);
        // No sub-profile DTOs were provided, so none of these should fire
        verifyNoInteractions(teacherProfileRepository, studentProfileRepository, recruiterProfileRepository);
    }

    @Test
    void saveUserProfile_ShouldDeletePreviousS3Photo_WhenReplacedWithNewOne() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setProfilePhoto("profile-photos/u1/new-uuid.jpg");
        UserDetails user = buildUser(1L, "u1");
        user.setProfilePhoto("profile-photos/u1/old-uuid.jpg");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        userProfileService.saveUserProfile(dto);
        verify(s3Service).deleteObject("profile-photos/u1/old-uuid.jpg");
    }

    @Test
    void saveUserProfile_ShouldNotDeleteAnything_WhenPhotoUnchanged() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setProfilePhoto("profile-photos/u1/same.jpg");
        UserDetails user = buildUser(1L, "u1");
        user.setProfilePhoto("profile-photos/u1/same.jpg");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        userProfileService.saveUserProfile(dto);
        verify(s3Service, never()).deleteObject(any());
    }

    @Test
    void saveUserProfile_ShouldNotDelete_WhenNoPreviousPhotoExisted() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setProfilePhoto("profile-photos/u1/first-photo.jpg");
        UserDetails user = buildUser(1L, "u1"); // no prior photo
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        userProfileService.saveUserProfile(dto);
        verify(s3Service, never()).deleteObject(any());
    }

    @Test
    void saveUserProfile_ShouldNotDelete_WhenPreviousPhotoIsNotAnS3ManagedKey() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setProfilePhoto("profile-photos/u1/new-uuid.jpg");
        UserDetails user = buildUser(1L, "u1");
        user.setProfilePhoto("https://external.example.com/old-avatar.jpg");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        userProfileService.saveUserProfile(dto);
        verify(s3Service, never()).deleteObject(any());
    }

    @Test
    void saveUserProfile_ShouldReuseExistingAddress_WhenAddressAlreadyPresent() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setAddress(buildAddressDto());
        UserDetails user = buildUser(1L, "u1");
        Address existingAddress = new Address();
        existingAddress.setUserDetails(user);
        user.setAddress(existingAddress);
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        userProfileService.saveUserProfile(dto);
        // Same instance reused, not replaced
        assertThat(user.getAddress()).isSameAs(existingAddress);
        assertThat(user.getAddress().getAddressLine1()).isEqualTo("123 Main St");
    }

    @Test
    void saveUserProfile_ShouldSkipAddress_WhenAddressDtoNull() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setAddress(null);
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        userProfileService.saveUserProfile(dto);
        assertThat(user.getAddress()).isNull();
    }

    @Test
    void saveUserProfile_ShouldSaveTeacherProfileAndSkills_AndPublishEvent_WhenTeacherProfileProvided() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setTeacherProfile(buildTeacherProfileDto());
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(teacherProfileRepository.findByUserDetails_UserId("u1")).thenReturn(Optional.empty());
        when(subSkillRepository.findById(2L)).thenReturn(Optional.of(buildSubSkill(2L, "Algebra")));
        userProfileService.saveUserProfile(dto);
        ArgumentCaptor<TeacherProfile> profileCaptor = ArgumentCaptor.forClass(TeacherProfile.class);
        verify(teacherProfileRepository).save(profileCaptor.capture());
        assertThat(profileCaptor.getValue().getHeadline()).isEqualTo("Math Tutor");
        assertThat(profileCaptor.getValue().getActive()).isTrue();
        verify(teacherProfileSkillRepository).deleteByTeacherProfileId(any());
        verify(teacherProfileSkillRepository).saveAll(anyList());
        ArgumentCaptor<ProfileSkillsUpdatedEvent> eventCaptor = ArgumentCaptor.forClass(ProfileSkillsUpdatedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getRole()).isEqualTo("TEACHER");
        assertThat(eventCaptor.getValue().getSubSkillIds()).containsExactly(2L);
    }

    @Test
    void saveUserProfile_ShouldSkipTeacherProfile_WhenNotProvided() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setTeacherProfile(null);
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        userProfileService.saveUserProfile(dto);
        verifyNoInteractions(teacherProfileRepository, teacherProfileSkillRepository);
    }

    @Test
    void saveUserProfile_ShouldSaveStudentProfileAndInterests_AndPublishEvent_WhenStudentProfileProvided() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setStudentProfile(buildStudentProfileDto());
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(studentProfileRepository.findByUserDetails_UserId("u1")).thenReturn(Optional.empty());
        when(subSkillRepository.findById(3L)).thenReturn(Optional.of(buildSubSkill(3L, "Physics")));
        userProfileService.saveUserProfile(dto);
        ArgumentCaptor<StudentProfile> profileCaptor = ArgumentCaptor.forClass(StudentProfile.class);
        verify(studentProfileRepository).save(profileCaptor.capture());
        assertThat(profileCaptor.getValue().getHeadLine()).isEqualTo("Eager Learner");
        verify(studentProfileInterestRepository).deleteByStudentProfileId(any());
        verify(studentProfileInterestRepository).saveAll(anyList());
        ArgumentCaptor<ProfileSkillsUpdatedEvent> eventCaptor = ArgumentCaptor.forClass(ProfileSkillsUpdatedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getRole()).isEqualTo("STUDENT");
        assertThat(eventCaptor.getValue().getSubSkillIds()).containsExactly(3L);
    }

    @Test
    void saveUserProfile_ShouldSaveRecruiterProfile_WhenRecruiterProfileProvided() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setRecruiterProfile(buildRecruiterProfileDto());
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(recruiterProfileRepository.findByUserDetails_Id(1L)).thenReturn(Optional.empty());
        userProfileService.saveUserProfile(dto);
        ArgumentCaptor<RecruiterProfile> captor = ArgumentCaptor.forClass(RecruiterProfile.class);
        verify(recruiterProfileRepository).save(captor.capture());
        assertThat(captor.getValue().getCompanyName()).isEqualTo("Acme Corp");
        assertThat(captor.getValue().getUserDetails()).isEqualTo(user);
    }

    @Test
    void saveUserProfile_ShouldSaveJobSeekerProfile_WithSkillsAndResumeUrl_WhenJobSeekerProfileProvided() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setJobSeekerProfile(buildJobSeekerProfileDtoForPrivateOverload());
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(jobSeekerProfileRepository.findByUserDetails_Id(1L)).thenReturn(Optional.empty());
        when(subSkillRepository.findById(1L)).thenReturn(Optional.of(buildSubSkill(1L, "Java")));
        userProfileService.saveUserProfile(dto);
        ArgumentCaptor<JobSeekerProfile> captor = ArgumentCaptor.forClass(JobSeekerProfile.class);
        verify(jobSeekerProfileRepository).save(captor.capture());
        JobSeekerProfile saved = captor.getValue();
        assertThat(saved.getHeadLine()).isEqualTo("Backend Dev");
        assertThat(saved.getResumeUrl()).isEqualTo("https://s3.example.com/resume.pdf");
        assertThat(saved.getJobSeekerSkill()).hasSize(1);
    }

    @Test
    void saveUserProfile_ShouldOrchestrateAllFourSubProfiles_WhenAllProvided() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setPhone("1112223333");
        dto.setTeacherProfile(buildTeacherProfileDto());
        dto.setStudentProfile(buildStudentProfileDto());
        dto.setRecruiterProfile(buildRecruiterProfileDto());
        dto.setJobSeekerProfile(buildJobSeekerProfileDtoForPrivateOverload());
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(teacherProfileRepository.findByUserDetails_UserId("u1")).thenReturn(Optional.empty());
        when(studentProfileRepository.findByUserDetails_UserId("u1")).thenReturn(Optional.empty());
        when(recruiterProfileRepository.findByUserDetails_Id(1L)).thenReturn(Optional.empty());
        when(jobSeekerProfileRepository.findByUserDetails_Id(1L)).thenReturn(Optional.empty());
        when(subSkillRepository.findById(2L)).thenReturn(Optional.of(buildSubSkill(2L, "Algebra")));
        when(subSkillRepository.findById(3L)).thenReturn(Optional.of(buildSubSkill(3L, "Physics")));
        when(subSkillRepository.findById(1L)).thenReturn(Optional.of(buildSubSkill(1L, "Java")));
        userProfileService.saveUserProfile(dto);
        verify(teacherProfileRepository).save(any(TeacherProfile.class));
        verify(studentProfileRepository).save(any(StudentProfile.class));
        verify(recruiterProfileRepository).save(any(RecruiterProfile.class));
        verify(jobSeekerProfileRepository).save(any(JobSeekerProfile.class));
        verify(eventPublisher, times(2)).publishEvent(any(ProfileSkillsUpdatedEvent.class));
        verify(userDetailsRepository).save(user);
    }
    // ================= saveJobSeekerProfile(dto) — legacy no-caller overload =================

    @Test
    void saveJobSeekerProfile_ShouldThrow_WhenUserNotFound() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);
        assertThrows(RuntimeException.class, () -> userProfileService.saveJobSeekerProfile(dto));
        verify(jobSeekerProfileRepository, never()).save(any());
    }

    @Test
    void saveJobSeekerProfile_ShouldCreateNewProfile() {
        UserDetails user = new UserDetails();
        user.setUserId("u1");
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");
        dto.setHeadLine("Java Developer");
        dto.setCurrentLocation("Hyderabad");
        dto.setResumeS3Key("resume.pdf");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        when(s3Service.generatePublicLink("resume.pdf")).thenReturn("public-url");
        userProfileService.saveJobSeekerProfile(dto);
        verify(jobSeekerProfileRepository).save(any(JobSeekerProfile.class));
    }

    @Test
    void saveJobSeekerProfile_ShouldThrow_WhenSkillNotFound() {
        UserDetails user = new UserDetails();
        user.setUserId("u1");
        JobSeekerSkillDTO skillDto = new JobSeekerSkillDTO();
        skillDto.setSkillId(999L);
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");
        dto.setJobSeekerSkill(List.of(skillDto));
        JobSeekerProfile profile = new JobSeekerProfile();
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));
        when(subSkillRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> userProfileService.saveJobSeekerProfile(dto));
    }

    @Test
    void saveJobSeekerProfile_ShouldSetQualification() {
        UserDetails user = new UserDetails();
        user.setUserId("u1");
        Qualification qualification = new Qualification();
        qualification.setId(1);
        JobSeekerProfile profile = new JobSeekerProfile();
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");
        dto.setQualificationId(1);
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));
        when(qualificationRepository.findById(1)).thenReturn(Optional.of(qualification));
        userProfileService.saveJobSeekerProfile(dto);
        verify(jobSeekerProfileRepository).save(profile);
    }
}
