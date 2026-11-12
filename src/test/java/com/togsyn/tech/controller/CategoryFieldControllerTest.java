package com.togsyn.tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.TeachingLevelRepository;
import com.togsyn.tech.service.CandidateMatchingService;
import com.togsyn.tech.service.ContactUnlockService;
import com.togsyn.tech.service.JobApplicationService;
import com.togsyn.tech.service.JobSeekerDynamicDataService;
import com.togsyn.tech.service.JobService;
import com.togsyn.tech.service.ProfileStatusService;
import com.togsyn.tech.service.ReferenceDataService;
import com.togsyn.tech.service.ShortlistService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CategoryFieldControllerTest {

    private static final String CALLER_ID = "caller-user-id";
    @Mock
    private ReferenceDataService referenceDataService;
    @Mock
    private JobService jobService;
    @Mock
    private JobApplicationService jobApplicationService;
    @Mock
    private CandidateMatchingService candidateMatchingService;
    @Mock
    private ShortlistService shortlistService;
    @Mock
    private ContactUnlockService contactUnlockService;
    @Mock
    private JobSeekerDynamicDataService jobSeekerDynamicDataService;
    @Mock
    private ProfileStatusService profileStatusService;
    @Mock
    private TeachingLevelRepository teachingLevelRepository;
    @Mock
    private Jwt mockJwt;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        CategoryFieldController controller = new CategoryFieldController(referenceDataService, jobService, jobApplicationService, candidateMatchingService, shortlistService, contactUnlockService, jobSeekerDynamicDataService, profileStatusService, teachingLevelRepository);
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

    private void stubJwtSubject() {
        when(mockJwt.getSubject()).thenReturn(CALLER_ID);
    }

    @SuppressWarnings("unchecked")
    private void stubCallerRoles(String... keycloakRoleNames) {
        when(mockJwt.getClaim("realm_access"))
                .thenReturn((Map<String, Object>) (Map<String, ?>) Map.of("roles", List.of(keycloakRoleNames)));
    }
    // ---------- getCategoryFields ----------

    @Test
    void getCategoryFields_ShouldReturnList() throws Exception {
        when(referenceDataService.getCategoryFields(5L)).thenReturn(List.of(new CategoryField()));
        mockMvc.perform(get("/category-fields/skill/5")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }
    // ---------- saveDynamicData ----------

    @Test
    void saveDynamicData_ShouldReturnOk_AndUseJwtSubjectAsCaller() throws Exception {
        stubJwtSubject();
        JobSeekerDynamicDataDTO dto = new JobSeekerDynamicDataDTO();
        dto.setSkillId(10L);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("experience", "5 years");
        dto.setDynamicFields(fields);
        doNothing().when(jobSeekerDynamicDataService).saveDynamicData(any(JobSeekerDynamicDataDTO.class), eq(CALLER_ID));
        mockMvc.perform(post("/category-fields/dynamic-data").contentType("application/json").content(objectMapper.writeValueAsString(dto))).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true)).andExpect(jsonPath("$.message").value("Dynamic data saved successfully"));
        verify(jobSeekerDynamicDataService).saveDynamicData(any(JobSeekerDynamicDataDTO.class), eq(CALLER_ID));
    }
    // ---------- getDynamicData ----------

    @Test
    void getDynamicData_ShouldReturnMap() throws Exception {
        stubJwtSubject();
        when(jobSeekerDynamicDataService.getDynamicData("u1", 10L, CALLER_ID)).thenReturn(Map.of("experience", "5 years"));
        mockMvc.perform(get("/category-fields/dynamic-data/u1/10")).andExpect(status().isOk()).andExpect(jsonPath("$.experience").value("5 years"));
    }
    // ---------- getRecruiterCategoryFields ----------

    @Test
    void getRecruiterCategoryFields_ShouldReturnList() throws Exception {
        when(referenceDataService.getRecruiterCategoryFields(5L)).thenReturn(List.of(new CategoryField()));
        mockMvc.perform(get("/category-fields/recruiter/5")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }
    // ---------- saveJob (JobDTO) ----------

    @Test
    void saveJobDto_ShouldReturnJobId_WhenCallerIsRecruiter() throws Exception {
        stubJwtSubject();
        stubCallerRoles("recruiter");
        JobDTO dto = new JobDTO();
        dto.setTitle("Backend Engineer");
        dto.setCategoryId(1L);
        dto.setCompanyId(2L);
        dto.setEmploymentType(List.of("FULL_TIME"));
        dto.setLocation(List.of("Hyderabad"));
        dto.setWorkMode("REMOTE");
        dto.setOpenings(3);
        when(jobService.saveJob(any(JobDTO.class), eq(CALLER_ID))).thenReturn(99L);
        mockMvc.perform(post("/category-fields/job").contentType("application/json").content(objectMapper.writeValueAsString(dto))).andExpect(status().isOk()).andExpect(jsonPath("$.jobId").value(99));
    }

    @Test
    void saveJobDto_ShouldPropagateUnauthorizedAccessException_WhenServiceBlocksIDOR() {
        stubJwtSubject();
        stubCallerRoles("recruiter");
        JobDTO dto = new JobDTO();
        dto.setId(5L);
        dto.setTitle("Backend Engineer");
        dto.setCategoryId(1L);
        dto.setCompanyId(2L);
        dto.setEmploymentType(List.of("FULL_TIME"));
        dto.setLocation(List.of("Hyderabad"));
        doThrow(new UnauthorizedAccessException("Caller does not own this job")).when(jobService).saveJob(any(JobDTO.class), eq(CALLER_ID));
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> mockMvc.perform(post("/category-fields/job").contentType("application/json").content(objectMapper.writeValueAsString(dto))));
    }

    // ---------- saveJob / activateJob / deactivateJob / deleteJob --
    // Priority-1 fix: these previously had no role check at all, only an
    // ownership check once a job already existed -- meaning any
    // authenticated user of any role could create a brand-new job and
    // become its "owner". Each mutating endpoint now requires the caller's
    // JWT to carry the Keycloak "recruiter" realm role before the service
    // is ever called.

    @Test
    void saveJobDto_ShouldBlockAndNeverCallService_WhenCallerIsNotRecruiter() {
        stubJwtSubject();
        stubCallerRoles("job_seeker");
        JobDTO dto = new JobDTO();
        dto.setTitle("Backend Engineer");
        dto.setCategoryId(1L);
        dto.setCompanyId(2L);
        dto.setEmploymentType(List.of("FULL_TIME"));
        dto.setLocation(List.of("Hyderabad"));
        // UnauthorizedAccessException maps to HTTP 403 via GlobalExceptionHandler
        // in the real app; this standalone MockMvc setup has no
        // @ControllerAdvice registered, so it propagates as a raw
        // exception here -- same pattern the existing IDOR tests below use.
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> mockMvc.perform(post("/category-fields/job").contentType("application/json").content(objectMapper.writeValueAsString(dto))));
        verify(jobService, never()).saveJob(any(JobDTO.class), anyString());
    }

    @Test
    void saveJobDto_ShouldBlock_WhenCallerHasNoRolesAtAll() {
        stubJwtSubject();
        when(mockJwt.getClaim("realm_access")).thenReturn(null);
        JobDTO dto = new JobDTO();
        dto.setTitle("Backend Engineer");
        dto.setCategoryId(1L);
        dto.setCompanyId(2L);
        dto.setEmploymentType(List.of("FULL_TIME"));
        dto.setLocation(List.of("Hyderabad"));
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> mockMvc.perform(post("/category-fields/job").contentType("application/json").content(objectMapper.writeValueAsString(dto))));
        verify(jobService, never()).saveJob(any(JobDTO.class), anyString());
    }
    // ---------- saveJobDynamicData ----------

    @Test
    void saveJobDynamicData_ShouldReturnOk() throws Exception {
        stubJwtSubject();
        JobDynamicRequirementDTO dto = new JobDynamicRequirementDTO();
        dto.setJobId(1L);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("skills", "[1,2]");
        dto.setDynamicFields(fields);
        doNothing().when(jobService).saveJobDynamicRequirements(any(JobDynamicRequirementDTO.class), eq(CALLER_ID));
        mockMvc.perform(post("/category-fields/job-dynamic-data").contentType("application/json").content(objectMapper.writeValueAsString(dto))).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void getJobDynamicDataDisplay_ShouldReturnMap() throws Exception {
        when(jobService.getJobDynamicRequirementsDisplay(1L)).thenReturn(Map.of("skills", List.of("Java")));
        mockMvc.perform(get("/category-fields/job-dynamic-data-display/1")).andExpect(status().isOk()).andExpect(jsonPath("$.skills[0]").value("Java"));
    }

    @Test
    void getJobDynamicData_ShouldReturnMap() throws Exception {
        when(jobService.getJobDynamicRequirements(1L)).thenReturn(Map.of("skills", List.of(1L, 2L)));
        mockMvc.perform(get("/category-fields/job-dynamic-data/1")).andExpect(status().isOk());
    }

    @Test
    void getJobs_ShouldReturnRecruiterJobs() throws Exception {
        stubJwtSubject();
        when(jobService.getJobs(CALLER_ID)).thenReturn(List.of(new Job()));
        mockMvc.perform(get("/category-fields/recruiter-jobs")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getJob_ShouldReturnJob() throws Exception {
        Job job = new Job();
        job.setId(1L);
        when(jobService.getJob(1L)).thenReturn(job);
        mockMvc.perform(get("/category-fields/job/1")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void getJobCount_ShouldReturnCount() throws Exception {
        stubJwtSubject();
        when(jobService.getJobCount(CALLER_ID)).thenReturn(3L);
        mockMvc.perform(get("/category-fields/job-count")).andExpect(status().isOk()).andExpect(jsonPath("$.count").value(3));
    }

    @Test
    void getApplicantsCount_ShouldReturnCount() throws Exception {
        stubJwtSubject();
        when(jobApplicationService.getApplicantsCount(CALLER_ID)).thenReturn(7L);
        mockMvc.perform(get("/category-fields/applicants-count")).andExpect(status().isOk()).andExpect(jsonPath("$.count").value(7));
    }

    @Test
    void getMatchingCandidates_ShouldReturnList_WithQueryParams() throws Exception {
        stubJwtSubject();
        when(candidateMatchingService.getMatchingCandidates(eq(CALLER_ID), eq(5L), anyList(), anyList(), eq("2-5"), eq("LAST_7_DAYS"), eq(3L), isNull(), isNull(), isNull(), isNull(), eq(0), eq(10))).thenReturn(List.of(Map.of("id", 1L)));
        mockMvc.perform(get("/category-fields/matching-candidates").param("jobId", "5").param("skills", "Java", "Spring").param("locations", "Hyderabad").param("experienceRange", "2-5").param("profileUpdated", "LAST_7_DAYS").param("noticePeriodId", "3").param("page", "0").param("size", "10")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getMatchingCandidates_ShouldUseDefaultPaging_WhenNotProvided() throws Exception {
        stubJwtSubject();
        when(candidateMatchingService.getMatchingCandidates(eq(CALLER_ID), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(0), eq(10))).thenReturn(List.of());
        mockMvc.perform(get("/category-fields/matching-candidates")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getMatchingCandidates_ShouldPassSalaryRange_WhenProvided() throws Exception {
        stubJwtSubject();
        when(candidateMatchingService.getMatchingCandidates(eq(CALLER_ID), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(30000L), eq(60000L), isNull(), eq(0), eq(10))).thenReturn(List.of(Map.of("id", 1L)));
        mockMvc.perform(get("/category-fields/matching-candidates").param("minSalary", "30000").param("maxSalary", "60000")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getMatchingCandidates_ShouldPassEmploymentType_WhenProvided() throws Exception {
        stubJwtSubject();
        when(candidateMatchingService.getMatchingCandidates(eq(CALLER_ID), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(List.of("FULL_TIME", "CONTRACT")), eq(0), eq(10))).thenReturn(List.of(Map.of("id", 1L)));
        mockMvc.perform(get("/category-fields/matching-candidates").param("employmentType", "FULL_TIME", "CONTRACT")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getAppliedJobs_ShouldReturnList() throws Exception {
        stubJwtSubject();
        when(jobApplicationService.getAppliedJobs(CALLER_ID)).thenReturn(List.of(new JobApplication()));
        mockMvc.perform(get("/category-fields/applied-jobs")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getApplicants_ShouldReturnList() throws Exception {
        stubJwtSubject();
        when(jobApplicationService.getApplicants(1L, CALLER_ID)).thenReturn(List.of(new JobApplication()));
        mockMvc.perform(get("/category-fields/job-applicants/1")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getApplicants_ShouldPropagateUnauthorizedAccessException_WhenNotOwner() {
        stubJwtSubject();
        doThrow(new UnauthorizedAccessException("Caller does not own this job")).when(jobApplicationService).getApplicants(1L, CALLER_ID);
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> mockMvc.perform(get("/category-fields/job-applicants/1")));
    }

    @Test
    void activateJob_ShouldReturnOk_WhenCallerIsRecruiter() throws Exception {
        stubJwtSubject();
        stubCallerRoles("recruiter");
        doNothing().when(jobService).activateJob(1L, CALLER_ID);
        mockMvc.perform(put("/category-fields/job/activate/1")).andExpect(status().isOk()).andExpect(jsonPath("$.message").value("Job Activated Successfully"));
    }

    @Test
    void activateJob_ShouldBlock_WhenCallerIsNotRecruiter() {
        stubJwtSubject();
        stubCallerRoles("job_seeker");
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> mockMvc.perform(put("/category-fields/job/activate/1")));
        verify(jobService, never()).activateJob(anyLong(), anyString());
    }

    @Test
    void deactivateJob_ShouldReturnOk_WhenCallerIsRecruiter() throws Exception {
        stubJwtSubject();
        stubCallerRoles("recruiter");
        doNothing().when(jobService).deactivateJob(1L, CALLER_ID);
        mockMvc.perform(put("/category-fields/job/deactivate/1")).andExpect(status().isOk()).andExpect(jsonPath("$.message").value("Job Deactivated Successfully"));
    }

    @Test
    void deactivateJob_ShouldBlock_WhenCallerIsNotRecruiter() {
        stubJwtSubject();
        stubCallerRoles("job_seeker");
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> mockMvc.perform(put("/category-fields/job/deactivate/1")));
        verify(jobService, never()).deactivateJob(anyLong(), anyString());
    }

    @Test
    void deleteJob_ShouldReturnOk_WhenCallerIsRecruiter() throws Exception {
        stubJwtSubject();
        stubCallerRoles("recruiter");
        doNothing().when(jobService).deleteJob(1L, CALLER_ID);
        mockMvc.perform(delete("/category-fields/job/1")).andExpect(status().isOk()).andExpect(jsonPath("$.message").value("Job Deleted Successfully"));
    }

    @Test
    void deleteJob_ShouldBlock_WhenCallerIsNotRecruiter() {
        stubJwtSubject();
        stubCallerRoles("aspirant");
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> mockMvc.perform(delete("/category-fields/job/1")));
        verify(jobService, never()).deleteJob(anyLong(), anyString());
    }

    @Test
    void deleteJob_ShouldReturnOk_WhenRecruiterRoleIsPresentAlongsideOtherKeycloakRoles() throws Exception {
        // Keycloak's realm_access.roles list always carries extra built-in
        // entries (offline_access, uma_authorization, default-roles-...)
        // regardless of the app role -- verifyCallerHasRole must match by
        // presence, not by the list being exactly one role.
        stubJwtSubject();
        stubCallerRoles("recruiter", "offline_access", "uma_authorization");
        doNothing().when(jobService).deleteJob(1L, CALLER_ID);
        mockMvc.perform(delete("/category-fields/job/1")).andExpect(status().isOk());
    }

    @Test
    void updateProfileStatus_ShouldReturnOk() throws Exception {
        stubJwtSubject();
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_job_seeker");
        dto.setActive(true);
        doNothing().when(profileStatusService).updateProfileStatus(eq(CALLER_ID), any(ProfileStatusDTO.class));
        mockMvc.perform(put("/category-fields/profile/status").contentType("application/json").content(objectMapper.writeValueAsString(dto))).andExpect(status().isOk()).andExpect(jsonPath("$.message").value("Profile Status Updated Successfully"));
    }

    @Test
    void getCandidateProfile_ShouldReturnMap() throws Exception {
        stubJwtSubject();
        when(candidateMatchingService.getCandidateProfile(1L, CALLER_ID)).thenReturn(Map.of("id", 1L, "contactUnlocked", false));
        mockMvc.perform(get("/category-fields/candidate-profile/1")).andExpect(status().isOk()).andExpect(jsonPath("$.contactUnlocked").value(false));
    }

    @Test
    void getSelectedCategory_ShouldReturnSkillId() throws Exception {
        stubJwtSubject();
        when(jobSeekerDynamicDataService.getSelectedCategory("u1", CALLER_ID)).thenReturn(7L);
        mockMvc.perform(get("/category-fields/selected-category/u1")).andExpect(status().isOk()).andExpect(content().string("7"));
    }

    @Test
    void getSelectedCategory_ShouldReturnEmptyBody_WhenNull() throws Exception {
        stubJwtSubject();
        when(jobSeekerDynamicDataService.getSelectedCategory("u1", CALLER_ID)).thenReturn(null);
        mockMvc.perform(get("/category-fields/selected-category/u1")).andExpect(status().isOk());
    }

    @Test
    void applyJob_ShouldReturnResultString() throws Exception {
        stubJwtSubject();
        ApplyJobDTO dto = new ApplyJobDTO();
        dto.setJobId(5L);
        when(jobApplicationService.applyJob(5L, CALLER_ID)).thenReturn("Application Submitted Successfully");
        mockMvc.perform(post("/category-fields/apply-job").contentType("application/json").content(objectMapper.writeValueAsString(dto))).andExpect(status().isOk()).andExpect(content().string(containsJson("Application Submitted Successfully")));
    }

    private org.hamcrest.Matcher<String> containsJson(String value) {
        return org.hamcrest.Matchers.containsString(value);
    }

    @Test
    void getTeachingLevels_ShouldReturnAll() throws Exception {
        when(teachingLevelRepository.findAll()).thenReturn(List.of(new TeachingLevel()));
        mockMvc.perform(get("/category-fields/teaching-levels")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getCompanies_ShouldReturnAll_WhenNoSkillIdGiven() throws Exception {
        when(referenceDataService.getCompanies(null)).thenReturn(List.of(new Company()));
        mockMvc.perform(get("/category-fields/companies")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getCompanies_ShouldPassSkillId_WhenProvided() throws Exception {
        when(referenceDataService.getCompanies(7L)).thenReturn(List.of(new Company()));
        mockMvc.perform(get("/category-fields/companies").param("skillId", "7")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void createCompany_ShouldPassSkillId() throws Exception {
        CreateCompanyRequestDTO dto = new CreateCompanyRequestDTO();
        dto.setCompanyName("Apollo Hospitals");
        dto.setSkillId(7L);
        Company created = new Company();
        created.setCompanyName("Apollo Hospitals");
        created.setSkillId(7L);
        when(referenceDataService.createCompany("Apollo Hospitals", 7L)).thenReturn(created);
        mockMvc.perform(post("/category-fields/companies").contentType("application/json").content(objectMapper.writeValueAsString(dto))).andExpect(status().isOk()).andExpect(jsonPath("$.companyName").value("Apollo Hospitals"));
    }

    @Test
    void getNoticePeriods_ShouldReturnAll() throws Exception {
        when(referenceDataService.getNoticePeriods()).thenReturn(List.of(new NoticePeriod()));
        mockMvc.perform(get("/category-fields/notice-periods")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getLicenseTypes_ShouldReturnAll() throws Exception {
        when(referenceDataService.getLicenseTypes()).thenReturn(List.of(new LicenseType()));
        mockMvc.perform(get("/category-fields/license-types")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getVehicleTypes_ShouldReturnAll() throws Exception {
        when(referenceDataService.getVehicleTypes()).thenReturn(List.of(new VehicleType()));
        mockMvc.perform(get("/category-fields/vehicle-types")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getMedicalQualifications_ShouldReturnAll() throws Exception {
        when(referenceDataService.getMedicalQualifications()).thenReturn(List.of(new MedicalQualification()));
        mockMvc.perform(get("/category-fields/medical-qualifications")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getMedicalSpecializations_ShouldReturnAll() throws Exception {
        when(referenceDataService.getMedicalSecialization()).thenReturn(List.of(new MedicalSpecialization()));
        mockMvc.perform(get("/category-fields/medical-specializations")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getMachineExpertise_ShouldReturnAll() throws Exception {
        when(referenceDataService.getMachineExpertise()).thenReturn(List.of(new MachineExpertise()));
        mockMvc.perform(get("/category-fields/machine-expertise")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getQualityStandards_ShouldReturnAll() throws Exception {
        when(referenceDataService.getQualityStandards()).thenReturn(List.of(new QualityStandard()));
        mockMvc.perform(get("/category-fields/quality-standards")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getSafetyCertifications_ShouldReturnAll() throws Exception {
        when(referenceDataService.getSafetyCertifications()).thenReturn(List.of(new SafetyCertification()));
        mockMvc.perform(get("/category-fields/safety-certifications")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getProductionLineTypes_ShouldReturnAll() throws Exception {
        when(referenceDataService.getProductionLineTypes()).thenReturn(List.of(new ProductionLineType()));
        mockMvc.perform(get("/category-fields/production-line-types")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getSalesDomainExpertise_ShouldReturnAll() throws Exception {
        when(referenceDataService.getSalesDomainExpertise()).thenReturn(List.of(new SalesDomainExpertise()));
        mockMvc.perform(get("/category-fields/sales-domain-expertise")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getMarketingTools_ShouldReturnAll() throws Exception {
        when(referenceDataService.getMarketingTools()).thenReturn(List.of(new MarketingTool()));
        mockMvc.perform(get("/category-fields/marketing-tools")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getPreferredSalesTypes_ShouldReturnAll() throws Exception {
        when(referenceDataService.getPreferredSalesTypes()).thenReturn(List.of(new PreferredSalesType()));
        mockMvc.perform(get("/category-fields/preferred-sales-types")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getFinanceDomainExpertise_ShouldReturnAll() throws Exception {
        when(referenceDataService.getFinanceDomainExpertise()).thenReturn(List.of(new FinanceDomainExpertise()));
        mockMvc.perform(get("/category-fields/finance-domain-expertise")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getFinanceCertifications_ShouldReturnAll() throws Exception {
        when(referenceDataService.getFinanceCertifications()).thenReturn(List.of(new FinanceCertifications()));
        mockMvc.perform(get("/category-fields/finance-certifications")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getFinanceSoftware_ShouldReturnAll() throws Exception {
        when(referenceDataService.getFinanceSoftware()).thenReturn(List.of(new FinanceSoftware()));
        mockMvc.perform(get("/category-fields/finance-software")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getCompetitiveExams_ShouldReturnAll() throws Exception {
        when(referenceDataService.getCompetitiveExams()).thenReturn(List.of(new CompetitiveExams()));
        mockMvc.perform(get("/category-fields/competitive-exams")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getGovernmentJobCategories_ShouldReturnAll() throws Exception {
        when(referenceDataService.getGovernmentJobCategories()).thenReturn(List.of(new GovernmentJobCategory()));
        mockMvc.perform(get("/category-fields/government-job-categories")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getHospitalityDomains_ShouldReturnAll() throws Exception {
        when(referenceDataService.getHospitalityDomain()).thenReturn(List.of(new HospitalityDomain()));
        mockMvc.perform(get("/category-fields/hospitality-domains")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getHospitalityCertifications_ShouldReturnAll() throws Exception {
        when(referenceDataService.getHospitalityCertifications()).thenReturn(List.of(new HospitalityCertification()));
        mockMvc.perform(get("/category-fields/hospitality-certifications")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getAllJobs_ShouldReturnList_WithFilters() throws Exception {
        when(jobService.getAllJobs(eq("java"), anyList(), eq(List.of("FULL_TIME")), anyList(), eq("2-5"), eq("LAST_7_DAYS"), eq("50000-100000"), eq(List.of("REMOTE")), eq(1L), eq("u1"), eq(0), eq(10))).thenReturn(List.of(new JobSearchResponseDTO()));
        mockMvc.perform(get("/category-fields/all-jobs").param("searchText", "java").param("locations", "Hyderabad").param("employmentType", "FULL_TIME").param("skills", "Java").param("experienceRange", "2-5").param("postedDate", "LAST_7_DAYS").param("salaryRange", "50000-100000").param("workMode", "REMOTE").param("categoryId", "1").param("userId", "u1").param("page", "0").param("size", "10")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getAllJobs_ShouldUseDefaultPaging_WhenNoParamsGiven() throws Exception {
        when(jobService.getAllJobs(isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), eq(0), eq(10))).thenReturn(List.of());
        mockMvc.perform(get("/category-fields/all-jobs")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void saveJobBookmark_ShouldReturnResultString() throws Exception {
        stubJwtSubject();
        SaveJobDTO dto = new SaveJobDTO();
        dto.setUserId("u1");
        dto.setJobId("5");
        dto.setTitle("Backend Engineer");
        when(jobService.saveJob(any(SaveJobDTO.class), eq(CALLER_ID))).thenReturn("Job Saved Successfully");
        mockMvc.perform(post("/category-fields/save-job").contentType("application/json").content(objectMapper.writeValueAsString(dto))).andExpect(status().isOk()).andExpect(content().string(containsJson("Job Saved Successfully")));
    }

    @Test
    void getSavedJobs_ShouldReturnList() throws Exception {
        stubJwtSubject();
        when(jobService.getSavedJobs(CALLER_ID)).thenReturn(List.of(new SavedJob()));
        mockMvc.perform(get("/category-fields/saved-jobs")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void unsaveJob_ShouldReturnResultString() throws Exception {
        stubJwtSubject();
        when(jobService.unsaveJob("5", CALLER_ID)).thenReturn("Job Removed From Saved");
        mockMvc.perform(delete("/category-fields/saved-jobs/5")).andExpect(status().isOk()).andExpect(content().string(containsJson("Job Removed From Saved")));
    }

    @Test
    void unlockContact_ShouldReturnOk_WhenCallerMatchesRecruiter() throws Exception {
        stubJwtSubject();
        UnlockContactDTO dto = new UnlockContactDTO();
        dto.setRecruiterUserId(CALLER_ID);
        dto.setCandidateUserId("candidate-1");
        when(contactUnlockService.unlockContact(CALLER_ID, "candidate-1")).thenReturn("Contact Unlocked Successfully");
        mockMvc.perform(post("/category-fields/unlock-contact").contentType("application/json").content(objectMapper.writeValueAsString(dto))).andExpect(status().isOk()).andExpect(jsonPath("$.message").value("Contact Unlocked Successfully"));
    }

    @Test
    void unlockContact_ShouldThrowUnauthorizedAccessException_WhenCallerDoesNotMatchRecruiter() {
        stubJwtSubject();
        UnlockContactDTO dto = new UnlockContactDTO();
        dto.setRecruiterUserId("someone-else");
        dto.setCandidateUserId("candidate-1");
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> mockMvc.perform(post("/category-fields/unlock-contact").contentType("application/json").content(objectMapper.writeValueAsString(dto))));
        verify(contactUnlockService, never()).unlockContact(anyString(), anyString());
    }

    @Test
    void unlockContact_ShouldThrowUnauthorizedAccessException_WhenCallerSubjectIsNull() {
        when(mockJwt.getSubject()).thenReturn(null);
        UnlockContactDTO dto = new UnlockContactDTO();
        dto.setRecruiterUserId("recruiter-1");
        dto.setCandidateUserId("candidate-1");
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> mockMvc.perform(post("/category-fields/unlock-contact").contentType("application/json").content(objectMapper.writeValueAsString(dto))));
        verify(contactUnlockService, never()).unlockContact(anyString(), anyString());
    }

    @Test
    void isContactUnlocked_ShouldReturnBoolean() throws Exception {
        stubJwtSubject();
        when(contactUnlockService.isContactUnlocked(CALLER_ID, "candidate-1")).thenReturn(true);
        mockMvc.perform(get("/category-fields/contact-unlocked").param("candidateUserId", "candidate-1")).andExpect(status().isOk()).andExpect(content().string("true"));
    }

    @Test
    void createMasterValue_ShouldReturnId() throws Exception {
        MasterValueRequest request = new MasterValueRequest();
        request.setType("companies");
        request.setValue("Acme Corp");
        when(referenceDataService.createMasterValue(any(MasterValueRequest.class))).thenReturn(Map.of("id", 42L));
        mockMvc.perform(post("/category-fields/master-value").contentType("application/json").content(objectMapper.writeValueAsString(request))).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void shortlistCandidate_ShouldReturnResultString() throws Exception {
        stubJwtSubject();
        ShortListRequest request = new ShortListRequest();
        request.setCandidateUserId("candidate-1");
        when(shortlistService.shortlistCandidate(CALLER_ID, "candidate-1")).thenReturn("Candidate shortlisted successfully");
        mockMvc.perform(post("/category-fields/shortlist").contentType("application/json").content(objectMapper.writeValueAsString(request))).andExpect(status().isOk()).andExpect(content().string("Candidate shortlisted successfully"));
    }

    @Test
    void shortlistCandidate_ShouldIgnoreBodyRecruiterUserId_AndUseCallerInstead() throws Exception {
        stubJwtSubject();
        ShortListRequest request = new ShortListRequest();
        request.setRecruiterUserId("someone-else");
        request.setCandidateUserId("candidate-1");
        when(shortlistService.shortlistCandidate(CALLER_ID, "candidate-1")).thenReturn("Candidate shortlisted successfully");
        mockMvc.perform(post("/category-fields/shortlist").contentType("application/json").content(objectMapper.writeValueAsString(request))).andExpect(status().isOk());
        verify(shortlistService).shortlistCandidate(CALLER_ID, "candidate-1");
        verify(shortlistService, never()).shortlistCandidate(eq("someone-else"), anyString());
    }

    @Test
    void getShortlistedCount_ShouldReturnCount() throws Exception {
        stubJwtSubject();
        when(shortlistService.getShortlistedCount(CALLER_ID)).thenReturn(4L);
        mockMvc.perform(get("/category-fields/shortlisted-count")).andExpect(status().isOk()).andExpect(jsonPath("$.count").value(4));
    }

    @Test
    void getShortlistedCandidates_ShouldReturnList() throws Exception {
        stubJwtSubject();
        ShortlistedCandidateDTO dto = new ShortlistedCandidateDTO();
        dto.setUserId("candidate-1");
        dto.setFullName("Jane Doe");
        when(shortlistService.getShortlistedCandidates(CALLER_ID)).thenReturn(List.of(dto));
        mockMvc.perform(get("/category-fields/shortlisted")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].userId").value("candidate-1"));
    }

    @Test
    void removeShortlist_ShouldReturnResultString() throws Exception {
        stubJwtSubject();
        ShortListRequest request = new ShortListRequest();
        request.setCandidateUserId("candidate-1");
        when(shortlistService.removeShortlist(CALLER_ID, "candidate-1")).thenReturn("Shortlist removed successfully");
        mockMvc.perform(delete("/category-fields/remove-shortlist").contentType("application/json").content(objectMapper.writeValueAsString(request))).andExpect(status().isOk()).andExpect(content().string("Shortlist removed successfully"));
    }
}
