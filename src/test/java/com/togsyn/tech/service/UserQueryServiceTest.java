package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.entity.Currency;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserQueryServiceTest {

    @Mock
    private UserDetailsRepository userDetailsRepository;
    @Mock
    private JobSeekerProfileRepository jobSeekerProfileRepository;
    @Mock
    private TeacherProfileSkillRepository teacherProfileSkillRepository;
    @Mock
    private StudentProfileInterestRepository studentProfileInterestRepository;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private ModelMapper modelMapper;
    @Mock
    private ViewCountRepository viewCountRepository;
    @Mock
    private CountryRepository countryRepository;
    @Mock
    private StateRepository stateRepository;
    @Mock
    private CityRepository cityRepository;
    @Mock
    private S3Service s3Service;
    @Mock
    private WalletRepository walletRepository;
    @Mock
    private CurrencyRepository currencyRepository;
    private UserQueryService userQueryService;

    @BeforeEach
    void setUp() {
        userQueryService = new UserQueryService(userDetailsRepository, jobSeekerProfileRepository, teacherProfileSkillRepository, studentProfileInterestRepository, skillRepository, roleRepository, modelMapper, viewCountRepository, countryRepository, stateRepository, cityRepository, s3Service, walletRepository, currencyRepository);
        ReflectionTestUtils.setField(userQueryService, "userDetailsRepository", userDetailsRepository);
        ReflectionTestUtils.setField(userQueryService, "jobSeekerProfileRepository", jobSeekerProfileRepository);
        ReflectionTestUtils.setField(userQueryService, "teacherProfileSkillRepository", teacherProfileSkillRepository);
        ReflectionTestUtils.setField(userQueryService, "studentProfileInterestRepository", studentProfileInterestRepository);
        ReflectionTestUtils.setField(userQueryService, "skillRepository", skillRepository);
        ReflectionTestUtils.setField(userQueryService, "roleRepository", roleRepository);
        ReflectionTestUtils.setField(userQueryService, "modelMapper", modelMapper);
        ReflectionTestUtils.setField(userQueryService, "viewCountRepository", viewCountRepository);
        ReflectionTestUtils.setField(userQueryService, "countryRepository", countryRepository);
        ReflectionTestUtils.setField(userQueryService, "stateRepository", stateRepository);
        ReflectionTestUtils.setField(userQueryService, "cityRepository", cityRepository);
        ReflectionTestUtils.setField(userQueryService, "s3Service", s3Service);
        ReflectionTestUtils.setField(userQueryService, "walletRepository", walletRepository);
        ReflectionTestUtils.setField(userQueryService, "currencyRepository", currencyRepository);
    }

    private UserDetails buildUser(Long id, String userId) {
        UserDetails user = new UserDetails();
        user.setId(id);
        user.setUserId(userId);
        user.setEmail(userId + "@example.com");
        return user;
    }

    private UserDetails buildUserWithMobileCountry(Long id, String userId, String countryCode) {
        UserDetails user = buildUser(id, userId);
        Country country = new Country();
        country.setCountryCode(countryCode);
        user.setMobileCountry(country);
        return user;
    }

    private Wallet buildWallet(String balance) {
        Wallet wallet = new Wallet();
        wallet.setBalance(new BigDecimal(balance));
        wallet.setCurrencyCode("INR");
        return wallet;
    }

    private Role role(String code) {
        Role r = new Role();
        r.setRoleCode(code);
        return r;
    }

    private SubSkill buildSubSkill(Long id, String name) {
        SubSkill s = new SubSkill();
        s.setId(id);
        s.setName(name);
        return s;
    }
    // ---------- getAllSkills / getAllRoles ----------

    @Test
    void getAllSkills_ShouldReturnList() {
        when(skillRepository.findAllByOrderBySkillNameAsc()).thenReturn(List.of(new Skill(), new Skill()));
        assertThat(userQueryService.getAllSkills()).hasSize(2);
    }

    @Test
    void getAllRoles_ShouldReturnList() {
        when(roleRepository.findAll()).thenReturn(List.of(new Role()));
        assertThat(userQueryService.getAllRoles()).hasSize(1);
    }
    // ---------- getUserByUserId ----------

    @Test
    void getUserByUserId_ShouldThrow_WhenNotFound() {
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> userQueryService.getUserByUserId("u1"));
    }

    @Test
    void getUserByUserId_ShouldThrow_WhenAccountDeleted() {
        UserDetails user = buildUser(1L, "u1");
        user.setDeleted(true);
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        assertThrows(AccountDeletedException.class, () -> userQueryService.getUserByUserId("u1"));
    }

    @Test
    void getUserByUserId_ShouldReturnMappedDto() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        UserDetailsDTO dtoStub = new UserDetailsDTO();
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(dtoStub);
        when(viewCountRepository.countByViewed(user)).thenReturn(5L);
        when(viewCountRepository.countByViewer(user)).thenReturn(3L);
        UserDetailsDTO result = userQueryService.getUserByUserId("u1");
        assertThat(result.getViewsReceived()).isEqualTo(5L);
        assertThat(result.getViewsMade()).isEqualTo(3L);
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
        List<Map<String, Object>> result = userQueryService.searchCities("hyd");
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("displayName")).isEqualTo("Hyderabad, Telangana, India");
    }
    // ---------- getOppositeUsers (caller-scoped) ----------

    @Test
    void getOppositeUsers_ShouldThrow_WhenRoleUnsupported() {
        assertThrows(RuntimeException.class, () -> userQueryService.getOppositeUsers("u1", "role_admin", PageRequest.of(0, 10), Map.of()));
    }

    @SuppressWarnings("unchecked")
    @Test
    void getOppositeUsers_ShouldReturnEmpty_WhenCallerHasNoSubSkills() {
        Pageable pageable = PageRequest.of(0, 10);
        when(teacherProfileSkillRepository.findSubSkillIdsByUserId("u1")).thenReturn(List.of());
        when(userDetailsRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(Page.empty());
        Page<UserDetailsDTO> result = userQueryService.getOppositeUsers("u1", "role_teacher", pageable, Map.of());
        assertThat(result).isEmpty();
    }

    @SuppressWarnings("unchecked")
    @Test
    void getOppositeUsers_ShouldUseExplicitSubskillsFilter_WhenProvided() {
        Pageable pageable = PageRequest.of(0, 10);
        Map<String, String> filters = new HashMap<>();
        filters.put("subskills", "1,2,3");
        when(userDetailsRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(Page.empty());
        userQueryService.getOppositeUsers("u1", "role_teacher", pageable, filters);
        verify(teacherProfileSkillRepository, never()).findSubSkillIdsByUserId(any());
        ArgumentCaptor<Specification<UserDetails>> captor = ArgumentCaptor.forClass(Specification.class);
        verify(userDetailsRepository).findAll(captor.capture(), eq(pageable));
        Root<UserDetails> root = mock(Root.class, RETURNS_DEEP_STUBS);
        CriteriaQuery<?> query = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);
        assertThat(captor.getValue().toPredicate(root, query, cb)).isNotNull();
    }

    // BUG regression test: the opposite-role match predicate must key off
    // role.roleCode ("role_teacher"/"role_student" -- stable, never shown to
    // users) rather than role.roleName (a display label like "Trainer"/
    // "Trainee" that's free to change). This exact bug shipped once already:
    // renaming roleName in the DB silently made this query return zero
    // results for every search, since it was comparing against the literal
    // word "Teacher"/"Student".
    @SuppressWarnings("unchecked")
    @Test
    void getOppositeUsers_ShouldFilterByRoleCode_NotRoleName() {
        Pageable pageable = PageRequest.of(0, 10);
        Map<String, String> filters = new HashMap<>();
        filters.put("subskills", "1,2,3");
        when(userDetailsRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(Page.empty());
        userQueryService.getOppositeUsers("u1", "role_teacher", pageable, filters);

        ArgumentCaptor<Specification<UserDetails>> captor = ArgumentCaptor.forClass(Specification.class);
        verify(userDetailsRepository).findAll(captor.capture(), eq(pageable));

        Root<UserDetails> root = mock(Root.class, RETURNS_DEEP_STUBS);
        jakarta.persistence.criteria.Join<Object, Object> roleJoin = mock(jakarta.persistence.criteria.Join.class, RETURNS_DEEP_STUBS);
        lenient().when(root.join("userRoles").join("role")).thenReturn(roleJoin);
        CriteriaQuery<?> query = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);

        captor.getValue().toPredicate(root, query, cb);

        verify(roleJoin).get("roleCode");
        verify(roleJoin, never()).get("roleName");
    }

    // "Both" means the searcher accepts either online or offline (an OR),
    // not that the candidate's own mode field must literally equal "both"
    // (which would incorrectly exclude online-only/offline-only candidates).
    @SuppressWarnings("unchecked")
    @Test
    void getOppositeUsers_ShouldNotRestrictByMode_WhenModeFilterIsBoth() {
        Pageable pageable = PageRequest.of(0, 10);
        Map<String, String> filters = new HashMap<>();
        filters.put("subskills", "1,2,3");
        filters.put("mode", "both");
        when(userDetailsRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(Page.empty());
        userQueryService.getOppositeUsers("u1", "role_teacher", pageable, filters);

        ArgumentCaptor<Specification<UserDetails>> captor = ArgumentCaptor.forClass(Specification.class);
        verify(userDetailsRepository).findAll(captor.capture(), eq(pageable));

        Root<UserDetails> root = mock(Root.class, RETURNS_DEEP_STUBS);
        jakarta.persistence.criteria.Join<Object, Object> studentProfileJoin = mock(jakarta.persistence.criteria.Join.class, RETURNS_DEEP_STUBS);
        lenient().when(root.join("studentProfile")).thenReturn(studentProfileJoin);
        CriteriaQuery<?> query = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);

        captor.getValue().toPredicate(root, query, cb);

        verify(studentProfileJoin, never()).get("mode");
    }

    @SuppressWarnings("unchecked")
    @Test
    void getOppositeUsers_ShouldFilterByMode_WhenModeFilterIsSpecific() {
        Pageable pageable = PageRequest.of(0, 10);
        Map<String, String> filters = new HashMap<>();
        filters.put("subskills", "1,2,3");
        filters.put("mode", "online");
        when(userDetailsRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(Page.empty());
        userQueryService.getOppositeUsers("u1", "role_teacher", pageable, filters);

        ArgumentCaptor<Specification<UserDetails>> captor = ArgumentCaptor.forClass(Specification.class);
        verify(userDetailsRepository).findAll(captor.capture(), eq(pageable));

        Root<UserDetails> root = mock(Root.class, RETURNS_DEEP_STUBS);
        jakarta.persistence.criteria.Join<Object, Object> studentProfileJoin = mock(jakarta.persistence.criteria.Join.class, RETURNS_DEEP_STUBS);
        lenient().when(root.join("studentProfile")).thenReturn(studentProfileJoin);
        CriteriaQuery<?> query = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);

        captor.getValue().toPredicate(root, query, cb);

        verify(studentProfileJoin).get("mode");
    }

    // SECURITY regression test: getOppositeUsers previously returned every
    // matched user's real email/phone/wallet balance -- for free, with no
    // Contact Unlock payment -- because it reused mapToUserDTO(), which is
    // also (correctly) used for the "view my own full profile" endpoint.
    @SuppressWarnings("unchecked")
    @Test
    void getOppositeUsers_ShouldStripEmailPhoneAndWallet_FromSearchResults() {
        Pageable pageable = PageRequest.of(0, 10);
        Map<String, String> filters = new HashMap<>();
        filters.put("subskills", "1,2,3");

        UserDetails matchedUser = buildUser(2L, "student-1");
        when(userDetailsRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(matchedUser)));

        UserDetailsDTO mappedByModelMapper = new UserDetailsDTO();
        mappedByModelMapper.setEmail("student-1@example.com");
        mappedByModelMapper.setPhone("9999999999");
        when(modelMapper.map(matchedUser, UserDetailsDTO.class)).thenReturn(mappedByModelMapper);

        Wallet wallet = buildWallet("500");
        when(walletRepository.findByUserDetails_Id(2L)).thenReturn(wallet);

        Page<UserDetailsDTO> result = userQueryService.getOppositeUsers("u1", "role_teacher", pageable, filters);

        assertThat(result.getContent()).hasSize(1);
        UserDetailsDTO dto = result.getContent().get(0);
        assertThat(dto.getEmail()).isNull();
        assertThat(dto.getPhone()).isNull();
        assertThat(dto.getWallet()).isNull();
    }
    // ---------- getProfileViewers ----------

    @Test
    void getProfileViewers_ShouldMapTeacherAndStudentViewers() {
        UserDetails teacherViewer = buildUser(1L, "t-viewer");
        teacherViewer.setFirstName("Alice");
        teacherViewer.setLastName("Smith");
        TeacherProfile teacherProfile = new TeacherProfile();
        teacherProfile.setBudget(new BigDecimal("500"));
        teacherViewer.setTeacherProfile(teacherProfile);
        ViewCount view = new ViewCount();
        view.setViewer(teacherViewer);
        when(viewCountRepository.findByViewed_UserIdOrderByViewedAtDesc("u1")).thenReturn(List.of(view));
        List<ProfileViewerDTO> result = userQueryService.getProfileViewers("u1");
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUserId()).isEqualTo("t-viewer");
        assertThat(result.get(0).getRole()).isEqualTo("Teacher");
    }

    @Test
    void getProfileViewers_ShouldReturnEmptyList_WhenNoViews() {
        when(viewCountRepository.findByViewed_UserIdOrderByViewedAtDesc("u1")).thenReturn(List.of());
        assertThat(userQueryService.getProfileViewers("u1")).isEmpty();
    }
    // ================= getJobSeekerProfile =================

    @Test
    void getJobSeekerProfile_ShouldReturnNull_WhenProfileNotFound() {
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        assertThat(userQueryService.getJobSeekerProfile("u1")).isNull();
    }

    @Test
    void getJobSeekerProfile_ShouldMapAllFields_IncludingQualificationAndSkills() {
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(10L);
        profile.setHeadLine("Backend Dev");
        profile.setCurrentLocation("Hyderabad");
        profile.setAboutMe("Bio");
        profile.setResumeUrl("https://resume.url");
        profile.setResumeS3Key("resumes/u1.pdf");
        profile.setYearsOfExperience(5);
        profile.setSkillId(1L);
        profile.setSpecialization("Java");
        profile.setYearOfPassing(2019);
        Qualification qualification = new Qualification();
        qualification.setId(7);
        qualification.setName("BTech");
        profile.setQualification(qualification);
        JobSeekerSkill skill = new JobSeekerSkill();
        skill.setId(1L);
        SubSkill subSkill = buildSubSkill(1L, "Java");
        skill.setSubSkill(subSkill);
        profile.setJobSeekerSkill(new ArrayList<>(List.of(skill)));
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));
        JobSeekerProfileDTO result = userQueryService.getJobSeekerProfile("u1");
        assertThat(result).isNotNull();
        assertThat(result.getUserId()).isEqualTo("u1");
        assertThat(result.getHeadLine()).isEqualTo("Backend Dev");
        assertThat(result.getQualificationId()).isEqualTo(7);
        assertThat(result.getJobSeekerSkill()).hasSize(1);
        assertThat(result.getJobSeekerSkill().get(0).getSkillId()).isEqualTo(1L);
        assertThat(result.getJobSeekerSkill().get(0).getSkillName()).isEqualTo("Java");
    }

    @Test
    void getJobSeekerProfile_ShouldOmitQualificationId_WhenQualificationNull() {
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setQualification(null);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));
        JobSeekerProfileDTO result = userQueryService.getJobSeekerProfile("u1");
        assertThat(result.getQualificationId()).isNull();
    }
    // ================= mapToUserDTO (via getUserByUserId) =================

    @Test
    void getUserByUserId_ShouldPopulateTeacherProfileSkills_WhenTeacherProfilePresent() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        UserDetailsDTO dtoStub = new UserDetailsDTO();
        TeacherProfileDTO teacherDto = new TeacherProfileDTO();
        teacherDto.setId(5L);
        dtoStub.setTeacherProfile(teacherDto);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(dtoStub);
        TeacherProfileSkill skillEntity = new TeacherProfileSkill();
        skillEntity.setId(1L);
        SubSkill subSkill = buildSubSkill(2L, "Algebra");
        Skill skill = new Skill();
        skill.setSkillName("Mathematics");
        subSkill.setSkill(skill);
        skillEntity.setSubSkill(subSkill);
        skillEntity.setYearsOfExperience(3);
        skillEntity.setPrimarySkill(true);
        when(teacherProfileSkillRepository.findByTeacherProfile_Id(5L)).thenReturn(List.of(skillEntity));
        UserDetailsDTO result = userQueryService.getUserByUserId("u1");
        assertThat(result.getTeacherProfile().getSkills()).hasSize(1);
        assertThat(result.getTeacherProfile().getSkills().get(0).getSubSkillName()).isEqualTo("Algebra");
        assertThat(result.getTeacherProfile().getSkills().get(0).getSkillName()).isEqualTo("Mathematics");
    }

    @Test
    void getUserByUserId_ShouldPopulateStudentProfileInterests_WhenStudentProfilePresent() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        UserDetailsDTO dtoStub = new UserDetailsDTO();
        StudentProfileDTO studentDto = new StudentProfileDTO();
        studentDto.setId(9L);
        dtoStub.setStudentProfile(studentDto);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(dtoStub);
        StudentProfileInterest interest = new StudentProfileInterest();
        SubSkill subSkill = buildSubSkill(3L, "Physics");
        Skill skill = new Skill();
        skill.setSkillName("Science");
        subSkill.setSkill(skill);
        interest.setSubSkill(subSkill);
        when(studentProfileInterestRepository.findByStudentProfile_Id(9L)).thenReturn(List.of(interest));
        UserDetailsDTO result = userQueryService.getUserByUserId("u1");
        assertThat(result.getStudentProfile().getInterests()).hasSize(1);
        assertThat(result.getStudentProfile().getInterests().get(0).getSubSkillName()).isEqualTo("Physics");
        assertThat(result.getStudentProfile().getInterests().get(0).getSkillName()).isEqualTo("Science");
    }

    @Test
    void getUserByUserId_ShouldSetDialCodeAndCountryName_WhenMobileCountryPresent() {
        UserDetails user = buildUser(1L, "u1");
        Country country = new Country();
        country.setDialCode("+91");
        country.setCountryName("India");
        user.setMobileCountry(country);
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(new UserDetailsDTO());
        UserDetailsDTO result = userQueryService.getUserByUserId("u1");
        assertThat(result.getDialCode()).isEqualTo("+91");
        assertThat(result.getCountryName()).isEqualTo("India");
    }

    @Test
    void getUserByUserId_ShouldResolveProfilePhotoViaS3_WhenKeyIsS3Path() {
        // No leading slash — must match what S3Service.uploadProfilePhoto()
        // actually generates. A prior version of this fixture used a leading
        // slash, which matched a bug in Constants.PROFILE_PHOTO_S3_PREFIX
        // instead of the real key format, so it never caught that every
        // profile photo was silently falling through to the "not an S3
        // path" branch in production.
        //
        // Must resolve via a PRESIGNED url, not a plain public link -- the
        // bucket blocks unsigned reads (default S3 behavior), so
        // generatePublicLink() always 403s and the avatar shows broken.
        UserDetails user = buildUser(1L, "u1");
        user.setProfilePhoto("profile-photos/u1/photo.jpg");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(new UserDetailsDTO());
        when(s3Service.generatePresignedUrl("profile-photos/u1/photo.jpg")).thenReturn("https://cdn.example.com/photo.jpg?X-Amz-Signature=abc");
        UserDetailsDTO result = userQueryService.getUserByUserId("u1");
        assertThat(result.getProfilePhoto()).isEqualTo("https://cdn.example.com/photo.jpg?X-Amz-Signature=abc");
        verify(s3Service, never()).generatePublicLink(anyString());
    }

    @Test
    void getUserByUserId_ShouldKeepProfilePhotoAsIs_WhenNotS3Path() {
        UserDetails user = buildUser(1L, "u1");
        user.setProfilePhoto("https://external.com/avatar.jpg");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(new UserDetailsDTO());
        UserDetailsDTO result = userQueryService.getUserByUserId("u1");
        assertThat(result.getProfilePhoto()).isEqualTo("https://external.com/avatar.jpg");
        verifyNoInteractions(s3Service);
    }

    @Test
    void getUserByUserId_ShouldPopulateWallet_WhenWalletExists() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(new UserDetailsDTO());
        Wallet wallet = buildWallet("250");
        wallet.setWalletId(99L);
        when(walletRepository.findByUserDetails_Id(1L)).thenReturn(wallet);
        Currency currency = new Currency();
        currency.setSymbol("₹");
        when(currencyRepository.findById("INR")).thenReturn(Optional.of(currency));
        UserDetailsDTO result = userQueryService.getUserByUserId("u1");
        assertThat(result.getWallet()).isNotNull();
        assertThat(result.getWallet().getWalletId()).isEqualTo(99L);
        assertThat(result.getWallet().getBalance()).isEqualTo(250);
        assertThat(result.getWallet().getCurrencySymbol()).isEqualTo("₹");
    }

    @Test
    void getUserByUserId_ShouldFallBackToCurrencyCode_WhenCurrencyRowMissing() {
        // A missing currency reference row is a data-seeding gap, not a reason to
        // 500 the whole profile fetch — the raw code is used as the symbol instead.
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(new UserDetailsDTO());
        Wallet wallet = buildWallet("250");
        wallet.setWalletId(99L);
        when(walletRepository.findByUserDetails_Id(1L)).thenReturn(wallet);
        when(currencyRepository.findById("INR")).thenReturn(Optional.empty());

        UserDetailsDTO result = userQueryService.getUserByUserId("u1");

        assertThat(result.getWallet()).isNotNull();
        assertThat(result.getWallet().getCurrencySymbol()).isEqualTo("INR");
    }

    @Test
    void getUserByUserId_ShouldLeaveWalletNull_WhenNoWalletExists() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(new UserDetailsDTO());
        when(walletRepository.findByUserDetails_Id(1L)).thenReturn(null);
        UserDetailsDTO result = userQueryService.getUserByUserId("u1");
        assertThat(result.getWallet()).isNull();
        verifyNoInteractions(currencyRepository);
    }

    @Test
    void getUserByUserId_ShouldMapRoleCodesFromUserRoles() {
        UserDetails user = buildUser(1L, "u1");
        Role teacherRole = role("role_teacher");
        UserRole userRole = new UserRole();
        userRole.setRole(teacherRole);
        userRole.setUserDetails(user);
        user.getUserRoles().add(userRole);
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(new UserDetailsDTO());
        UserDetailsDTO result = userQueryService.getUserByUserId("u1");
        assertThat(result.getRoles()).containsExactly("role_teacher");
    }
}
