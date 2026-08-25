package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.entity.Currency;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.entity.Wallet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryFieldServiceTest {

    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private CategoryFieldRepository categoryFieldRepository;
    @Mock private JobSeekerDynamicDataRepository jobSeekerDynamicDataRepository;
    @Mock private SubSkillRepository subSkillRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private NoticePeriodRepository noticePeriodRepository;
    @Mock private LicenseTypeRepository licenseTypeRepository;
    @Mock private VehicleTypeRepository vehicleTypeRepository;
    @Mock private MedicalQualificationRepository medicalQualificationRepository;
    @Mock private MedicalSpecializationRepository medicalSpecializationRepository;
    @Mock private JobDynamicRequirementRepository jobDynamicRequirementRepository;
    @Mock private JobRepository jobRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private RecruiterProfileRepository recruiterProfileRepository;
    @Mock private JobSeekerProfileRepository jobSeekerProfileRepository;
    @Mock private TeacherProfileRepository teacherProfileRepository;
    @Mock private StudentProfileRepository studentProfileRepository;
    @Mock private UserDetailsRepository userDetailsRepository;
    @Mock private AdzunaService adzunaService;
    @Mock private SavedJobRepository savedJobRepository;
    @Mock private SkillRepository skillRepository;
    @Mock private ContactUnlockRepository contactUnlockRepository;
    @Mock private WalletRepository walletRepository;
    @Mock private WalletTransactionRepository walletTransactionRepository;
    @Mock private MachineExpertiseRepository machineExpertiseRepository;
    @Mock private QualityStandardRepository qualityStandardRepository;
    @Mock private SafetyCertificationRepository safetyCertificationRepository;
    @Mock private ProductionLineTypeRepository productionLineTypeRepository;
    @Mock private SalesDomainExpertiseRepository salesDomainExpertiseRepository;
    @Mock private MarketingToolRepository marketingToolRepository;
    @Mock private PreferredSalesTypeRepository preferredSalesTypeRepository;
    @Mock private FinanceDomainExpertiseRepository financeDomainExpertiseRepository;
    @Mock private FinanceCertificationsRepository financeCertificationsRepository;
    @Mock private FinanceSoftwareRepository financeSoftwareRepository;
    @Mock private CompetitiveExamRepository competitiveExamRepository;
    @Mock private GovernmentJobCategoryRepository governmentJobCategoryRepository;
    @Mock private HospitalityDomainRepository hospitalityDomainRepository;
    @Mock private HospitalityCertificationRepository hospitalityCertificationRepository;
    @Mock private S3Service s3Service;
    @Mock private CandidateShortlistRepository candidateShortlistRepository;
    @Mock private CurrencyRepository currencyRepository;

    private CategoryFieldService service;

    private static final String RECRUITER_ID = "recruiter-1";
    private static final String CANDIDATE_ID = "candidate-1";

    @BeforeEach
    void setUp() {
        service = new CategoryFieldService();
        ReflectionTestUtils.setField(service, "jdbcTemplate", jdbcTemplate);
        ReflectionTestUtils.setField(service, "categoryFieldRepository", categoryFieldRepository);
        ReflectionTestUtils.setField(service, "jobSeekerDynamicDataRepository", jobSeekerDynamicDataRepository);
        ReflectionTestUtils.setField(service, "subSkillRepository", subSkillRepository);
        ReflectionTestUtils.setField(service, "companyRepository", companyRepository);
        ReflectionTestUtils.setField(service, "noticePeriodRepository", noticePeriodRepository);
        ReflectionTestUtils.setField(service, "licenseTypeRepository", licenseTypeRepository);
        ReflectionTestUtils.setField(service, "vehicleTypeRepository", vehicleTypeRepository);
        ReflectionTestUtils.setField(service, "medicalQualificationRepository", medicalQualificationRepository);
        ReflectionTestUtils.setField(service, "medicalSpecializationRepository", medicalSpecializationRepository);
        ReflectionTestUtils.setField(service, "jobDynamicRequirementRepository", jobDynamicRequirementRepository);
        ReflectionTestUtils.setField(service, "jobRepository", jobRepository);
        ReflectionTestUtils.setField(service, "jobApplicationRepository", jobApplicationRepository);
        ReflectionTestUtils.setField(service, "recruiterProfileRepository", recruiterProfileRepository);
        ReflectionTestUtils.setField(service, "jobSeekerProfileRepository", jobSeekerProfileRepository);
        ReflectionTestUtils.setField(service, "teacherProfileRepository", teacherProfileRepository);
        ReflectionTestUtils.setField(service, "studentProfileRepository", studentProfileRepository);
        ReflectionTestUtils.setField(service, "userDetailsRepository", userDetailsRepository);
        ReflectionTestUtils.setField(service, "adzunaService", adzunaService);
        ReflectionTestUtils.setField(service, "savedJobRepository", savedJobRepository);
        ReflectionTestUtils.setField(service, "skillRepository", skillRepository);
        ReflectionTestUtils.setField(service, "contactUnlockRepository", contactUnlockRepository);
        ReflectionTestUtils.setField(service, "walletRepository", walletRepository);
        ReflectionTestUtils.setField(service, "walletTransactionRepository", walletTransactionRepository);
        ReflectionTestUtils.setField(service, "machineExpertiseRepository", machineExpertiseRepository);
        ReflectionTestUtils.setField(service, "qualityStandardRepository", qualityStandardRepository);
        ReflectionTestUtils.setField(service, "safetyCertificationRepository", safetyCertificationRepository);
        ReflectionTestUtils.setField(service, "productionLineTypeRepository", productionLineTypeRepository);
        ReflectionTestUtils.setField(service, "salesDomainExpertiseRepository", salesDomainExpertiseRepository);
        ReflectionTestUtils.setField(service, "marketingToolRepository", marketingToolRepository);
        ReflectionTestUtils.setField(service, "preferredSalesTypeRepository", preferredSalesTypeRepository);
        ReflectionTestUtils.setField(service, "financeDomainExpertiseRepository", financeDomainExpertiseRepository);
        ReflectionTestUtils.setField(service, "financeCertificationsRepository", financeCertificationsRepository);
        ReflectionTestUtils.setField(service, "financeSoftwareRepository", financeSoftwareRepository);
        ReflectionTestUtils.setField(service, "competitiveExamRepository", competitiveExamRepository);
        ReflectionTestUtils.setField(service, "governmentJobCategoryRepository", governmentJobCategoryRepository);
        ReflectionTestUtils.setField(service, "hospitalityDomainRepository", hospitalityDomainRepository);
        ReflectionTestUtils.setField(service, "hospitalityCertificationRepository", hospitalityCertificationRepository);
        ReflectionTestUtils.setField(service, "s3Service", s3Service);
        ReflectionTestUtils.setField(service, "candidateShortlistRepository", candidateShortlistRepository);
        ReflectionTestUtils.setField(service, "currencyRepository", currencyRepository);
    }

    // ---------- getCategoryFields ----------

    @Test
    void getCategoryFields_ShouldReturnFieldsForSkill() {
        when(categoryFieldRepository.findBySkillId(5L)).thenReturn(List.of(new CategoryField()));
        assertThat(service.getCategoryFields(5L)).hasSize(1);
    }

    // ---------- saveDynamicData ----------

    @Test
    void saveDynamicData_ShouldSaveOnlyDynamicFields_WhenSkillsEmpty() {
        JobSeekerDynamicDataDTO dto = new JobSeekerDynamicDataDTO();
        dto.setSkillId(10L);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("experience", "5 years");
        dto.setDynamicFields(fields);
        dto.setSkills(null);

        service.saveDynamicData(dto, "u1");

        verify(jobSeekerDynamicDataRepository).deleteByUserIdAndSkillId("u1", 10L);

        ArgumentCaptor<JobSeekerDynamicData> captor = ArgumentCaptor.forClass(JobSeekerDynamicData.class);
        verify(jobSeekerDynamicDataRepository, times(1)).save(captor.capture());

        JobSeekerDynamicData saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo("u1");
        assertThat(saved.getSkillId()).isEqualTo(10L);
        assertThat(saved.getFieldKey()).isEqualTo("experience");
        assertThat(saved.getFieldValue()).isEqualTo("5 years");
    }

    @Test
    void saveDynamicData_ShouldAlsoSaveSkills_WhenSkillsNonEmpty() {
        JobSeekerDynamicDataDTO dto = new JobSeekerDynamicDataDTO();
        dto.setSkillId(10L);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("experience", "5 years");
        dto.setDynamicFields(fields);
        dto.setSkills(List.of(1L, 2L));

        service.saveDynamicData(dto, "u1");

        ArgumentCaptor<JobSeekerDynamicData> captor = ArgumentCaptor.forClass(JobSeekerDynamicData.class);
        verify(jobSeekerDynamicDataRepository, times(2)).save(captor.capture());

        List<JobSeekerDynamicData> savedEntries = captor.getAllValues();
        assertThat(savedEntries).anyMatch(e -> "experience".equals(e.getFieldKey()));
        assertThat(savedEntries).anyMatch(e -> "skills".equals(e.getFieldKey())
                && e.getFieldValue().equals(List.of(1L, 2L).toString()));
    }

    // ---------- getDynamicData / getSelectedCategory ----------

    @Test
    void getDynamicData_ShouldMapFieldKeyValuePairs() {
        JobSeekerDynamicData item1 = new JobSeekerDynamicData();
        item1.setFieldKey("experience");
        item1.setFieldValue("5 years");

        when(jobSeekerDynamicDataRepository.findByUserIdAndSkillId("u1", 10L)).thenReturn(List.of(item1));

        Map<String, String> result = service.getDynamicData("u1", 10L);

        assertThat(result).containsEntry("experience", "5 years");
    }

    @Test
    void getSelectedCategory_ShouldReturnNull_WhenNoDataExists() {
        when(jobSeekerDynamicDataRepository.findByUserId("u1")).thenReturn(List.of());
        assertThat(service.getSelectedCategory("u1")).isNull();
    }

    @Test
    void getSelectedCategory_ShouldReturnSkillIdOfFirstEntry() {
        JobSeekerDynamicData item = new JobSeekerDynamicData();
        item.setSkillId(42L);
        when(jobSeekerDynamicDataRepository.findByUserId("u1")).thenReturn(List.of(item));

        assertThat(service.getSelectedCategory("u1")).isEqualTo(42L);
    }

    // ---------- saveJob (JobDTO) ----------

    @Test
    void saveJobDto_ShouldCreateNewJob_WhenIdIsNull() {
        JobDTO dto = new JobDTO();
        dto.setTitle("Backend Engineer");
        dto.setCategoryId(1L);
        dto.setCompanyId(2L);

        Job savedJob = new Job();
        savedJob.setId(100L);
        when(jobRepository.save(any(Job.class))).thenReturn(savedJob);

        Long result = service.saveJob(dto, RECRUITER_ID);

        assertThat(result).isEqualTo(100L);

        ArgumentCaptor<Job> captor = ArgumentCaptor.forClass(Job.class);
        verify(jobRepository).save(captor.capture());
        assertThat(captor.getValue().getCreatedByUserId()).isEqualTo(RECRUITER_ID);
        assertThat(captor.getValue().getActive()).isTrue();
    }

    @Test
    void saveJobDto_ShouldUpdateExistingJob_WhenCallerOwnsIt() {
        JobDTO dto = new JobDTO();
        dto.setId(5L);
        dto.setTitle("Updated Title");

        Job existingJob = new Job();
        existingJob.setId(5L);
        existingJob.setCreatedByUserId(RECRUITER_ID);

        when(jobRepository.findById(5L)).thenReturn(Optional.of(existingJob));
        when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

        Long result = service.saveJob(dto, RECRUITER_ID);

        assertThat(result).isEqualTo(5L);
        verify(jobRepository).save(existingJob);
    }

    @Test
    void saveJobDto_ShouldThrowJobNotFoundException_WhenIdDoesNotExist() {
        JobDTO dto = new JobDTO();
        dto.setId(5L);

        when(jobRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(JobNotFoundException.class, () -> service.saveJob(dto, RECRUITER_ID));
    }

    @Test
    void saveJobDto_ShouldThrowUnauthorizedAccessException_WhenCallerDoesNotOwnJob() {
        JobDTO dto = new JobDTO();
        dto.setId(5L);

        Job existingJob = new Job();
        existingJob.setId(5L);
        existingJob.setCreatedByUserId("someone-else");

        when(jobRepository.findById(5L)).thenReturn(Optional.of(existingJob));

        assertThrows(UnauthorizedAccessException.class, () -> service.saveJob(dto, RECRUITER_ID));
        verify(jobRepository, never()).save(any());
    }

    // ---------- getJob ----------

    @Test
    void getJob_ShouldReturnJob_WhenExists() {
        Job job = new Job();
        job.setId(1L);
        when(jobRepository.findById(1L)).thenReturn(Optional.of(job));

        assertThat(service.getJob(1L)).isEqualTo(job);
    }

    @Test
    void getJob_ShouldThrowNoSuchElementException_WhenNotFound() {
        when(jobRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class, () -> service.getJob(1L));
    }

    // ---------- applyJob ----------

    @Test
    void applyJob_ShouldSubmitApplication_WhenNotAlreadyApplied() {
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(10L);
        Job job = new Job();
        job.setId(5L);

        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobApplicationRepository.existsByJobIdAndJobSeekerProfile_Id(5L, 10L)).thenReturn(false);

        String result = service.applyJob(5L, "u1");

        assertThat(result).isEqualTo("Application Submitted Successfully");
        verify(jobApplicationRepository).save(any(JobApplication.class));
    }

    @Test
    void applyJob_ShouldReturnAlreadyApplied_WhenDuplicate() {
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(10L);
        Job job = new Job();
        job.setId(5L);

        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobApplicationRepository.existsByJobIdAndJobSeekerProfile_Id(5L, 10L)).thenReturn(true);

        String result = service.applyJob(5L, "u1");

        assertThat(result).isEqualTo("Already Applied");
        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    void applyJob_ShouldThrowProfileNotFoundException_WhenProfileMissing() {
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        assertThrows(ProfileNotFoundException.class, () -> service.applyJob(5L, "u1"));
    }

    @Test
    void applyJob_ShouldThrowJobNotFoundException_WhenJobMissing() {
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1"))
                .thenReturn(Optional.of(new JobSeekerProfile()));
        when(jobRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(JobNotFoundException.class, () -> service.applyJob(5L, "u1"));
    }

    // ---------- getApplicants (IDOR) ----------

    @Test
    void getApplicants_ShouldReturnApplications_WhenCallerOwnsJob() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobApplicationRepository.findByJob_Id(5L)).thenReturn(List.of(new JobApplication()));

        assertThat(service.getApplicants(5L, RECRUITER_ID)).hasSize(1);
    }

    @Test
    void getApplicants_ShouldThrowUnauthorizedAccessException_WhenCallerDoesNotOwnJob() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId("someone-else");

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));

        assertThrows(UnauthorizedAccessException.class, () -> service.getApplicants(5L, RECRUITER_ID));
    }

    @Test
    void getApplicants_ShouldThrowJobNotFoundException_WhenJobMissing() {
        when(jobRepository.findById(5L)).thenReturn(Optional.empty());
        assertThrows(JobNotFoundException.class, () -> service.getApplicants(5L, RECRUITER_ID));
    }

    // ---------- activateJob / deactivateJob (IDOR) ----------

    @Test
    void activateJob_ShouldActivate_WhenCallerOwnsJob() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setActive(false);

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));

        service.activateJob(5L, RECRUITER_ID);

        assertThat(job.getActive()).isTrue();
        verify(jobRepository).save(job);
    }

    @Test
    void activateJob_ShouldThrowUnauthorizedAccessException_WhenCallerDoesNotOwnJob() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId("someone-else");

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));

        assertThrows(UnauthorizedAccessException.class, () -> service.activateJob(5L, RECRUITER_ID));
        verify(jobRepository, never()).save(any());
    }

    @Test
    void deactivateJob_ShouldDeactivate_WhenCallerOwnsJob() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setActive(true);

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));

        service.deactivateJob(5L, RECRUITER_ID);

        assertThat(job.getActive()).isFalse();
        verify(jobRepository).save(job);
    }

    @Test
    void deactivateJob_ShouldThrowUnauthorizedAccessException_WhenCallerDoesNotOwnJob() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId("someone-else");

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));

        assertThrows(UnauthorizedAccessException.class, () -> service.deactivateJob(5L, RECRUITER_ID));
    }

    // ---------- updateProfileStatus ----------

    @Test
    void updateProfileStatus_ShouldUpdateJobSeekerProfile() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_job_seeker");
        dto.setActive(false);

        JobSeekerProfile profile = new JobSeekerProfile();
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));

        service.updateProfileStatus("u1", dto);

        assertThat(profile.getActive()).isFalse();
        verify(jobSeekerProfileRepository).save(profile);
    }

    @Test
    void updateProfileStatus_ShouldUpdateTeacherProfile() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_teacher");
        dto.setActive(true);

        TeacherProfile profile = new TeacherProfile();
        when(teacherProfileRepository.findByUserDetails_UserId("u1")).thenReturn(Optional.of(profile));

        service.updateProfileStatus("u1", dto);

        assertThat(profile.getActive()).isTrue();
        verify(teacherProfileRepository).save(profile);
    }

    @Test
    void updateProfileStatus_ShouldUpdateStudentProfile() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_student");
        dto.setActive(true);

        StudentProfile profile = new StudentProfile();
        when(studentProfileRepository.findByUserDetails_UserId("u1")).thenReturn(Optional.of(profile));

        service.updateProfileStatus("u1", dto);

        assertThat(profile.getActive()).isTrue();
        verify(studentProfileRepository).save(profile);
    }

    @Test
    void updateProfileStatus_ShouldUpdateRecruiterUser() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_recruiter");
        dto.setActive(false);

        UserDetails user = new UserDetails();
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);

        service.updateProfileStatus("u1", dto);

        assertThat(user.getActive()).isFalse();
        verify(userDetailsRepository).save(user);
    }

    @Test
    void updateProfileStatus_ShouldThrowUserNotFoundException_WhenRecruiterUserMissing() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_recruiter");
        dto.setActive(false);

        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);

        assertThrows(UserNotFoundException.class, () -> service.updateProfileStatus("u1", dto));
    }

    @Test
    void updateProfileStatus_ShouldThrowInvalidRequestException_WhenRoleUnsupported() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_unknown");
        dto.setActive(true);

        assertThrows(InvalidRequestException.class, () -> service.updateProfileStatus("u1", dto));
    }

    @Test
    void updateProfileStatus_ShouldThrowProfileNotFoundException_WhenJobSeekerProfileMissing() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_job_seeker");
        dto.setActive(true);

        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());

        assertThrows(ProfileNotFoundException.class, () -> service.updateProfileStatus("u1", dto));
    }

    // ---------- getCandidateProfile ----------

    @Test
    void getCandidateProfile_ShouldMaskContact_WhenNotUnlocked() {
        UserDetails userDetails = new UserDetails();
        userDetails.setUserId(CANDIDATE_ID);
        userDetails.setFirstName("Jane");
        userDetails.setLastName("Doe");
        userDetails.setPhone("9999999999");
        userDetails.setEmail("jane@example.com");

        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(1L);
        profile.setUserDetails(userDetails);

        when(jobSeekerProfileRepository.findById(1L)).thenReturn(Optional.of(profile));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(false);
        when(jobSeekerDynamicDataRepository.findByUserId(CANDIDATE_ID)).thenReturn(List.of());

        Map<String, Object> result = service.getCandidateProfile(1L, RECRUITER_ID);

        assertThat(result.get("phone")).isEqualTo("**********");
        assertThat(result.get("email")).isEqualTo("**************");
        assertThat(result.get("contactUnlocked")).isEqualTo(false);
    }

    @Test
    void getCandidateProfile_ShouldRevealContact_WhenUnlocked() {
        UserDetails userDetails = new UserDetails();
        userDetails.setUserId(CANDIDATE_ID);
        userDetails.setPhone("9999999999");
        userDetails.setEmail("jane@example.com");

        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(1L);
        profile.setUserDetails(userDetails);

        when(jobSeekerProfileRepository.findById(1L)).thenReturn(Optional.of(profile));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(true);
        when(jobSeekerDynamicDataRepository.findByUserId(CANDIDATE_ID)).thenReturn(List.of());

        Map<String, Object> result = service.getCandidateProfile(1L, RECRUITER_ID);

        assertThat(result.get("phone")).isEqualTo("9999999999");
        assertThat(result.get("email")).isEqualTo("jane@example.com");
    }

    @Test
    void getCandidateProfile_ShouldThrowNoSuchElementException_WhenProfileMissing() {
        when(jobSeekerProfileRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class, () -> service.getCandidateProfile(1L, RECRUITER_ID));
    }

    // ---------- unlockContact ----------

    private UserDetails buildUserDetails(String userId, Long id) {
        UserDetails u = new UserDetails();
        u.setUserId(userId);
        u.setId(id);
        return u;
    }

    private Wallet buildWallet(BigDecimal balance, String currency) {
        Wallet w = new Wallet();
        w.setBalance(balance);
        w.setCurrencyCode(currency);
        w.setWalletId(1L);
        return w;
    }

    @Test
    void unlockContact_ShouldChargeAndUnlock_WhenSufficientBalance() {
        UserDetails recruiter = buildUserDetails(RECRUITER_ID, 1L);
        UserDetails candidate = buildUserDetails(CANDIDATE_ID, 2L);
        Wallet wallet = buildWallet(BigDecimal.valueOf(100), "INR");

        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(recruiter);
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));

        String result = service.unlockContact(RECRUITER_ID, CANDIDATE_ID);

        assertThat(result).isEqualTo("Contact Unlocked Successfully");
        assertThat(wallet.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(90));
        verify(walletRepository, times(1)).save(wallet);
        verify(walletTransactionRepository).save(any(WalletTransaction.class));
        verify(contactUnlockRepository).save(any(ContactUnlock.class));
    }

    @Test
    void unlockContact_ShouldReturnAlreadyUnlocked_WhenAlreadyUnlockedBeforeCharge() {
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(buildUserDetails(RECRUITER_ID, 1L));
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(buildUserDetails(CANDIDATE_ID, 2L));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(true);

        String result = service.unlockContact(RECRUITER_ID, CANDIDATE_ID);

        assertThat(result).isEqualTo("Already Unlocked");
        verify(walletRepository, never()).findByUserDetails_IdForUpdate(anyLong());
    }

    @Test
    void unlockContact_ShouldThrowInsufficientBalanceException_WhenBalanceTooLow() {
        UserDetails recruiter = buildUserDetails(RECRUITER_ID, 1L);
        UserDetails candidate = buildUserDetails(CANDIDATE_ID, 2L);
        Wallet wallet = buildWallet(BigDecimal.valueOf(2), "INR");

        Currency currency = new Currency();
        currency.setSymbol("\u20B9");

        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(recruiter);
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById("INR")).thenReturn(Optional.of(currency));

        assertThrows(InsufficientBalanceException.class, () -> service.unlockContact(RECRUITER_ID, CANDIDATE_ID));
        verify(walletRepository, never()).save(any());
    }

    @Test
    void unlockContact_ShouldRefundAndReturnAlreadyUnlocked_OnConcurrentDuplicate() {
        UserDetails recruiter = buildUserDetails(RECRUITER_ID, 1L);
        UserDetails candidate = buildUserDetails(CANDIDATE_ID, 2L);
        Wallet wallet = buildWallet(BigDecimal.valueOf(100), "INR");

        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(recruiter);
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        doThrow(new DataIntegrityViolationException("duplicate"))
                .when(contactUnlockRepository).save(any(ContactUnlock.class));

        String result = service.unlockContact(RECRUITER_ID, CANDIDATE_ID);

        assertThat(result).isEqualTo("Already Unlocked");
        // Charged once, refunded once => two saves, final balance restored
        assertThat(wallet.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(100));
        verify(walletRepository, times(2)).save(wallet);
    }

    @Test
    void unlockContact_ShouldThrowUserNotFoundException_WhenRecruiterMissing() {
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> service.unlockContact(RECRUITER_ID, CANDIDATE_ID));
    }

    @Test
    void unlockContact_ShouldThrowUserNotFoundException_WhenCandidateMissing() {
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(buildUserDetails(RECRUITER_ID, 1L));
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(null);

        assertThrows(UserNotFoundException.class, () -> service.unlockContact(RECRUITER_ID, CANDIDATE_ID));
    }

    @Test
    void unlockContact_ShouldThrowWalletNotFoundException_WhenWalletMissing() {
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(buildUserDetails(RECRUITER_ID, 1L));
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(buildUserDetails(CANDIDATE_ID, 2L));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.empty());

        assertThrows(WalletNotFoundException.class, () -> service.unlockContact(RECRUITER_ID, CANDIDATE_ID));
    }

    @Test
    void unlockContact_ShouldUseNonInrCost_ForForeignCurrency() {
        UserDetails recruiter = buildUserDetails(RECRUITER_ID, 1L);
        UserDetails candidate = buildUserDetails(CANDIDATE_ID, 2L);
        Wallet wallet = buildWallet(BigDecimal.valueOf(5), "USD");

        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(recruiter);
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));

        service.unlockContact(RECRUITER_ID, CANDIDATE_ID);

        assertThat(wallet.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(4)); // charged BigDecimal.ONE
    }

    // ---------- isContactUnlocked ----------

    @Test
    void isContactUnlocked_ShouldReturnTrue_WhenUnlocked() {
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(true);

        assertThat(service.isContactUnlocked(RECRUITER_ID, CANDIDATE_ID)).isTrue();
    }

    // ---------- getAllJobs (filters + pagination) ----------

    @Test
    void getAllJobs_ShouldReturnLocalJobsFirst_ThenAdzunaJobs() {
        Job localJob = new Job();
        localJob.setId(1L);
        localJob.setTitle("Java Developer");
        localJob.setCategoryId(1L);
        localJob.setCreatedAt(LocalDateTime.now());

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(localJob));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, null, null, null, null, null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getExternalJob()).isFalse();
    }

    @Test
    void getAllJobs_ShouldContinueWithLocalOnly_WhenAdzunaThrows() {
        Job localJob = new Job();
        localJob.setId(1L);
        localJob.setTitle("Java Developer");
        localJob.setCreatedAt(LocalDateTime.now());

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(localJob));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any()))
                .thenThrow(new RuntimeException("Adzuna down"));

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, null, null, null, null, null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
    }

    @Test
    void getAllJobs_ShouldFilterBySearchText() {
        Job matching = new Job();
        matching.setId(1L);
        matching.setTitle("Java Developer");
        matching.setCreatedAt(LocalDateTime.now());

        Job nonMatching = new Job();
        nonMatching.setId(2L);
        nonMatching.setTitle("Sales Executive");
        nonMatching.setCreatedAt(LocalDateTime.now());

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(matching, nonMatching));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());

        List<JobSearchResponseDTO> result = service.getAllJobs(
                "java", null, null, null, null, null, null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("Java Developer");
    }

    @Test
    void getAllJobs_ShouldReturnEmptyList_WhenPageStartExceedsResultSize() {
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, null, null, null, null, null, null, null, null, 5, 10);

        assertThat(result).isEmpty();
    }

    @Test
    void getAllJobs_ShouldFilterBySalaryRange() {
        Job inRange = new Job();
        inRange.setId(1L);
        inRange.setTitle("Job A");
        inRange.setMinSalary(BigDecimal.valueOf(40000));
        inRange.setMaxSalary(BigDecimal.valueOf(60000));
        inRange.setCreatedAt(LocalDateTime.now());

        Job outOfRange = new Job();
        outOfRange.setId(2L);
        outOfRange.setTitle("Job B");
        outOfRange.setMinSalary(BigDecimal.valueOf(100000));
        outOfRange.setMaxSalary(BigDecimal.valueOf(120000));
        outOfRange.setCreatedAt(LocalDateTime.now());

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(inRange, outOfRange));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, null, null, null, null, "30000-70000", null, null, null, 0, 10);

        assertThat(result).hasSize(1);
    }

    // ---------- getMatchingCandidates ----------

    @Test
    void getMatchingCandidates_ShouldReturnEmptyList_WhenNoTargetJob() {
        when(jobRepository.findTopByCreatedByUserIdOrderByCreatedAtDesc(RECRUITER_ID)).thenReturn(null);

        List<Map<String, Object>> result = service.getMatchingCandidates(
                RECRUITER_ID, null, null, null, null, null, null, 0, 10);

        assertThat(result).isEmpty();
    }

    @Test
    void getMatchingCandidates_ShouldThrowUnauthorizedAccessException_WhenJobNotOwned() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId("someone-else");

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));

        assertThrows(UnauthorizedAccessException.class, () ->
                service.getMatchingCandidates(RECRUITER_ID, 5L, null, null, null, null, null, 0, 10));
    }

    @Test
    void getMatchingCandidates_ShouldReturnCandidates_WhenNoFiltersApplied() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);

        UserDetails userDetails = new UserDetails();
        userDetails.setUserId(CANDIDATE_ID);
        userDetails.setFirstName("Jane");
        userDetails.setLastName("Doe");
        userDetails.setDeleted(false);

        JobSeekerProfile candidateProfile = new JobSeekerProfile();
        candidateProfile.setId(1L);
        candidateProfile.setUserDetails(userDetails);

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(candidateProfile));
        when(jobSeekerDynamicDataRepository.findByUserId(CANDIDATE_ID)).thenReturn(List.of());
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(
                CANDIDATE_ID, RECRUITER_ID)).thenReturn(false);

        List<Map<String, Object>> result = service.getMatchingCandidates(
                RECRUITER_ID, 5L, null, null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("firstName")).isEqualTo("Jane");
    }

    @Test
    void getMatchingCandidates_ShouldFilterOutDeletedUsers() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);

        UserDetails deletedUser = new UserDetails();
        deletedUser.setUserId(CANDIDATE_ID);
        deletedUser.setDeleted(true);

        JobSeekerProfile deletedProfile = new JobSeekerProfile();
        deletedProfile.setUserDetails(deletedUser);

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(deletedProfile));

        List<Map<String, Object>> result = service.getMatchingCandidates(
                RECRUITER_ID, 5L, null, null, null, null, null, 0, 10);

        assertThat(result).isEmpty();
    }

    // ---------- shortlistCandidate / getShortlistedCount / removeShortlist ----------

    @Test
    void shortlistCandidate_ShouldSave_WhenNotAlreadyShortlisted() {
        when(candidateShortlistRepository.existsByRecruiterUserIdAndCandidateUserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(false);

        String result = service.shortlistCandidate(RECRUITER_ID, CANDIDATE_ID);

        assertThat(result).isEqualTo("Candidate shortlisted successfully");
        verify(candidateShortlistRepository).save(any(CandidateShortlist.class));
    }

    @Test
    void shortlistCandidate_ShouldReturnAlreadyShortlisted_WhenDuplicate() {
        when(candidateShortlistRepository.existsByRecruiterUserIdAndCandidateUserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(true);

        String result = service.shortlistCandidate(RECRUITER_ID, CANDIDATE_ID);

        assertThat(result).isEqualTo("Candidate already shortlisted");
        verify(candidateShortlistRepository, never()).save(any());
    }

    @Test
    void getShortlistedCount_ShouldReturnCount() {
        when(candidateShortlistRepository.countByRecruiterUserId(RECRUITER_ID)).thenReturn(3L);
        assertThat(service.getShortlistedCount(RECRUITER_ID)).isEqualTo(3L);
    }

    @Test
    void removeShortlist_ShouldReturnSuccessMessage() {
        String result = service.removeShortlist(RECRUITER_ID, CANDIDATE_ID);

        assertThat(result).isEqualTo("Shortlist removed successfully");
        verify(candidateShortlistRepository).deleteByRecruiterUserIdAndCandidateUserId(RECRUITER_ID, CANDIDATE_ID);
    }

    @Test
    void getShortlistedCandidates_ShouldSkipMissingCandidates() {
        CandidateShortlist entry = new CandidateShortlist();
        entry.setCandidateUserId(CANDIDATE_ID);

        when(candidateShortlistRepository.findByRecruiterUserId(RECRUITER_ID)).thenReturn(List.of(entry));
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(null);

        List<ShortlistedCandidateDTO> result = service.getShortlistedCandidates(RECRUITER_ID);

        assertThat(result).isEmpty();
    }

    @Test
    void getShortlistedCandidates_ShouldMapCandidateDetails() {
        CandidateShortlist entry = new CandidateShortlist();
        entry.setCandidateUserId(CANDIDATE_ID);



        UserDetails candidate = new UserDetails();
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(1L);

        candidate.setJobSeekerProfile(profile);
        candidate.setUserId(CANDIDATE_ID);
        candidate.setFirstName("Jane");
        candidate.setLastName("Doe");

        when(candidateShortlistRepository.findByRecruiterUserId(RECRUITER_ID)).thenReturn(List.of(entry));
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);

        List<ShortlistedCandidateDTO> result = service.getShortlistedCandidates(RECRUITER_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getFullName()).isEqualTo("Jane Doe");
        assertThat(result.get(0).getLocation()).isNull();
    }

    // ---------- createMasterValue ----------

    @Test
    void createMasterValue_ShouldReturnExistingId_WhenValueAlreadyExists() {
        MasterValueRequest request = new MasterValueRequest();
        request.setType("companies");
        request.setValue("Acme Corp");

        when(jdbcTemplate.queryForList(anyString(), eq(Long.class), eq("Acme Corp")))
                .thenReturn(List.of(10L));

        Map<String, Object> result = service.createMasterValue(request);

        assertThat(result.get("id")).isEqualTo(10L);
        verify(jdbcTemplate, never()).update(anyString(), any(Object.class));
    }

    @Test
    void createMasterValue_ShouldInsertAndReturnNewId_WhenValueDoesNotExist() {
        MasterValueRequest request = new MasterValueRequest();
        request.setType("companies");
        request.setValue("New Corp");

        when(jdbcTemplate.queryForList(anyString(), eq(Long.class), eq("New Corp")))
                .thenReturn(List.of())
                .thenReturn(List.of()); // not used again, but keep contract simple
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), eq("New Corp")))
                .thenReturn(25L);

        Map<String, Object> result = service.createMasterValue(request);

        assertThat(result.get("id")).isEqualTo(25L);
        verify(jdbcTemplate).update(anyString(), eq("New Corp"));
    }

    @Test
    void createMasterValue_ShouldThrowRuntimeException_WhenTypeInvalid() {
        MasterValueRequest request = new MasterValueRequest();
        request.setType("unknown-type");
        request.setValue("value");

        assertThrows(RuntimeException.class, () -> service.createMasterValue(request));
        verifyNoInteractions(jdbcTemplate);
    }

    // ---------- simple repository pass-throughs ----------

    @Test
    void getCompanies_ShouldReturnAll() {
        when(companyRepository.findAll()).thenReturn(List.of(new Company()));
        assertThat(service.getCompanies()).hasSize(1);
    }

    @Test
    void getNoticePeriods_ShouldReturnAll() {
        when(noticePeriodRepository.findAll()).thenReturn(List.of(new NoticePeriod()));
        assertThat(service.getNoticePeriods()).hasSize(1);
    }

    @Test
    void getLicenseTypes_ShouldReturnAll() {
        when(licenseTypeRepository.findAll()).thenReturn(List.of(new LicenseType()));
        assertThat(service.getLicenseTypes()).hasSize(1);
    }

    @Test
    void getVehicleTypes_ShouldReturnAll() {
        when(vehicleTypeRepository.findAll()).thenReturn(List.of(new VehicleType()));
        assertThat(service.getVehicleTypes()).hasSize(1);
    }

    @Test
    void getMedicalQualifications_ShouldReturnAll() {
        when(medicalQualificationRepository.findAll()).thenReturn(List.of(new MedicalQualification()));
        assertThat(service.getMedicalQualifications()).hasSize(1);
    }

    @Test
    void getMedicalSecialization_ShouldReturnAll() {
        when(medicalSpecializationRepository.findAll()).thenReturn(List.of(new MedicalSpecialization()));
        assertThat(service.getMedicalSecialization()).hasSize(1);
    }

    @Test
    void getMachineExpertise_ShouldReturnAll() {
        when(machineExpertiseRepository.findAll()).thenReturn(List.of(new MachineExpertise()));
        assertThat(service.getMachineExpertise()).hasSize(1);
    }

    @Test
    void getQualityStandards_ShouldReturnAll() {
        when(qualityStandardRepository.findAll()).thenReturn(List.of(new QualityStandard()));
        assertThat(service.getQualityStandards()).hasSize(1);
    }

    @Test
    void getSafetyCertifications_ShouldReturnAll() {
        when(safetyCertificationRepository.findAll()).thenReturn(List.of(new SafetyCertification()));
        assertThat(service.getSafetyCertifications()).hasSize(1);
    }

    @Test
    void getProductionLineTypes_ShouldReturnAll() {
        when(productionLineTypeRepository.findAll()).thenReturn(List.of(new ProductionLineType()));
        assertThat(service.getProductionLineTypes()).hasSize(1);
    }

    @Test
    void getSalesDomainExpertise_ShouldReturnAll() {
        when(salesDomainExpertiseRepository.findAll()).thenReturn(List.of(new SalesDomainExpertise()));
        assertThat(service.getSalesDomainExpertise()).hasSize(1);
    }

    @Test
    void getMarketingTools_ShouldReturnAll() {
        when(marketingToolRepository.findAll()).thenReturn(List.of(new MarketingTool()));
        assertThat(service.getMarketingTools()).hasSize(1);
    }

    @Test
    void getPreferredSalesTypes_ShouldReturnAll() {
        when(preferredSalesTypeRepository.findAll()).thenReturn(List.of(new PreferredSalesType()));
        assertThat(service.getPreferredSalesTypes()).hasSize(1);
    }

    @Test
    void getFinanceDomainExpertise_ShouldReturnAll() {
        when(financeDomainExpertiseRepository.findAll()).thenReturn(List.of(new FinanceDomainExpertise()));
        assertThat(service.getFinanceDomainExpertise()).hasSize(1);
    }

    @Test
    void getFinanceCertifications_ShouldReturnAll() {
        when(financeCertificationsRepository.findAll()).thenReturn(List.of(new FinanceCertifications()));
        assertThat(service.getFinanceCertifications()).hasSize(1);
    }

    @Test
    void getFinanceSoftware_ShouldReturnAll() {
        when(financeSoftwareRepository.findAll()).thenReturn(List.of(new FinanceSoftware()));
        assertThat(service.getFinanceSoftware()).hasSize(1);
    }

    @Test
    void getCompetitiveExams_ShouldReturnAll() {
        when(competitiveExamRepository.findAll()).thenReturn(List.of(new CompetitiveExams()));
        assertThat(service.getCompetitiveExams()).hasSize(1);
    }

    @Test
    void getGovernmentJobCategories_ShouldReturnAll() {
        when(governmentJobCategoryRepository.findAll()).thenReturn(List.of(new GovernmentJobCategory()));
        assertThat(service.getGovernmentJobCategories()).hasSize(1);
    }

    @Test
    void getHospitalityDomain_ShouldReturnAll() {
        when(hospitalityDomainRepository.findAll()).thenReturn(List.of(new HospitalityDomain()));
        assertThat(service.getHospitalityDomain()).hasSize(1);
    }

    @Test
    void getHospitalityCertifications_ShouldReturnAll() {
        when(hospitalityCertificationRepository.findAll()).thenReturn(List.of(new HospitalityCertification()));
        assertThat(service.getHospitalityCertifications()).hasSize(1);
    }

    // ---------- saveJob (bookmark) / getSavedJobs ----------

    @Test
    void saveJobBookmark_ShouldSave_WhenNotAlreadySaved() {
        SaveJobDTO dto = new SaveJobDTO();
        dto.setUserId("u1");
        dto.setJobId("5");

        when(savedJobRepository.existsByUserIdAndJobId("u1", "5")).thenReturn(false);

        String result = service.saveJob(dto);

        assertThat(result).isEqualTo("Job Saved Successfully");
        verify(savedJobRepository).save(any(SavedJob.class));
    }

    @Test
    void saveJobBookmark_ShouldReturnAlreadySaved_WhenDuplicate() {
        SaveJobDTO dto = new SaveJobDTO();
        dto.setUserId("u1");
        dto.setJobId("5");

        when(savedJobRepository.existsByUserIdAndJobId("u1", "5")).thenReturn(true);

        String result = service.saveJob(dto);

        assertThat(result).isEqualTo("Job Already Saved");
        verify(savedJobRepository, never()).save(any());
    }

    @Test
    void getSavedJobs_ShouldReturnList() {
        when(savedJobRepository.findByUserId("u1")).thenReturn(List.of(new SavedJob()));
        assertThat(service.getSavedJobs("u1")).hasSize(1);
    }
    // ---------- saveJobDynamicRequirements ----------

    @Test
    void saveJobDynamicRequirements_ShouldDeleteExistingAndSaveNewEntries() {
        JobDynamicRequirementDTO dto = new JobDynamicRequirementDTO();
        dto.setJobId(5L);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("skills", "[1,2]");
        fields.put("noticePeriod", "3");
        dto.setDynamicFields(fields);

        service.saveJobDynamicRequirements(dto);

        verify(jobDynamicRequirementRepository).deleteByJobId(5L);

        ArgumentCaptor<JobDynamicRequirement> captor = ArgumentCaptor.forClass(JobDynamicRequirement.class);
        verify(jobDynamicRequirementRepository, times(2)).save(captor.capture());

        List<JobDynamicRequirement> saved = captor.getAllValues();
        assertThat(saved).anyMatch(r -> "skills".equals(r.getFieldKey()) && "[1,2]".equals(r.getFieldValue()));
        assertThat(saved).anyMatch(r -> "noticePeriod".equals(r.getFieldKey()) && "3".equals(r.getFieldValue()));
    }

    // ---------- getJobDynamicRequirements ----------

    @Test
    void getJobDynamicRequirements_ShouldParseSkillsAsLongList() {
        JobDynamicRequirement skillsReq = new JobDynamicRequirement();
        skillsReq.setFieldKey("skills");
        skillsReq.setFieldValue("[1, 2, 3]");

        JobDynamicRequirement plainReq = new JobDynamicRequirement();
        plainReq.setFieldKey("noticePeriod");
        plainReq.setFieldValue("2");

        when(jobDynamicRequirementRepository.findByJobId(5L)).thenReturn(List.of(skillsReq, plainReq));

        Map<String, Object> result = service.getJobDynamicRequirements(5L);

        assertThat((List<Long>) result.get("skills")).containsExactly(1L, 2L, 3L);
        assertThat(result.get("noticePeriod")).isEqualTo("2");
    }

    @Test
    void getJobDynamicRequirements_ShouldReturnEmptyMap_WhenNoRequirements() {
        when(jobDynamicRequirementRepository.findByJobId(5L)).thenReturn(List.of());

        Map<String, Object> result = service.getJobDynamicRequirements(5L);

        assertThat(result).isEmpty();
    }

    // ---------- getJobDynamicRequirementsDisplay / resolveDynamicFieldsForDisplay ----------

    @Test
    void getJobDynamicRequirementsDisplay_ShouldResolveSkillsViaSubSkillRepository() {
        JobDynamicRequirement skillsReq = new JobDynamicRequirement();
        skillsReq.setFieldKey("skills");
        skillsReq.setFieldValue("[1,2]");

        when(jobDynamicRequirementRepository.findByJobId(5L)).thenReturn(List.of(skillsReq));
        when(subSkillRepository.findById(1L)).thenReturn(Optional.of(buildSubSkill(1L, "Java")));
        when(subSkillRepository.findById(2L)).thenReturn(Optional.of(buildSubSkill(2L, "Spring")));

        Map<String, Object> result = service.getJobDynamicRequirementsDisplay(5L);

        assertThat((List<String>) result.get("skills")).containsExactlyInAnyOrder("Java", "Spring");
    }

    @Test
    void getJobDynamicRequirementsDisplay_ShouldResolveIdBackedMultiSelectField_ViaJdbc() {
        JobDynamicRequirement req = new JobDynamicRequirement();
        req.setFieldKey("noticePeriod");
        req.setFieldValue("[1, 2]");

        when(jobDynamicRequirementRepository.findByJobId(5L)).thenReturn(List.of(req));
        when(jdbcTemplate.queryForObject(anyString(), eq(String.class), eq(1L))).thenReturn("Immediate");
        when(jdbcTemplate.queryForObject(anyString(), eq(String.class), eq(2L))).thenReturn("15 Days");

        Map<String, Object> result = service.getJobDynamicRequirementsDisplay(5L);

        assertThat((List<String>) result.get("noticePeriod")).containsExactlyInAnyOrder("Immediate", "15 Days");
    }

    @Test
    void getJobDynamicRequirementsDisplay_ShouldResolveIdBackedSingleSelectField_ViaJdbc() {
        JobDynamicRequirement req = new JobDynamicRequirement();
        req.setFieldKey("currentCompany");
        req.setFieldValue("7");

        when(jobDynamicRequirementRepository.findByJobId(5L)).thenReturn(List.of(req));
        when(jdbcTemplate.queryForObject(anyString(), eq(String.class), eq(7L))).thenReturn("Acme Corp");

        Map<String, Object> result = service.getJobDynamicRequirementsDisplay(5L);

        assertThat(result.get("currentCompany")).isEqualTo("Acme Corp");
    }

    @Test
    void getJobDynamicRequirementsDisplay_ShouldFallBackToRawId_WhenLookupFails() {
        JobDynamicRequirement req = new JobDynamicRequirement();
        req.setFieldKey("currentCompany");
        req.setFieldValue("999");

        when(jobDynamicRequirementRepository.findByJobId(5L)).thenReturn(List.of(req));
        when(jdbcTemplate.queryForObject(anyString(), eq(String.class), eq(999L)))
                .thenThrow(new RuntimeException("not found"));

        Map<String, Object> result = service.getJobDynamicRequirementsDisplay(5L);

        assertThat(result.get("currentCompany")).isEqualTo("999");
    }

    @Test
    void getJobDynamicRequirementsDisplay_ShouldPassThroughNonIdBackedField_Unchanged() {
        JobDynamicRequirement req = new JobDynamicRequirement();
        req.setFieldKey("drivingExperience");
        req.setFieldValue("5 years");

        when(jobDynamicRequirementRepository.findByJobId(5L)).thenReturn(List.of(req));

        Map<String, Object> result = service.getJobDynamicRequirementsDisplay(5L);

        assertThat(result.get("drivingExperience")).isEqualTo("5 years");
        verifyNoInteractions(jdbcTemplate);
    }

    // ---------- getJobSkillNames (via getAllJobs skills filter) ----------

    @Test
    void getAllJobs_ShouldFilterBySkillName_UsingGetJobSkillNames() {
        Job matchingJob = new Job();
        matchingJob.setId(1L);
        matchingJob.setTitle("Backend Role");
        matchingJob.setCreatedAt(LocalDateTime.now());

        Job nonMatchingJob = new Job();
        nonMatchingJob.setId(2L);
        nonMatchingJob.setTitle("Frontend Role");
        nonMatchingJob.setCreatedAt(LocalDateTime.now());

        JobDynamicRequirement skillsReq = new JobDynamicRequirement();
        skillsReq.setFieldKey("skills");
        skillsReq.setFieldValue("[1]");

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(matchingJob, nonMatchingJob));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());
        when(jobDynamicRequirementRepository.findByJobId(1L)).thenReturn(List.of(skillsReq));
        when(jobDynamicRequirementRepository.findByJobId(2L)).thenReturn(List.of());
        when(subSkillRepository.findById(1L)).thenReturn(Optional.of(buildSubSkill(1L, "Java")));

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, null, List.of("java"), null, null, null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobId()).isEqualTo("1");
    }

    @Test
    void getAllJobs_ShouldIgnoreMalformedSkillId_WhenResolvingSkillNames() {
        Job job = new Job();
        job.setId(1L);
        job.setTitle("Role");
        job.setCreatedAt(LocalDateTime.now());

        JobDynamicRequirement skillsReq = new JobDynamicRequirement();
        skillsReq.setFieldKey("skills");
        skillsReq.setFieldValue("[abc, 2]"); // "abc" is not numeric and should be skipped

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(job));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());
        when(jobDynamicRequirementRepository.findByJobId(1L)).thenReturn(List.of(skillsReq));
        when(subSkillRepository.findById(2L)).thenReturn(Optional.of(buildSubSkill(2L, "Spring")));

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, null, List.of("spring"), null, null, null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        verify(subSkillRepository, never()).findById(argThat(id -> id != 2L));
    }

    // ---------- getAllJobs — experience-range filter (local jobs only) ----------

    @Test
    void getAllJobs_ShouldFilterByExperienceRange_ForLocalJobsOnly() {
        Job inRange = new Job();
        inRange.setId(1L);
        inRange.setTitle("Job A");
        inRange.setMinExperience(2);
        inRange.setMaxExperience(5);
        inRange.setCreatedAt(LocalDateTime.now());

        Job outOfRange = new Job();
        outOfRange.setId(2L);
        outOfRange.setTitle("Job B");
        outOfRange.setMinExperience(8);
        outOfRange.setMaxExperience(10);
        outOfRange.setCreatedAt(LocalDateTime.now());

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(inRange, outOfRange));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, null, null, "0-6", null, null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobId()).isEqualTo("1");
    }

    @Test
    void getAllJobs_ShouldNeverExcludeExternalJobs_ByExperienceFilter() {
        JobSearchResponseDTO externalJob = new JobSearchResponseDTO();
        externalJob.setJobId("ext-1");
        externalJob.setTitle("External Role");
        externalJob.setExternalJob(true);

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of(externalJob));

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, null, null, "20-30", null, null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobId()).isEqualTo("ext-1");
    }

    // ---------- getAllJobs — postedDate filter ----------

    @Test
    void getAllJobs_ShouldFilterByPostedDate_Today() {
        Job today = new Job();
        today.setId(1L);
        today.setTitle("Today Job");
        today.setCreatedAt(LocalDateTime.now());

        Job old = new Job();
        old.setId(2L);
        old.setTitle("Old Job");
        old.setCreatedAt(LocalDateTime.now().minusDays(10));

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(today, old));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, null, null, null, "TODAY", null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobId()).isEqualTo("1");
    }

    @Test
    void getAllJobs_ShouldExcludeJob_WhenCreatedAtNullAndPostedDateFilterApplied() {
        Job noDate = new Job();
        noDate.setId(1L);
        noDate.setTitle("No Date Job");
        noDate.setCreatedAt(null);

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(noDate));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, null, null, null, "LAST_7_DAYS", null, null, null, null, 0, 10);

        assertThat(result).isEmpty();
    }

    // ---------- getAllJobs — employmentType / workMode / locations filters ----------

    @Test
    void getAllJobs_ShouldFilterByEmploymentType() {
        Job fullTime = new Job();
        fullTime.setId(1L);
        fullTime.setTitle("FT Job");
        fullTime.setEmploymentType("FULL_TIME");
        fullTime.setCreatedAt(LocalDateTime.now());

        Job partTime = new Job();
        partTime.setId(2L);
        partTime.setTitle("PT Job");
        partTime.setEmploymentType("PART_TIME");
        partTime.setCreatedAt(LocalDateTime.now());

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(fullTime, partTime));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, "FULL_TIME", null, null, null, null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobId()).isEqualTo("1");
    }

    @Test
    void getAllJobs_ShouldFilterByWorkMode() {
        Job remote = new Job();
        remote.setId(1L);
        remote.setTitle("Remote Job");
        remote.setWorkMode("REMOTE");
        remote.setCreatedAt(LocalDateTime.now());

        Job onsite = new Job();
        onsite.setId(2L);
        onsite.setTitle("Onsite Job");
        onsite.setWorkMode("ONSITE");
        onsite.setCreatedAt(LocalDateTime.now());

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(remote, onsite));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, null, null, null, null, null, null, "REMOTE", null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobId()).isEqualTo("1");
    }

    @Test
    void getAllJobs_ShouldFilterByLocation() {
        Job hyd = new Job();
        hyd.setId(1L);
        hyd.setTitle("Hyd Job");
        hyd.setLocation("Hyderabad");
        hyd.setCreatedAt(LocalDateTime.now());

        Job blr = new Job();
        blr.setId(2L);
        blr.setTitle("Blr Job");
        blr.setLocation("Bangalore");
        blr.setCreatedAt(LocalDateTime.now());

        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(hyd, blr));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());

        List<JobSearchResponseDTO> result = service.getAllJobs(
                null, List.of("Hyderabad"), null, null, null, null, null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobId()).isEqualTo("1");
    }

    @Test
    void getAllJobs_ShouldResolveCategoryFromUserId_WhenCategoryIdNotProvided() {
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setSkillId(9L);

        Skill skill = new Skill();
        skill.setSkillName("IT & Software");

        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));
        when(skillRepository.findById(9L)).thenReturn(Optional.of(skill));
        when(adzunaService.resolveCategoryTag("IT & Software")).thenReturn("it-jobs");
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(adzunaService.getJobs(anyString(), anyString(), eq("it-jobs"))).thenReturn(List.of());

        service.getAllJobs(null, null, null, null, null, null, null, null, null, "u1", 0, 10);

        verify(adzunaService).getJobs(eq("jobs"), eq("India"), eq("it-jobs"));
    }

    // ---------- getMatchingCandidates — skills / locations / profileUpdated / noticePeriod filters ----------

    @Test
    void getMatchingCandidates_ShouldFilterBySkillName() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);

        UserDetails candidate1 = new UserDetails();
        candidate1.setUserId("cand-1");
        candidate1.setDeleted(false);
        JobSeekerProfile profile1 = new JobSeekerProfile();
        profile1.setUserDetails(candidate1);

        UserDetails candidate2 = new UserDetails();
        candidate2.setUserId("cand-2");
        candidate2.setDeleted(false);
        JobSeekerProfile profile2 = new JobSeekerProfile();
        profile2.setUserDetails(candidate2);

        JobSeekerDynamicData skillsData = new JobSeekerDynamicData();
        skillsData.setFieldKey("skills");
        skillsData.setFieldValue("[1]");

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findByActiveTrue()).thenReturn(List.of(profile1, profile2));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-1")).thenReturn(List.of(skillsData));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-2")).thenReturn(List.of());
        when(subSkillRepository.findById(1L)).thenReturn(Optional.of(buildSubSkill(1L, "Java")));
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any()))
                .thenReturn(false);

        List<Map<String, Object>> result = service.getMatchingCandidates(
                RECRUITER_ID, 5L, List.of("java"), null, null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("firstName")).isNull(); // firstName not set on candidate1 in this test
        assertThat(((List<String>) result.get(0).get("skills"))).containsExactly("Java");
    }

    @Test
    void getMatchingCandidates_ShouldFilterByLocation() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);

        UserDetails candidate1 = new UserDetails();
        candidate1.setUserId("cand-1");
        candidate1.setDeleted(false);
        JobSeekerProfile profile1 = new JobSeekerProfile();
        profile1.setUserDetails(candidate1);
        profile1.setCurrentLocation("Hyderabad");

        UserDetails candidate2 = new UserDetails();
        candidate2.setUserId("cand-2");
        candidate2.setDeleted(false);
        JobSeekerProfile profile2 = new JobSeekerProfile();
        profile2.setUserDetails(candidate2);
        profile2.setCurrentLocation("Bangalore");

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findByActiveTrue()).thenReturn(List.of(profile1, profile2));
        when(jobSeekerDynamicDataRepository.findByUserId(any())).thenReturn(List.of());
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any()))
                .thenReturn(false);

        List<Map<String, Object>> result = service.getMatchingCandidates(
                RECRUITER_ID, 5L, null, List.of("Hyderabad"), null, null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("currentLocation")).isEqualTo("Hyderabad");
    }

    @Test
    void getMatchingCandidates_ShouldFilterByProfileUpdatedToday() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);

        UserDetails recent = new UserDetails();
        recent.setUserId("cand-recent");
        recent.setDeleted(false);
        JobSeekerProfile recentProfile = new JobSeekerProfile();
        recentProfile.setUserDetails(recent);
        recentProfile.setProfileUpdatedAt(LocalDateTime.now());

        UserDetails stale = new UserDetails();
        stale.setUserId("cand-stale");
        stale.setDeleted(false);
        JobSeekerProfile staleProfile = new JobSeekerProfile();
        staleProfile.setUserDetails(stale);
        staleProfile.setProfileUpdatedAt(LocalDateTime.now().minusDays(30));

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findByActiveTrue()).thenReturn(List.of(recentProfile, staleProfile));
        when(jobSeekerDynamicDataRepository.findByUserId(any())).thenReturn(List.of());
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any()))
                .thenReturn(false);

        List<Map<String, Object>> result = service.getMatchingCandidates(
                RECRUITER_ID, 5L, null, null, null, "TODAY", null, 0, 10);

        assertThat(result).hasSize(1);
    }

    @Test
    void getMatchingCandidates_ShouldExcludeCandidate_WhenProfileUpdatedAtNullButFilterApplied() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);

        UserDetails candidate = new UserDetails();
        candidate.setUserId("cand-1");
        candidate.setDeleted(false);
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setUserDetails(candidate);
        profile.setProfileUpdatedAt(null);

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findByActiveTrue()).thenReturn(List.of(profile));
        when(jobSeekerDynamicDataRepository.findByUserId(any())).thenReturn(List.of());

        List<Map<String, Object>> result = service.getMatchingCandidates(
                RECRUITER_ID, 5L, null, null, null, "LAST_7_DAYS", null, 0, 10);

        assertThat(result).isEmpty();
    }

    @Test
    void getMatchingCandidates_ShouldFilterByNoticePeriod() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);

        UserDetails matching = new UserDetails();
        matching.setUserId("cand-match");
        matching.setDeleted(false);
        JobSeekerProfile matchingProfile = new JobSeekerProfile();
        matchingProfile.setUserDetails(matching);

        UserDetails nonMatching = new UserDetails();
        nonMatching.setUserId("cand-nomatch");
        nonMatching.setDeleted(false);
        JobSeekerProfile nonMatchingProfile = new JobSeekerProfile();
        nonMatchingProfile.setUserDetails(nonMatching);

        JobSeekerDynamicData noticeMatch = new JobSeekerDynamicData();
        noticeMatch.setFieldKey("noticePeriod");
        noticeMatch.setFieldValue("2");

        JobSeekerDynamicData noticeNoMatch = new JobSeekerDynamicData();
        noticeNoMatch.setFieldKey("noticePeriod");
        noticeNoMatch.setFieldValue("3");

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findByActiveTrue()).thenReturn(List.of(matchingProfile, nonMatchingProfile));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-match")).thenReturn(List.of(noticeMatch));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-nomatch")).thenReturn(List.of(noticeNoMatch));
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any()))
                .thenReturn(false);

        List<Map<String, Object>> result = service.getMatchingCandidates(
                RECRUITER_ID, 5L, null, null, null, null, 2L, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("noticePeriodId")).isEqualTo(2L);
    }

    @Test
    void getMatchingCandidates_ShouldFilterByExperienceRange() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);

        UserDetails inRange = new UserDetails();
        inRange.setUserId("cand-inrange");
        inRange.setDeleted(false);
        JobSeekerProfile inRangeProfile = new JobSeekerProfile();
        inRangeProfile.setUserDetails(inRange);
        inRangeProfile.setYearsOfExperience(4);

        UserDetails outOfRange = new UserDetails();
        outOfRange.setUserId("cand-outofrange");
        outOfRange.setDeleted(false);
        JobSeekerProfile outOfRangeProfile = new JobSeekerProfile();
        outOfRangeProfile.setUserDetails(outOfRange);
        outOfRangeProfile.setYearsOfExperience(10);

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findByActiveTrue()).thenReturn(List.of(inRangeProfile, outOfRangeProfile));
        when(jobSeekerDynamicDataRepository.findByUserId(any())).thenReturn(List.of());
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any()))
                .thenReturn(false);

        List<Map<String, Object>> result = service.getMatchingCandidates(
                RECRUITER_ID, 5L, null, null, "2-6", null, null, 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("yearsOfExperience")).isEqualTo(4);
    }

    // ---------- simple pass-throughs / counts (previously untested) ----------

    @Test
    void getRecruiterCategoryFields_ShouldReturnFilteredFields() {
        when(categoryFieldRepository.findBySkillIdAndRecruiterVisibleTrue(5L))
                .thenReturn(List.of(new CategoryField()));

        assertThat(service.getRecruiterCategoryFields(5L)).hasSize(1);
    }

    @Test
    void getJobCount_ShouldReturnCount() {
        when(jobRepository.countByCreatedByUserId(RECRUITER_ID)).thenReturn(4L);
        assertThat(service.getJobCount(RECRUITER_ID)).isEqualTo(4L);
    }

    @Test
    void getApplicantsCount_ShouldReturnCount() {
        when(jobApplicationRepository.countByJob_CreatedByUserId(RECRUITER_ID)).thenReturn(7L);
        assertThat(service.getApplicantsCount(RECRUITER_ID)).isEqualTo(7L);
    }

    @Test
    void getAppliedJobs_ShouldReturnList() {
        when(jobApplicationRepository.findByJobSeekerProfile_UserDetails_UserId("u1"))
                .thenReturn(List.of(new JobApplication()));

        assertThat(service.getAppliedJobs("u1")).hasSize(1);
    }

    @Test
    void getAppliedJobCount_ShouldReturnSize() {
        when(jobApplicationRepository.findByJobSeekerProfile_UserDetails_UserId("u1"))
                .thenReturn(List.of(new JobApplication(), new JobApplication()));

        assertThat(service.getAppliedJobCount("u1")).isEqualTo(2L);
    }

    @Test
    void hasApplied_ShouldReturnTrue_WhenApplicationExists() {
        when(jobApplicationRepository.existsByJob_IdAndJobSeekerProfile_UserDetails_UserId(5L, "u1"))
                .thenReturn(true);

        assertThat(service.hasApplied(5L, "u1")).isTrue();
    }

    @Test
    void hasApplied_ShouldReturnFalse_WhenNoApplicationExists() {
        when(jobApplicationRepository.existsByJob_IdAndJobSeekerProfile_UserDetails_UserId(5L, "u1"))
                .thenReturn(false);

        assertThat(service.hasApplied(5L, "u1")).isFalse();
    }

    // ---------- getJobs(String) — title-blank filter branch ----------

    @Test
    void getJobs_ShouldExcludeJobsWithBlankOrNullTitle() {
        Job validJob = new Job();
        validJob.setTitle("Backend Engineer");

        Job blankTitleJob = new Job();
        blankTitleJob.setTitle("   ");

        Job nullTitleJob = new Job();
        nullTitleJob.setTitle(null);

        when(jobRepository.findByCreatedByUserIdOrderByCreatedAtDesc(RECRUITER_ID))
                .thenReturn(List.of(validJob, blankTitleJob, nullTitleJob));

        List<Job> result = service.getJobs(RECRUITER_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("Backend Engineer");
    }

    // ---------- getCandidateProfile — resumeUrl branch when unlocked and key present ----------

    @Test
    void getCandidateProfile_ShouldGeneratePresignedResumeUrl_WhenUnlockedAndKeyPresent() {
        UserDetails userDetails = new UserDetails();
        userDetails.setUserId(CANDIDATE_ID);

        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(1L);
        profile.setUserDetails(userDetails);
        profile.setResumeS3Key("resumes/candidate-1.pdf");

        when(jobSeekerProfileRepository.findById(1L)).thenReturn(Optional.of(profile));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(true);
        when(jobSeekerDynamicDataRepository.findByUserId(CANDIDATE_ID)).thenReturn(List.of());
        when(s3Service.generatePresignedUrl("resumes/candidate-1.pdf"))
                .thenReturn("https://s3.example.com/presigned-url");

        Map<String, Object> result = service.getCandidateProfile(1L, RECRUITER_ID);

        assertThat(result.get("resumeUrl")).isEqualTo("https://s3.example.com/presigned-url");
    }

    @Test
    void getCandidateProfile_ShouldReturnNullResumeUrl_WhenNotUnlocked() {
        UserDetails userDetails = new UserDetails();
        userDetails.setUserId(CANDIDATE_ID);

        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(1L);
        profile.setUserDetails(userDetails);
        profile.setResumeS3Key("resumes/candidate-1.pdf");

        when(jobSeekerProfileRepository.findById(1L)).thenReturn(Optional.of(profile));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID))
                .thenReturn(false);
        when(jobSeekerDynamicDataRepository.findByUserId(CANDIDATE_ID)).thenReturn(List.of());

        Map<String, Object> result = service.getCandidateProfile(1L, RECRUITER_ID);

        assertThat(result.get("resumeUrl")).isNull();
        verifyNoInteractions(s3Service);
    }

    // ---------- resolveSkillIdsToNames — edge cases ----------

    @Test
    void getJobDynamicRequirementsDisplay_ShouldReturnEmptyList_ForBlankSkillsValue() {
        JobDynamicRequirement skillsReq = new JobDynamicRequirement();
        skillsReq.setFieldKey("skills");
        skillsReq.setFieldValue("");

        when(jobDynamicRequirementRepository.findByJobId(5L)).thenReturn(List.of(skillsReq));

        Map<String, Object> result = service.getJobDynamicRequirementsDisplay(5L);

        assertThat((List<String>) result.get("skills")).isEmpty();
    }

    private SubSkill buildSubSkill(Long id, String name) {
        SubSkill s = new SubSkill();
        s.setId(id);
        s.setName(name);
        return s;
    }
}