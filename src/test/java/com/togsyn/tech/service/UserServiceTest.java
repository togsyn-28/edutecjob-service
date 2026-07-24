package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.InsufficientBalanceException;
import com.togsyn.tech.exception.NotificationNotFoundException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.exception.WalletNotFoundException;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.utility.JobSeekerProfileMapper;
import com.togsyn.tech.utility.KeycloakUtility;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private TeacherProfileRepository teacherProfileRepository;
    @Mock private TeacherProfileSkillRepository teacherProfileSkillRepository;
    @Mock private StudentProfileRepository studentProfileRepository;
    @Mock private JobSeekerProfileRepository jobSeekerProfileRepository;
    @Mock private JobSeekerSkillRepository jobSeekerSkillRepository;
    @Mock private RecruiterProfileRepository recruiterProfileRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private ModelMapper modelMapper;
    @Mock private UserDetailsRepository userDetailsRepository;
    @Mock private WalletService walletService;
    @Mock private WalletRepository walletRepository;
    @Mock private WalletTransactionRepository walletTransactionRepository;
    @Mock private SkillRepository skillRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private SubSkillRepository subSkillRepository;
    @Mock private KeycloakUtility keycloakUtility;
    @Mock private KeycloakService keycloakService;
    @Mock private ViewCountRepository viewCountRepository;
    @Mock private NotificationRepository userNotificationRepository;
    @Mock private CountryRepository countryRepository;
    @Mock private StudentProfileInterestRepository studentProfileInterestRepository;
    @Mock private S3Service s3Service;
    @Mock private QualificationRepository qualificationRepository;
    @Mock private CityRepository cityRepository;
    @Mock private JobSeekerProfileMapper jobSeekerProfileMapper;

    private com.togsyn.tech.service.UserService userService;

    @BeforeEach
    void setUp() {
        userService = new com.togsyn.tech.service.UserService();
        setField("teacherProfileRepository", teacherProfileRepository);
        setField("teacherProfileSkillRepository", teacherProfileSkillRepository);
        setField("studentProfileRepository", studentProfileRepository);
        setField("jobSeekerProfileRepository", jobSeekerProfileRepository);
        setField("jobSeekerSkillRepository", jobSeekerSkillRepository);
        setField("recruiterProfileRepository", recruiterProfileRepository);
        setField("userRoleRepository", userRoleRepository);
        setField("modelMapper", modelMapper);
        setField("userDetailsRepository", userDetailsRepository);
        setField("walletService", walletService);
        setField("walletRepository", walletRepository);
        setField("walletTransactionRepository", walletTransactionRepository);
        setField("skillRepository", skillRepository);
        setField("roleRepository", roleRepository);
        setField("subSkillRepository", subSkillRepository);
        setField("keycloakUtility", keycloakUtility);
        setField("keycloakService", keycloakService);
        setField("viewCountRepository", viewCountRepository);
        setField("userNotificationRepository", userNotificationRepository);
        setField("countryRepository", countryRepository);
        setField("studentProfileInterestRepository", studentProfileInterestRepository);
        setField("s3Service", s3Service);
        setField("qualificationRepository", qualificationRepository);
        setField("cityRepository", cityRepository);
        setField("jobSeekerProfileMapper", jobSeekerProfileMapper);
    }

    private void setField(String name, Object value) {
        org.springframework.test.util.ReflectionTestUtils.setField(userService, name, value);
    }

    private UserDetails buildUser(Long id, String userId) {
        UserDetails user = new UserDetails();
        user.setId(id);
        user.setUserId(userId);
        user.setEmail(userId + "@example.com");
        return user;
    }

    // ---------- saveJobSeekerProfile(dto) ----------

    @Test
    void saveJobSeekerProfile_ShouldThrow_WhenUserNotFound() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);

        assertThrows(RuntimeException.class, () -> userService.saveJobSeekerProfile(dto));
        verify(jobSeekerProfileRepository, never()).save(any());
    }

    @Test
    void saveJobSeekerProfile_ShouldSaveSuccessfully_WithSkillsAndQualification() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");
        dto.setHeadLine("Backend Dev");
        dto.setResumeS3Key("resumes/u1.pdf");
        dto.setQualificationId(5);

        JobSeekerSkillDTO skillDto = new JobSeekerSkillDTO();
        skillDto.setSkillId(9L);
        dto.setJobSeekerSkill(List.of(skillDto));

        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        when(s3Service.generatePublicLink("resumes/u1.pdf")).thenReturn("https://cdn/resumes/u1.pdf");

        SubSkill subSkill = new SubSkill();
        subSkill.setId(9L);
        when(subSkillRepository.findById(9L)).thenReturn(Optional.of(subSkill));

        Qualification qualification = new Qualification();
        qualification.setId(5);
        when(qualificationRepository.findById(5)).thenReturn(Optional.of(qualification));

        userService.saveJobSeekerProfile(dto);

        ArgumentCaptor<JobSeekerProfile> captor = ArgumentCaptor.forClass(JobSeekerProfile.class);
        verify(jobSeekerProfileRepository).save(captor.capture());

        JobSeekerProfile saved = captor.getValue();
        assertThat(saved.getHeadLine()).isEqualTo("Backend Dev");
        assertThat(saved.getResumeUrl()).isEqualTo("https://cdn/resumes/u1.pdf");
        assertThat(saved.getJobSeekerSkill()).hasSize(1);
        assertThat(saved.getQualification().getId()).isEqualTo(5);
    }

    @Test
    void saveJobSeekerProfile_ShouldThrow_WhenSkillNotFound() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");
        JobSeekerSkillDTO skillDto = new JobSeekerSkillDTO();
        skillDto.setSkillId(99L);
        dto.setJobSeekerSkill(List.of(skillDto));

        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        when(s3Service.generatePublicLink(any())).thenReturn(null);
        when(subSkillRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> userService.saveJobSeekerProfile(dto));
    }

    @Test
    void saveJobSeekerProfile_ShouldThrow_WhenQualificationNotFound() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");
        dto.setQualificationId(77);

        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        when(s3Service.generatePublicLink(any())).thenReturn(null);
        when(qualificationRepository.findById(77)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> userService.saveJobSeekerProfile(dto));
    }

    // ---------- getJobSeekerProfile ----------

    @Test
    void getJobSeekerProfile_ShouldReturnDto_WhenFound() {
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(1L);
        profile.setHeadLine("Java Dev");

        SubSkill subSkill = new SubSkill();
        subSkill.setId(3L);
        subSkill.setName("Spring Boot");
        JobSeekerSkill skill = new JobSeekerSkill();
        skill.setSubSkill(subSkill);
        profile.setJobSeekerSkill(new ArrayList<>(List.of(skill)));

        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));

        JobSeekerProfileDTO result = userService.getJobSeekerProfile("u1");

        assertThat(result).isNotNull();
        assertThat(result.getHeadLine()).isEqualTo("Java Dev");
        assertThat(result.getJobSeekerSkill()).hasSize(1);
        assertThat(result.getJobSeekerSkill().get(0).getSkillName()).isEqualTo("Spring Boot");
    }

    @Test
    void getJobSeekerProfile_ShouldReturnNull_WhenNotFound() {
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        assertThat(userService.getJobSeekerProfile("u1")).isNull();
    }

    // ---------- updateUserRoles ----------

    @Test
    void updateUserRoles_ShouldThrow_WhenUserNotFound() {
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);
        assertThrows(RuntimeException.class, () -> userService.updateUserRoles("u1", List.of("TEACHER")));
    }

    @Test
    void updateUserRoles_ShouldThrow_WhenRoleNotFound() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("UNKNOWN")).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> userService.updateUserRoles("u1", List.of("UNKNOWN")));
    }

    @Test
    void updateUserRoles_ShouldSaveSuccessfully() {
        UserDetails user = buildUser(1L, "u1");
        Role role = new Role();
        role.setRoleCode("TEACHER");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("TEACHER")).thenReturn(Optional.of(role));
        when(userDetailsRepository.findByEmail(anyString())).thenReturn(user);

        userService.updateUserRoles("u1", List.of("TEACHER"));

        verify(userDetailsRepository).save(user);
        assertThat(user.getUserRoles()).hasSize(1);
    }

    @Test
    void updateUserRoles_ShouldDoNothing_WhenRolesEmpty() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);

        userService.updateUserRoles("u1", List.of());

        assertThat(user.getUserRoles()).isEmpty();
        verify(userDetailsRepository).save(user);
    }

    // ---------- getAllSkills / getAllRoles ----------

    @Test
    void getAllSkills_ShouldReturnList() {
        when(skillRepository.findAll()).thenReturn(List.of(new Skill(), new Skill()));
        assertThat(userService.getAllSkills()).hasSize(2);
    }

    @Test
    void getAllRoles_ShouldReturnList() {
        when(roleRepository.findAll()).thenReturn(List.of(new Role()));
        assertThat(userService.getAllRoles()).hasSize(1);
    }

    // ---------- getUserByUserId ----------

    @Test
    void getUserByUserId_ShouldThrow_WhenNotFound() {
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> userService.getUserByUserId("u1"));
    }

    @Test
    void getUserByUserId_ShouldReturnMappedDto_WithTeacherAndStudentProfiles() {
        UserDetails user = buildUser(1L, "u1");

        Country country = new Country();
        country.setDialCode("+91");
        country.setCountryName("India");
        user.setMobileCountry(country);

        TeacherProfile teacherProfile = new TeacherProfile();
        teacherProfile.setId(10L);
        user.setTeacherProfile(teacherProfile);

        StudentProfile studentProfile = new StudentProfile();
        studentProfile.setId(20L);
        user.setStudentProfile(studentProfile);

        UserRole userRole = new UserRole();
        Role role = new Role();
        role.setRoleCode("TEACHER");
        userRole.setRole(role);
        user.getUserRoles().add(userRole);

        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);

        UserDetailsDTO dtoStub = new UserDetailsDTO();
        TeacherProfileDTO teacherProfileDTO = new TeacherProfileDTO();
        teacherProfileDTO.setId(10L);
        dtoStub.setTeacherProfile(teacherProfileDTO);

        StudentProfileDTO studentProfileDTO = new StudentProfileDTO();
        studentProfileDTO.setId(20L);
        dtoStub.setStudentProfile(studentProfileDTO);

        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(dtoStub);

        Skill skill = new Skill();
        skill.setSkillName("Programming");
        SubSkill subSkill = new SubSkill();
        subSkill.setId(1L);
        subSkill.setName("Java");
        subSkill.setSkill(skill);

        TeacherProfileSkill tSkill = new TeacherProfileSkill();
        tSkill.setSubSkill(subSkill);
        when(teacherProfileSkillRepository.findByTeacherProfile_Id(10L)).thenReturn(List.of(tSkill));

        StudentProfileInterest interest = new StudentProfileInterest();
        interest.setSubSkill(subSkill);
        when(studentProfileInterestRepository.findByStudentProfile_Id(20L)).thenReturn(List.of(interest));

        when(viewCountRepository.countByViewed(user)).thenReturn(5L);
        when(viewCountRepository.countByViewer(user)).thenReturn(3L);

        UserDetailsDTO result = userService.getUserByUserId("u1");

        assertThat(result.getRoles()).containsExactly("TEACHER");
        assertThat(result.getViewsReceived()).isEqualTo(5L);
        assertThat(result.getViewsMade()).isEqualTo(3L);
        assertThat(result.getDialCode()).isEqualTo("+91");
        assertThat(result.getCountryName()).isEqualTo("India");
        assertThat(result.getTeacherProfile().getSkills()).hasSize(1);
        assertThat(result.getStudentProfile().getInterests()).hasSize(1);
    }

    // ---------- getViewsMade ----------

    @Test
    void getViewsMade_ShouldThrow_WhenViewerNotFound() {
        when(userDetailsRepository.findByUserId("v1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> userService.getViewsMade("v1"));
    }

    @Test
    void getViewsMade_ShouldReturnCount() {
        UserDetails viewer = buildUser(1L, "v1");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(viewCountRepository.countByViewer(viewer)).thenReturn(7L);

        assertThat(userService.getViewsMade("v1")).isEqualTo(7L);
    }

    // ---------- consumeNotification ----------

    @Test
    void consumeNotification_ShouldThrow_WhenNotFound() {
        when(userNotificationRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(NotificationNotFoundException.class, () -> userService.consumeNotification(1L));
    }

    @Test
    void consumeNotification_ShouldMarkConsumed() {
        UserNotification notification = new UserNotification();
        notification.setFlag("N");
        when(userNotificationRepository.findById(1L)).thenReturn(Optional.of(notification));

        userService.consumeNotification(1L);

        assertThat(notification.getFlag()).isEqualTo("Y");
        verify(userNotificationRepository).save(notification);
    }

    // ---------- getNotifications ----------

    @Test
    void getNotifications_ShouldReturnEmptyList_WhenNoneFound() {
        when(userNotificationRepository.findByReceiver_UserIdAndFlag("r1", "N")).thenReturn(List.of());
        assertThat(userService.getNotifications("r1")).isEmpty();
    }

    @Test
    void getNotifications_ShouldMapTargetUserDetails() {
        UserDetails targetUser = buildUser(2L, "target1");
        targetUser.setProfilePhoto("photo.png");
        Role role = new Role();
        role.setRoleName("RECRUITER");
        UserRole userRole = new UserRole();
        userRole.setRole(role);
        targetUser.getUserRoles().add(userRole);

        UserNotification notification = new UserNotification();
        notification.setId(100L);
        notification.setMessage("Hello");
        notification.setFlag("N");
        notification.setTargetUser(targetUser);

        when(userNotificationRepository.findByReceiver_UserIdAndFlag("r1", "N"))
                .thenReturn(List.of(notification));

        List<NotificationDTO> result = userService.getNotifications("r1");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTargetUserId()).isEqualTo("target1");
        assertThat(result.get(0).getProfilePhoto()).isEqualTo("photo.png");
        assertThat(result.get(0).getRole()).containsExactly("RECRUITER");
    }

    // ---------- searchCities ----------

    @Test
    void searchCities_ShouldReturnFormattedResults() {
        Country country = new Country();
        country.setCountryName("India");
        State state = new State();
        state.setStateName("Telangana");
        state.setCountry(country);
        City city = new City();
        city.setId(1L);
        city.setCityName("Hyderabad");
        city.setState(state);

        when(cityRepository.findTop20ByCityNameContainingIgnoreCase("hyd")).thenReturn(List.of(city));

        List<Map<String, Object>> result = userService.searchCities("hyd");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("displayName")).isEqualTo("Hyderabad, Telangana, India");
    }

    // ---------- getOppositeUsers ----------

    @Test
    void getOppositeUsers_ShouldThrow_WhenRoleUnsupported() {
        assertThrows(RuntimeException.class, () ->
                userService.getOppositeUsers("role_admin", PageRequest.of(0, 10), Map.of()));
    }

    @SuppressWarnings("unchecked")
    @Test
    void getOppositeUsers_ShouldBuildSpecification_ForTeacherLookingForStudents() {
        Pageable pageable = PageRequest.of(0, 10);
        Map<String, String> filters = new HashMap<>();
        filters.put("active", "true");
        filters.put("country", "IN");
        filters.put("state", "TG");
        filters.put("city", "Hyderabad");
        filters.put("createdOn", "TODAY");

        when(userDetailsRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(Page.empty());

        userService.getOppositeUsers("role_teacher", pageable, filters);

        ArgumentCaptor<Specification<UserDetails>> captor = ArgumentCaptor.forClass(Specification.class);
        verify(userDetailsRepository).findAll(captor.capture(), eq(pageable));

        Root<UserDetails> root = mock(Root.class, RETURNS_DEEP_STUBS);
        CriteriaQuery<?> query = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);

        Predicate predicate = captor.getValue().toPredicate(root, query, cb);
        assertThat(predicate).isNotNull();
    }

    @SuppressWarnings("unchecked")
    @Test
    void getOppositeUsers_ShouldHandleAllCreatedOnBranches_ForStudentLookingForTeachers() {
        Pageable pageable = PageRequest.of(0, 5);
        when(userDetailsRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(Page.empty());

        Root<UserDetails> root = mock(Root.class, RETURNS_DEEP_STUBS);
        CriteriaQuery<?> query = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);

        List<String> createdOnCodes = List.of(
                "TODAY", "YESTERDAY", "LAST_7_DAYS", "LAST_30_DAYS",
                "LAST_3_MONTHS", "LAST_6_MONTHS", "LAST_1_YEAR"
        );

        for (String code : createdOnCodes) {
            Map<String, String> filters = new HashMap<>();
            filters.put("createdOn", code);

            userService.getOppositeUsers("role_student", pageable, filters);

            ArgumentCaptor<Specification<UserDetails>> captor = ArgumentCaptor.forClass(Specification.class);
            verify(userDetailsRepository, atLeastOnce()).findAll(captor.capture(), eq(pageable));

            Predicate predicate = captor.getValue().toPredicate(root, query, cb);
            assertThat(predicate).isNotNull();
        }

        // CUSTOM branch with explicit date range
        Map<String, String> customFilters = new HashMap<>();
        customFilters.put("createdOn", "CUSTOM");
        customFilters.put("startDate", "2026-01-01");
        customFilters.put("endDate", "2026-01-31");

        userService.getOppositeUsers("role_student", pageable, customFilters);

        ArgumentCaptor<Specification<UserDetails>> captor = ArgumentCaptor.forClass(Specification.class);
        verify(userDetailsRepository, atLeastOnce()).findAll(captor.capture(), eq(pageable));
        Predicate customPredicate = captor.getValue().toPredicate(root, query, cb);
        assertThat(customPredicate).isNotNull();
    }

    // ---------- viewUserProfile ----------

    private Wallet buildWallet(Double balance) {
        Wallet wallet = new Wallet();
        wallet.setBalance(balance);
        return wallet;
    }

    private UserDetails buildUserWithCountry(Long id, String userId, Long countryId) {
        UserDetails user = buildUser(id, userId);
        Address address = new Address();
        address.setCountryCode(String.valueOf(countryId));
        user.setAddress(address);
        return user;
    }

    @Test
    void viewUserProfile_ShouldThrow_WhenViewerNotFound() {
        when(userDetailsRepository.findByUserId("v1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> userService.viewUserProfile("v1", "t1"));
    }

    @Test
    void viewUserProfile_ShouldThrow_WhenTargetNotFound() {
        UserDetails viewer = buildUser(1L, "v1");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(null);

        assertThrows(UserNotFoundException.class, () -> userService.viewUserProfile("v1", "t1"));
    }

    @Test
    void viewUserProfile_ShouldThrow_WhenWalletNotFound() {
        UserDetails viewer = buildUser(1L, "v1");
        UserDetails target = buildUser(2L, "t1");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(walletRepository.findByUserDetails_Id(1L)).thenReturn(null);

        assertThrows(WalletNotFoundException.class, () -> userService.viewUserProfile("v1", "t1"));
    }

    private void stubMapping(UserDetails target) {
        UserDetailsDTO dto = new UserDetailsDTO();
        when(modelMapper.map(eq(target), eq(UserDetailsDTO.class))).thenReturn(dto);
    }

    @Test
    void viewUserProfile_ShouldDeduct10_WhenBothIndianAndSufficientBalance() {
        UserDetails viewer = buildUserWithCountry(1L, "v1", 1L);
        UserDetails target = buildUserWithCountry(2L, "t1", 1L);
        Wallet wallet = buildWallet(50.0);

        Country india = new Country();
        india.setCountryName("India");

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(walletRepository.findByUserDetails_Id(1L)).thenReturn(wallet);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(india));
        stubMapping(target);

        userService.viewUserProfile("v1", "t1");

        assertThat(wallet.getBalance()).isEqualTo(40.0);
        verify(walletRepository).save(wallet);
        verify(viewCountRepository).save(any(ViewCount.class));
    }

    @Test
    void viewUserProfile_ShouldThrow_WhenBothIndianAndInsufficientBalance() {
        UserDetails viewer = buildUserWithCountry(1L, "v1", 1L);
        UserDetails target = buildUserWithCountry(2L, "t1", 1L);
        Wallet wallet = buildWallet(5.0);

        Country india = new Country();
        india.setCountryName("India");

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(walletRepository.findByUserDetails_Id(1L)).thenReturn(wallet);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(india));

        assertThrows(InsufficientBalanceException.class, () -> userService.viewUserProfile("v1", "t1"));
        verify(walletRepository, never()).save(any());
    }

    @Test
    void viewUserProfile_ShouldDeduct20_WhenViewerIndianTargetForeign() {
        UserDetails viewer = buildUserWithCountry(1L, "v1", 1L);
        UserDetails target = buildUserWithCountry(2L, "t1", 2L);
        Wallet wallet = buildWallet(50.0);

        Country india = new Country();
        india.setCountryName("India");
        Country usa = new Country();
        usa.setCountryName("USA");

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(walletRepository.findByUserDetails_Id(1L)).thenReturn(wallet);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(india));
        when(countryRepository.findById(2L)).thenReturn(Optional.of(usa));
        stubMapping(target);

        userService.viewUserProfile("v1", "t1");

        assertThat(wallet.getBalance()).isEqualTo(30.0);
    }

    @Test
    void viewUserProfile_ShouldDeduct1_WhenViewerForeignTargetIndian() {
        UserDetails viewer = buildUserWithCountry(1L, "v1", 2L);
        UserDetails target = buildUserWithCountry(2L, "t1", 1L);
        Wallet wallet = buildWallet(10.0);

        Country india = new Country();
        india.setCountryName("India");
        Country usa = new Country();
        usa.setCountryName("USA");

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(walletRepository.findByUserDetails_Id(1L)).thenReturn(wallet);
        when(countryRepository.findById(2L)).thenReturn(Optional.of(usa));
        when(countryRepository.findById(1L)).thenReturn(Optional.of(india));
        stubMapping(target);

        userService.viewUserProfile("v1", "t1");

        assertThat(wallet.getBalance()).isEqualTo(9.0);
    }

    @Test
    void viewUserProfile_ShouldDeduct20_WhenBothForeign() {
        UserDetails viewer = buildUserWithCountry(1L, "v1", 2L);
        UserDetails target = buildUserWithCountry(2L, "t1", 3L);
        Wallet wallet = buildWallet(50.0);

        Country usa = new Country();
        usa.setCountryName("USA");
        Country uk = new Country();
        uk.setCountryName("UK");

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(walletRepository.findByUserDetails_Id(1L)).thenReturn(wallet);
        when(countryRepository.findById(2L)).thenReturn(Optional.of(usa));
        when(countryRepository.findById(3L)).thenReturn(Optional.of(uk));
        stubMapping(target);

        userService.viewUserProfile("v1", "t1");

        assertThat(wallet.getBalance()).isEqualTo(30.0);
    }

    @Test
    void viewUserProfile_ShouldTriggerLowBalanceNotification_WhenBalanceDropsBelow50() {
        UserDetails viewer = buildUserWithCountry(1L, "v1", 1L);
        UserDetails target = buildUserWithCountry(2L, "t1", 1L);
        Wallet wallet = buildWallet(15.0); // will drop to 5, which is > 0 and <= 50

        Country india = new Country();
        india.setCountryName("India");

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(walletRepository.findByUserDetails_Id(1L)).thenReturn(wallet);
        when(countryRepository.findById(1L)).thenReturn(Optional.of(india));
        stubMapping(target);

        userService.viewUserProfile("v1", "t1");

        verify(userNotificationRepository).save(any(UserNotification.class));
    }

    // ---------- saveUserProfile (full orchestration) ----------

    private UserDetailsDTO buildFullProfileDto() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setFirstName("Jane");
        dto.setLastName("Doe");
        dto.setPhone("999");
        dto.setProfilePhoto("photo.png");

        AddressDTO address = new AddressDTO();
        address.setAddressLine1("Line 1");
        address.setCountryCode("IN");
        address.setStateCode("TG");
        address.setCity("Hyderabad");
        address.setZipCode("500001");
        dto.setAddress(address);

        TeacherProfileDTO teacherProfile = new TeacherProfileDTO();
        teacherProfile.setHeadline("Experienced Teacher");
        teacherProfile.setExperienceYears(5);
        TeacherProfileSkillDTO teacherSkill = new TeacherProfileSkillDTO();
        teacherSkill.setSubSkillId(1L);
        teacherSkill.setYearsOfExperience(3);
        teacherSkill.setPrimarySkill(true);
        teacherProfile.setSkills(List.of(teacherSkill));
        dto.setTeacherProfile(teacherProfile);

        StudentProfileDTO studentProfile = new StudentProfileDTO();
        studentProfile.setLearningGoal("Learn Java");
        StudentProfileInterestDTO interest = new StudentProfileInterestDTO();
        interest.setSubSkillId(2L);
        studentProfile.setInterests(List.of(interest));
        dto.setStudentProfile(studentProfile);

        JobSeekerProfileDTO jobSeekerProfile = new JobSeekerProfileDTO();
        jobSeekerProfile.setHeadLine("Looking for backend roles");
        JobSeekerSkillDTO validSkill = new JobSeekerSkillDTO();
        validSkill.setSkillId(3L);
        JobSeekerSkillDTO nullSkill = new JobSeekerSkillDTO(); // skillId left null -> exercises 'continue' branch
        jobSeekerProfile.setJobSeekerSkill(List.of(validSkill, nullSkill));
        dto.setJobSeekerProfile(jobSeekerProfile);

        RecruiterProfileDTO recruiterProfile = new RecruiterProfileDTO();
        recruiterProfile.setCompanyName("Acme Corp");
        dto.setRecruiterProfile(recruiterProfile);

        return dto;
    }

    @Test
    void saveUserProfile_ShouldSaveAllSubProfiles_WhenFullDtoProvided() {
        UserDetails user = buildUser(1L, "u1");
        UserDetailsDTO dto = buildFullProfileDto();

        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);

        when(teacherProfileRepository.findByUserDetails_Id(1L)).thenReturn(Optional.empty());
        SubSkill teacherSubSkill = new SubSkill();
        teacherSubSkill.setId(1L);
        when(subSkillRepository.findById(1L)).thenReturn(Optional.of(teacherSubSkill));

        when(studentProfileRepository.findByUserDetails_Id(1L)).thenReturn(Optional.empty());
        SubSkill studentSubSkill = new SubSkill();
        studentSubSkill.setId(2L);
        when(subSkillRepository.findById(2L)).thenReturn(Optional.of(studentSubSkill));

        when(jobSeekerProfileRepository.findByUserDetails_Id(1L)).thenReturn(Optional.empty());
        SubSkill jobSkill = new SubSkill();
        jobSkill.setId(3L);
        when(subSkillRepository.findById(3L)).thenReturn(Optional.of(jobSkill));

        when(recruiterProfileRepository.findByUserDetails_Id(1L)).thenReturn(Optional.empty());

        userService.saveUserProfile(dto);

        assertThat(user.getFirstName()).isEqualTo("Jane");
        assertThat(user.getAddress()).isNotNull();
        assertThat(user.getAddress().getCity()).isEqualTo("Hyderabad");

        verify(teacherProfileRepository).save(any(TeacherProfile.class));
        verify(teacherProfileSkillRepository).saveAll(anyList());
        verify(studentProfileRepository).save(any(StudentProfile.class));
        verify(studentProfileInterestRepository).saveAll(anyList());
        verify(jobSeekerProfileRepository).save(any(JobSeekerProfile.class));
        verify(recruiterProfileRepository).save(any(RecruiterProfile.class));
        verify(userDetailsRepository).save(user);
    }

    @Test
    void saveUserProfile_ShouldSkipAllSubProfiles_WhenNoneProvided() {
        UserDetails user = buildUser(1L, "u1");
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setFirstName("Jane");
        // address, teacherProfile, studentProfile, jobSeekerProfile, recruiterProfile all left null

        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);

        userService.saveUserProfile(dto);

        assertThat(user.getAddress()).isNull();
        verify(teacherProfileRepository, never()).save(any());
        verify(studentProfileRepository, never()).save(any());
        verify(jobSeekerProfileRepository, never()).save(any());
        verify(recruiterProfileRepository, never()).save(any());
        verify(userDetailsRepository).save(user);
    }

    @Test
    void saveUserProfile_ShouldReuseExistingAddress_WhenAlreadyPresent() {
        UserDetails user = buildUser(1L, "u1");
        Address existingAddress = new Address();
        existingAddress.setAddressId(99L);
        user.setAddress(existingAddress);

        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        AddressDTO addressDto = new AddressDTO();
        addressDto.setCity("Bengaluru");
        dto.setAddress(addressDto);

        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);

        userService.saveUserProfile(dto);

        assertThat(user.getAddress().getAddressId()).isEqualTo(99L);
        assertThat(user.getAddress().getCity()).isEqualTo("Bengaluru");
    }

    @Test
    void saveUserProfile_ShouldThrow_WhenTeacherSkillSubSkillNotFound() {
        UserDetails user = buildUser(1L, "u1");
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");

        TeacherProfileDTO teacherProfile = new TeacherProfileDTO();
        TeacherProfileSkillDTO skill = new TeacherProfileSkillDTO();
        skill.setSubSkillId(404L);
        teacherProfile.setSkills(List.of(skill));
        dto.setTeacherProfile(teacherProfile);

        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(teacherProfileRepository.findByUserDetails_Id(1L)).thenReturn(Optional.empty());
        when(subSkillRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> userService.saveUserProfile(dto));
    }

    @Test
    void saveUserProfile_ShouldThrow_WhenStudentInterestSubSkillNotFound() {
        UserDetails user = buildUser(1L, "u1");
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");

        StudentProfileDTO studentProfile = new StudentProfileDTO();
        StudentProfileInterestDTO interest = new StudentProfileInterestDTO();
        interest.setSubSkillId(404L);
        studentProfile.setInterests(List.of(interest));
        dto.setStudentProfile(studentProfile);

        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(studentProfileRepository.findByUserDetails_Id(1L)).thenReturn(Optional.empty());
        when(subSkillRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> userService.saveUserProfile(dto));
    }
}