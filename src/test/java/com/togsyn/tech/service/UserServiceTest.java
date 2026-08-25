package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.entity.Currency;
import com.togsyn.tech.event.ProfileSkillsUpdatedEvent;
import com.togsyn.tech.exception.*;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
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

/**
 * NOTE: Rewritten against the CURRENT UserService. Key behavioral changes
 * from the old test file that required rewrites:
 *  - Wallet.balance is now BigDecimal (was mocked as Double previously).
 *  - viewUserProfile(viewerId, targetId) now returns ProfileViewResponseDTO
 *    (was UserDetailsDTO) and has self-view / already-unlocked / duplicate-
 *    unlock-race branches that did not exist before.
 *  - getOppositeUsers(...) now takes callerUserId as the first argument and
 *    intersects results against the caller's own sub-skills.
 *  - consumeNotification(callerUserId, notificationId) now enforces
 *    ownership (was consumeNotification(notificationId) only).
 *  - saveJobSeekerProfile(dto, callerUserId) overload added, trusting the
 *    authenticated caller instead of dto.getUserId().
 *  - deleteAccount / getProfileViewers are new and were untested before.
 */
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
    @Mock private StateRepository stateRepository;
    @Mock private StudentProfileInterestRepository studentProfileInterestRepository;
    @Mock private S3Service s3Service;
    @Mock private QualificationRepository qualificationRepository;
    @Mock private CityRepository cityRepository;
    @Mock private JobSeekerProfileMapper jobSeekerProfileMapper;
    @Mock private ContactUnlockRepository contactUnlockRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private CurrencyRepository currencyRepository;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService();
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
        setField("stateRepository", stateRepository);
        setField("studentProfileInterestRepository", studentProfileInterestRepository);
        setField("s3Service", s3Service);
        setField("qualificationRepository", qualificationRepository);
        setField("cityRepository", cityRepository);
        setField("jobSeekerProfileMapper", jobSeekerProfileMapper);
        setField("contactUnlockRepository", contactUnlockRepository);
        setField("eventPublisher", eventPublisher);
        setField("currencyRepository", currencyRepository);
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

    private void stubMapping(UserDetails target) {
        when(modelMapper.map(eq(target), eq(UserDetailsDTO.class))).thenReturn(new UserDetailsDTO());
    }

    // ---------- saveJobSeekerProfile(dto, callerUserId) — the trusted-caller overload ----------

    @Test
    void saveJobSeekerProfile_WithCaller_ShouldThrow_WhenUserNotFound() {
        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);

        assertThrows(UserNotFoundException.class, () -> userService.saveJobSeekerProfile(dto, "u1"));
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

        userService.saveJobSeekerProfile(dto, "u1");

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

        userService.saveJobSeekerProfile(dto, "u1");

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

        assertThrows(SkillNotFoundException.class, () -> userService.saveJobSeekerProfile(dto, "u1"));
    }

    // ---------- deleteResume ----------

    @Test
    void deleteResume_ShouldClearS3KeyAndTimestamp() {
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setResumeS3Key("resumes/u1.pdf");
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));

        userService.deleteResume("u1");

        assertThat(profile.getResumeS3Key()).isNull();
        assertThat(profile.getResumeUpdatedAt()).isNull();
        verify(jobSeekerProfileRepository).save(profile);
    }

    @Test
    void deleteResume_ShouldThrow_WhenProfileNotFound() {
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());

        assertThrows(ProfileNotFoundException.class, () -> userService.deleteResume("u1"));
    }

    // ---------- viewUserProfile ----------

    @Test
    void viewUserProfile_ShouldSkipCharge_WhenSelfView() {
        UserDetails self = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(self);
        stubMapping(self);

        ProfileViewResponseDTO resp = userService.viewUserProfile("u1", "u1");

        assertThat(resp.getAmountCharged()).isNull();
        assertThat(resp.isAlreadyUnlocked()).isFalse();
        verify(walletRepository, never()).findByUserDetails_IdForUpdate(any());
        verify(contactUnlockRepository, never()).save(any());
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
    void viewUserProfile_ShouldSkipCharge_WhenAlreadyUnlocked() {
        UserDetails viewer = buildUser(1L, "v1");
        UserDetails target = buildUser(2L, "t1");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(true);
        stubMapping(target);

        ProfileViewResponseDTO resp = userService.viewUserProfile("v1", "t1");

        assertThat(resp.isAlreadyUnlocked()).isTrue();
        assertThat(resp.getAmountCharged()).isNull();
        verify(walletRepository, never()).findByUserDetails_IdForUpdate(any());
        verify(contactUnlockRepository, never()).save(any());
    }

    @Test
    void viewUserProfile_ShouldThrow_WhenWalletNotFound() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.empty());

        assertThrows(WalletNotFoundException.class, () -> userService.viewUserProfile("v1", "t1"));
    }

    @Test
    void viewUserProfile_ShouldCharge10_WhenBothIndianAndSufficientBalance() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("50");
        Currency inr = new Currency();
        inr.setSymbol("\u20B9");

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById("INR")).thenReturn(Optional.of(inr));
        stubMapping(target);

        ProfileViewResponseDTO resp = userService.viewUserProfile("v1", "t1");

        assertThat(wallet.getBalance()).isEqualByComparingTo("40");
        assertThat(resp.getAmountCharged()).isEqualByComparingTo("10");
        verify(walletRepository).save(wallet);
        verify(walletService).createTransaction(any(), eq(new BigDecimal("10")), eq("CONTACT_UNLOCK"), eq("SUCCESS"));
        verify(viewCountRepository).save(any(ViewCount.class));
        verify(contactUnlockRepository).save(any(ContactUnlock.class));
    }

    @Test
    void viewUserProfile_ShouldCharge20_WhenViewerIndianTargetForeign() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "USA");
        Wallet wallet = buildWallet("50");

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById("INR")).thenReturn(Optional.of(new Currency()));
        stubMapping(target);

        userService.viewUserProfile("v1", "t1");

        assertThat(wallet.getBalance()).isEqualByComparingTo("30");
    }

    @Test
    void viewUserProfile_ShouldCharge1_WhenViewerForeign() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "USA");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("10");
        wallet.setCurrencyCode("USD");

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById("USD")).thenReturn(Optional.of(new Currency()));
        stubMapping(target);

        userService.viewUserProfile("v1", "t1");

        assertThat(wallet.getBalance()).isEqualByComparingTo("9");
    }

    @Test
    void viewUserProfile_ShouldThrow_WhenInsufficientBalance() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("5");

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));

        assertThrows(InsufficientBalanceException.class, () -> userService.viewUserProfile("v1", "t1"));
        verify(walletRepository, never()).save(any());
        verify(contactUnlockRepository, never()).save(any());
    }

    @Test
    void viewUserProfile_ShouldTriggerLowBalanceNotification_WhenBalanceDropsBelowThreshold() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("15"); // drops to 5, which is >0 and <=50

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById(any())).thenReturn(Optional.of(new Currency()));
        when(userNotificationRepository.existsByReceiverAndFlagAndMessageContaining(
                viewer, "N", "wallet balance is low")).thenReturn(false);
        stubMapping(target);

        userService.viewUserProfile("v1", "t1");

        verify(userNotificationRepository).save(any(UserNotification.class));
    }

    @Test
    void viewUserProfile_ShouldRefundAndReturnAlreadyUnlocked_OnConcurrentDuplicateUnlock() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("50");

        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(contactUnlockRepository.save(any(ContactUnlock.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate unique key"));

        // refund (REQUIRES_NEW) re-fetches the wallet for update again
        Wallet walletForRefund = buildWallet("40");
        when(walletRepository.findByUserDetails_IdForUpdate(1L))
                .thenReturn(Optional.of(wallet))
                .thenReturn(Optional.of(walletForRefund));
        UserDetailsDTO mappedDto = new UserDetailsDTO();

        when(modelMapper.map(
                any(UserDetails.class),
                eq(UserDetailsDTO.class)))
                .thenReturn(mappedDto);


        ProfileViewResponseDTO resp = userService.viewUserProfile("v1", "t1");

        assertThat(resp.isAlreadyUnlocked()).isTrue();
        verify(viewCountRepository, never()).save(any());
    }

    @Test
    void getViewCost_ShouldReturnZero_WhenSelfView() {
        ViewCostResponseDTO result = userService.getViewCost("u1", "u1");

        assertThat(result.getAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.isAlreadyUnlocked()).isTrue();
    }

    @Test
    void getViewCost_ShouldReturnZero_WhenAlreadyUnlocked() {
        UserDetails viewer = buildUser(1L, "v1");
        UserDetails target = buildUser(2L, "t1");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(true);

        ViewCostResponseDTO result = userService.getViewCost("v1", "t1");

        assertThat(result.getAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.isAlreadyUnlocked()).isTrue();
    }

    @Test
    void getViewCost_ShouldReturn10_WhenBothIndianAndNotUnlocked() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);

        ViewCostResponseDTO result = userService.getViewCost("v1", "t1");

        assertThat(result.getAmount()).isEqualByComparingTo("10");
        assertThat(result.isAlreadyUnlocked()).isFalse();
    }

    // ---------- updateUserRoles / saveRoles diffing ----------

    private Role role(String code) {
        Role r = new Role();
        r.setRoleCode(code);
        return r;
    }

    @Test
    void updateUserRoles_ShouldThrow_WhenUserNotFound() {
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> userService.updateUserRoles("u1", List.of("TEACHER")));
    }

    @Test
    void updateUserRoles_ShouldThrow_WhenRoleInvalid() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("BOGUS")).thenReturn(Optional.empty());

        assertThrows(RoleNotFoundException.class, () -> userService.updateUserRoles("u1", List.of("BOGUS")));
    }

    @Test
    void updateUserRoles_ShouldThrow_WhenRequestedRolesEmpty() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);

        assertThrows(IllegalArgumentException.class, () -> userService.updateUserRoles("u1", List.of()));
        verify(userDetailsRepository, never()).save(any());
    }

    @Test
    void updateUserRoles_ShouldOnlyAddNewRole_AndSyncKeycloak() {
        UserDetails user = buildUser(1L, "u1");
        Role teacherRole = role("role_teacher");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("role_teacher")).thenReturn(Optional.of(teacherRole));

        userService.updateUserRoles("u1", List.of("role_teacher"));

        assertThat(user.getUserRoles()).hasSize(1);
        verify(keycloakService).addRealmRoleToUser(eq("u1"), anyString());
        verify(keycloakService, never()).removeRealmRoleFromUser(any(), any());
        verify(userDetailsRepository).save(user);
    }

    @Test
    void updateUserRoles_ShouldBeNoOp_WhenRequestedRolesUnchanged() {
        UserDetails user = buildUser(1L, "u1");
        Role teacherRole = role("role_teacher");
        UserRole existing = new UserRole();
        existing.setRole(teacherRole);
        existing.setUserDetails(user);
        user.getUserRoles().add(existing);

        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("role_teacher")).thenReturn(Optional.of(teacherRole));

        userService.updateUserRoles("u1", List.of("role_teacher"));

        verify(keycloakService, never()).addRealmRoleToUser(any(), any());
        verify(keycloakService, never()).removeRealmRoleFromUser(any(), any());
    }

    @Test
    void updateUserRoles_ShouldRemoveUnrequestedRole() {
        UserDetails user = buildUser(1L, "u1");
        Role teacherRole = role("role_teacher");
        Role studentRole = role("role_student");
        UserRole existing = new UserRole();
        existing.setRole(teacherRole);
        existing.setUserDetails(user);
        user.getUserRoles().add(existing);

        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("role_student")).thenReturn(Optional.of(studentRole));

        userService.updateUserRoles("u1", List.of("role_student"));

        assertThat(user.getUserRoles()).extracting(ur -> ur.getRole().getRoleCode())
                .containsExactly("role_student");
        verify(userRoleRepository).deleteAll(anyList());
        verify(keycloakService).removeRealmRoleFromUser(eq("u1"), anyString());
        verify(keycloakService).addRealmRoleToUser(eq("u1"), anyString());
    }

    @Test
    void updateUserRoles_ShouldCompensateAndThrow_WhenKeycloakSyncFails() {
        UserDetails user = buildUser(1L, "u1");
        Role teacherRole = role("role_teacher");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(roleRepository.findByRoleCode("role_teacher")).thenReturn(Optional.of(teacherRole));
        doThrow(new RuntimeException("Keycloak down"))
                .when(keycloakService).addRealmRoleToUser(eq("u1"), anyString());

        assertThrows(KeycloakException.class, () -> userService.updateUserRoles("u1", List.of("role_teacher")));
        verify(userDetailsRepository, never()).save(any());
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
    void getUserByUserId_ShouldThrow_WhenAccountDeleted() {
        UserDetails user = buildUser(1L, "u1");
        user.setDeleted(true);
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);

        assertThrows(AccountDeletedException.class, () -> userService.getUserByUserId("u1"));
    }

    @Test
    void getUserByUserId_ShouldReturnMappedDto() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        UserDetailsDTO dtoStub = new UserDetailsDTO();
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(dtoStub);
        when(viewCountRepository.countByViewed(user)).thenReturn(5L);
        when(viewCountRepository.countByViewer(user)).thenReturn(3L);

        UserDetailsDTO result = userService.getUserByUserId("u1");

        assertThat(result.getViewsReceived()).isEqualTo(5L);
        assertThat(result.getViewsMade()).isEqualTo(3L);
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

    // ---------- consumeNotification (now ownership-checked) ----------

    @Test
    void consumeNotification_ShouldThrow_WhenNotFound() {
        when(userNotificationRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(NotificationNotFoundException.class, () -> userService.consumeNotification("u1", 1L));
    }

    @Test
    void consumeNotification_ShouldBlockIDOR_WhenCallerDoesNotOwnNotification() {
        UserDetails owner = buildUser(1L, "owner");
        UserNotification notification = new UserNotification();
        notification.setReceiver(owner);
        notification.setFlag("N");
        when(userNotificationRepository.findById(1L)).thenReturn(Optional.of(notification));

        assertThrows(UnauthorizedAccessException.class,
                () -> userService.consumeNotification("attacker", 1L));
        verify(userNotificationRepository, never()).save(any());
    }

    @Test
    void consumeNotification_ShouldMarkConsumed_WhenCallerOwnsIt() {
        UserDetails owner = buildUser(1L, "u1");
        UserNotification notification = new UserNotification();
        notification.setReceiver(owner);
        notification.setFlag("N");
        when(userNotificationRepository.findById(1L)).thenReturn(Optional.of(notification));

        userService.consumeNotification("u1", 1L);

        assertThat(notification.getFlag()).isEqualTo("Y");
        verify(userNotificationRepository).save(notification);
    }

    // ---------- getNotifications ----------

    @Test
    void getNotifications_ShouldReturnEmptyList_WhenNoneFound() {
        when(userNotificationRepository.findByReceiver_UserIdAndFlag("r1", "N")).thenReturn(List.of());
        assertThat(userService.getNotifications("r1")).isEmpty();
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

    // ---------- getOppositeUsers (now caller-scoped) ----------

    @Test
    void getOppositeUsers_ShouldThrow_WhenRoleUnsupported() {
        assertThrows(RuntimeException.class, () ->
                userService.getOppositeUsers("u1", "role_admin", PageRequest.of(0, 10), Map.of()));
    }

    @SuppressWarnings("unchecked")
    @Test
    void getOppositeUsers_ShouldReturnEmpty_WhenCallerHasNoSubSkills() {
        Pageable pageable = PageRequest.of(0, 10);
        when(teacherProfileSkillRepository.findSubSkillIdsByUserId("u1")).thenReturn(List.of());
        when(userDetailsRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(Page.empty());

        Page<UserDetailsDTO> result = userService.getOppositeUsers("u1", "role_teacher", pageable, Map.of());

        assertThat(result).isEmpty();
    }

    @SuppressWarnings("unchecked")
    @Test
    void getOppositeUsers_ShouldUseExplicitSubskillsFilter_WhenProvided() {
        Pageable pageable = PageRequest.of(0, 10);
        Map<String, String> filters = new HashMap<>();
        filters.put("subskills", "1,2,3");

        when(userDetailsRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(Page.empty());

        userService.getOppositeUsers("u1", "role_teacher", pageable, filters);

        verify(teacherProfileSkillRepository, never()).findSubSkillIdsByUserId(any());

        ArgumentCaptor<Specification<UserDetails>> captor = ArgumentCaptor.forClass(Specification.class);
        verify(userDetailsRepository).findAll(captor.capture(), eq(pageable));

        Root<UserDetails> root = mock(Root.class, RETURNS_DEEP_STUBS);
        CriteriaQuery<?> query = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);
        assertThat(captor.getValue().toPredicate(root, query, cb)).isNotNull();
    }

    // ---------- deleteAccount ----------

    @Test
    void deleteAccount_ShouldThrow_WhenUserNotFound() {
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> userService.deleteAccount("u1"));
    }

    @Test
    void deleteAccount_ShouldThrow_WhenAlreadyDeleted() {
        UserDetails user = buildUser(1L, "u1");
        user.setDeleted(true);
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);

        assertThrows(AccountDeletedException.class, () -> userService.deleteAccount("u1"));
    }

    @Test
    void deleteAccount_ShouldMarkDeletedLocally_EvenIfKeycloakFails() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        doThrow(new RuntimeException("Keycloak unreachable"))
                .when(keycloakService).deleteUserFromKeycloak("u1");

        userService.deleteAccount("u1"); // should not throw — local state wins

        assertThat(user.getDeleted()).isTrue();
        assertThat(user.getActive()).isFalse();
        verify(userDetailsRepository).save(user);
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

        List<ProfileViewerDTO> result = userService.getProfileViewers("u1");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUserId()).isEqualTo("t-viewer");
        assertThat(result.get(0).getRole()).isEqualTo("Teacher");
    }

    @Test
    void getProfileViewers_ShouldReturnEmptyList_WhenNoViews() {
        when(viewCountRepository.findByViewed_UserIdOrderByViewedAtDesc("u1")).thenReturn(List.of());
        assertThat(userService.getProfileViewers("u1")).isEmpty();
    }
    // ================= saveUserProfile — full orchestration =================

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

        userService.saveUserProfile(dto);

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
    void saveUserProfile_ShouldReuseExistingAddress_WhenAddressAlreadyPresent() {
        UserDetailsDTO dto = new UserDetailsDTO();
        dto.setUserId("u1");
        dto.setAddress(buildAddressDto());

        UserDetails user = buildUser(1L, "u1");
        Address existingAddress = new Address();
        existingAddress.setUserDetails(user);
        user.setAddress(existingAddress);

        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);

        userService.saveUserProfile(dto);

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

        userService.saveUserProfile(dto);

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

        userService.saveUserProfile(dto);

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

        userService.saveUserProfile(dto);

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

        userService.saveUserProfile(dto);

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

        userService.saveUserProfile(dto);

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

        userService.saveUserProfile(dto);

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

        userService.saveUserProfile(dto);

        verify(teacherProfileRepository).save(any(TeacherProfile.class));
        verify(studentProfileRepository).save(any(StudentProfile.class));
        verify(recruiterProfileRepository).save(any(RecruiterProfile.class));
        verify(jobSeekerProfileRepository).save(any(JobSeekerProfile.class));
        verify(eventPublisher, times(2)).publishEvent(any(ProfileSkillsUpdatedEvent.class));
        verify(userDetailsRepository).save(user);
    }

    // ================= getJobSeekerProfile =================

    @Test
    void getJobSeekerProfile_ShouldReturnNull_WhenProfileNotFound() {
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        assertThat(userService.getJobSeekerProfile("u1")).isNull();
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

        JobSeekerProfileDTO result = userService.getJobSeekerProfile("u1");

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

        JobSeekerProfileDTO result = userService.getJobSeekerProfile("u1");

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

        UserDetailsDTO result = userService.getUserByUserId("u1");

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

        UserDetailsDTO result = userService.getUserByUserId("u1");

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

        UserDetailsDTO result = userService.getUserByUserId("u1");

        assertThat(result.getDialCode()).isEqualTo("+91");
        assertThat(result.getCountryName()).isEqualTo("India");
    }

    @Test
    void getUserByUserId_ShouldResolveProfilePhotoViaS3_WhenKeyIsS3Path() {
        UserDetails user = buildUser(1L, "u1");
        user.setProfilePhoto("/profile-photos/u1/photo.jpg");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(new UserDetailsDTO());
        when(s3Service.generatePublicLink("/profile-photos/u1/photo.jpg"))
                .thenReturn("https://cdn.example.com/photo.jpg");

        UserDetailsDTO result = userService.getUserByUserId("u1");

        assertThat(result.getProfilePhoto()).isEqualTo("https://cdn.example.com/photo.jpg");
    }

    @Test
    void getUserByUserId_ShouldKeepProfilePhotoAsIs_WhenNotS3Path() {
        UserDetails user = buildUser(1L, "u1");
        user.setProfilePhoto("https://external.com/avatar.jpg");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(new UserDetailsDTO());

        UserDetailsDTO result = userService.getUserByUserId("u1");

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
        currency.setSymbol("\u20B9");
        when(currencyRepository.findById("INR")).thenReturn(Optional.of(currency));

        UserDetailsDTO result = userService.getUserByUserId("u1");

        assertThat(result.getWallet()).isNotNull();
        assertThat(result.getWallet().getWalletId()).isEqualTo(99L);
        assertThat(result.getWallet().getBalance()).isEqualTo(250);
        assertThat(result.getWallet().getCurrencySymbol()).isEqualTo("\u20B9");
    }

    @Test
    void getUserByUserId_ShouldLeaveWalletNull_WhenNoWalletExists() {
        UserDetails user = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        when(modelMapper.map(eq(user), eq(UserDetailsDTO.class))).thenReturn(new UserDetailsDTO());
        when(walletRepository.findByUserDetails_Id(1L)).thenReturn(null);

        UserDetailsDTO result = userService.getUserByUserId("u1");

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

        UserDetailsDTO result = userService.getUserByUserId("u1");

        assertThat(result.getRoles()).containsExactly("role_teacher");
    }
    @Test
    void saveJobSeekerProfile_ShouldThrow_WhenUserNotFound() {

        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();
        dto.setUserId("u1");

        when(userDetailsRepository.findByUserId("u1"))
                .thenReturn(null);

        assertThrows(
                RuntimeException.class,
                () -> userService.saveJobSeekerProfile(dto));

        verify(jobSeekerProfileRepository, never())
                .save(any());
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

        when(userDetailsRepository.findByUserId("u1"))
                .thenReturn(user);

        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1"))
                .thenReturn(Optional.empty());

        when(s3Service.generatePublicLink("resume.pdf"))
                .thenReturn("public-url");

        userService.saveJobSeekerProfile(dto);

        verify(jobSeekerProfileRepository)
                .save(any(JobSeekerProfile.class));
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

        when(userDetailsRepository.findByUserId("u1"))
                .thenReturn(user);

        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1"))
                .thenReturn(Optional.of(profile));

        when(subSkillRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                RuntimeException.class,
                () -> userService.saveJobSeekerProfile(dto));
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

        when(userDetailsRepository.findByUserId("u1"))
                .thenReturn(user);

        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1"))
                .thenReturn(Optional.of(profile));

        when(qualificationRepository.findById(1))
                .thenReturn(Optional.of(qualification));

        userService.saveJobSeekerProfile(dto);

        verify(jobSeekerProfileRepository)
                .save(profile);
    }
    @Test
    void generateNotifications_ShouldReturn_WhenUserHasNoRoles() {

        UserDetails newUser = new UserDetails();
        newUser.setId(1L);
        newUser.setUserId("u1");
        newUser.setUserRoles(List.of());

        ReflectionTestUtils.invokeMethod(
                userService,
                "generateNotifications",
                newUser
        );

        verify(userNotificationRepository, never())
                .save(any());
    }
    @Test
    void generateNotifications_ShouldNotifyStudent_WhenNewTeacherCreated() {

        Role teacherRole = new Role();
        teacherRole.setRoleName("TEACHER");

        UserRole teacherUserRole = new UserRole();
        teacherUserRole.setRole(teacherRole);

        UserDetails newTeacher = new UserDetails();
        newTeacher.setId(1L);
        newTeacher.setUserId("teacher1");
        newTeacher.setUserRoles(List.of(teacherUserRole));

        Role studentRole = new Role();
        studentRole.setRoleName("STUDENT");

        UserRole studentUserRole = new UserRole();
        studentUserRole.setRole(studentRole);

        UserDetails student = new UserDetails();
        student.setId(2L);
        student.setUserId("student1");
        student.setUserRoles(List.of(studentUserRole));

        when(userDetailsRepository.findAll())
                .thenReturn(List.of(newTeacher, student));

        ReflectionTestUtils.invokeMethod(
                userService,
                "generateNotifications",
                newTeacher
        );

        verify(userNotificationRepository)
                .save(any(UserNotification.class));
    }
    @Test
    void generateNotifications_ShouldNotifyJobSeekers_WhenRecruiterCreated() {

        Role recruiterRole = new Role();
        recruiterRole.setRoleName("RECRUITER");

        UserRole recruiterUserRole = new UserRole();
        recruiterUserRole.setRole(recruiterRole);

        UserDetails recruiter = new UserDetails();
        recruiter.setId(1L);
        recruiter.setUserId("recruiter");
        recruiter.setUserRoles(List.of(recruiterUserRole));

        Role seekerRole = new Role();
        seekerRole.setRoleName("JOB_SEEKER");

        UserRole seekerUserRole = new UserRole();
        seekerUserRole.setRole(seekerRole);

        UserDetails seeker = new UserDetails();
        seeker.setId(2L);
        seeker.setUserId("seeker");
        seeker.setUserRoles(List.of(seekerUserRole));

        when(userDetailsRepository.findAll())
                .thenReturn(List.of(recruiter, seeker));

        ReflectionTestUtils.invokeMethod(
                userService,
                "generateNotifications",
                recruiter
        );

        verify(userNotificationRepository)
                .save(any(UserNotification.class));
    }

    @Test
    void buildNotificationMessage_ShouldReturnTeacherMessage() {

        String result =
                ReflectionTestUtils.invokeMethod(
                        userService,
                        "buildNotificationMessage",
                        List.of("TEACHER")
                );

        assertThat(result)
                .contains("teacher");
    }
    @Test
    void buildNotificationMessage_ShouldReturnDefaultMessage() {

        String result =
                ReflectionTestUtils.invokeMethod(
                        userService,
                        "buildNotificationMessage",
                        List.of("UNKNOWN")
                );

        assertThat(result)
                .isEqualTo("A new profile has been added.");
    }
    @Test
    void getNotifications_ShouldReturnEmptyList_WhenNoNotifications() {

        when(userNotificationRepository
                .findByReceiver_UserIdAndFlag(
                        "u1",
                        "N"))
                .thenReturn(List.of());

        List<NotificationDTO> result =
                userService.getNotifications("u1");

        assertThat(result).isEmpty();
    }
    @Test
    void getNotifications_ShouldMapTargetUser() {

        UserNotification notification =
                new UserNotification();

        notification.setId(1L);
        notification.setFlag("N");
        notification.setMessage("Test");

        UserDetails target =
                new UserDetails();

        target.setUserId("target");
        target.setProfilePhoto("photo.jpg");

        notification.setTargetUser(target);

        when(userNotificationRepository
                .findByReceiver_UserIdAndFlag(
                        "u1",
                        "N"))
                .thenReturn(List.of(notification));

        List<NotificationDTO> result =
                userService.getNotifications("u1");

        assertThat(result).hasSize(1);
    }
}