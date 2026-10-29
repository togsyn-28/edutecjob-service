package com.togsyn.tech.service;

import com.togsyn.tech.dto.JobDTO;
import com.togsyn.tech.dto.JobDynamicRequirementDTO;
import com.togsyn.tech.dto.JobSearchResponseDTO;
import com.togsyn.tech.dto.SaveJobDTO;
import com.togsyn.tech.entity.Job;
import com.togsyn.tech.entity.JobDynamicRequirement;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.SavedJob;
import com.togsyn.tech.entity.Skill;
import com.togsyn.tech.entity.SubSkill;
import com.togsyn.tech.exception.JobNotFoundException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.CompanyRepository;
import com.togsyn.tech.repo.JobApplicationRepository;
import com.togsyn.tech.repo.JobDynamicRequirementRepository;
import com.togsyn.tech.repo.JobRepository;
import com.togsyn.tech.repo.JobSeekerProfileRepository;
import com.togsyn.tech.repo.SavedJobRepository;
import com.togsyn.tech.repo.SkillRepository;
import com.togsyn.tech.repo.SubSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
class JobServiceTest {

    @Mock
    private JobRepository jobRepository;
    @Mock
    private JobDynamicRequirementRepository jobDynamicRequirementRepository;
    @Mock
    private JobSeekerProfileRepository jobSeekerProfileRepository;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private AdzunaService adzunaService;
    @Mock
    private JoobleService joobleService;
    @Mock
    private GreenhouseService greenhouseService;
    @Mock
    private LeverService leverService;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private SubSkillRepository subSkillRepository;
    @Mock
    private SavedJobRepository savedJobRepository;
    @Mock
    private DynamicFieldResolverService dynamicFieldResolverService;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    private JobService service;
    private static final String RECRUITER_ID = "recruiter-1";

    @BeforeEach
    void setUp() {
        service = new JobService(jobRepository, jobDynamicRequirementRepository, jobSeekerProfileRepository, skillRepository, adzunaService, joobleService, greenhouseService, leverService, companyRepository, subSkillRepository, savedJobRepository, dynamicFieldResolverService, jobApplicationRepository);
        ReflectionTestUtils.setField(service, "jobRepository", jobRepository);
        ReflectionTestUtils.setField(service, "jobDynamicRequirementRepository", jobDynamicRequirementRepository);
        ReflectionTestUtils.setField(service, "jobSeekerProfileRepository", jobSeekerProfileRepository);
        ReflectionTestUtils.setField(service, "skillRepository", skillRepository);
        ReflectionTestUtils.setField(service, "adzunaService", adzunaService);
        ReflectionTestUtils.setField(service, "joobleService", joobleService);
        ReflectionTestUtils.setField(service, "greenhouseService", greenhouseService);
        ReflectionTestUtils.setField(service, "leverService", leverService);
        ReflectionTestUtils.setField(service, "companyRepository", companyRepository);
        ReflectionTestUtils.setField(service, "subSkillRepository", subSkillRepository);
        ReflectionTestUtils.setField(service, "savedJobRepository", savedJobRepository);
        ReflectionTestUtils.setField(service, "dynamicFieldResolverService", dynamicFieldResolverService);
        ReflectionTestUtils.setField(service, "jobApplicationRepository", jobApplicationRepository);
    }

    private SubSkill buildSubSkill(Long id, String name) {
        SubSkill s = new SubSkill();
        s.setId(id);
        s.setName(name);
        return s;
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
    void saveJobDto_ShouldJoinMultipleEmploymentTypes_IntoSemicolonSeparatedColumn() {
        JobDTO dto = new JobDTO();
        dto.setTitle("Backend Engineer");
        dto.setCategoryId(1L);
        dto.setCompanyId(2L);
        dto.setEmploymentType(List.of("Full Time", "Part Time"));
        when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));
        service.saveJob(dto, RECRUITER_ID);
        ArgumentCaptor<Job> captor = ArgumentCaptor.forClass(Job.class);
        verify(jobRepository).save(captor.capture());
        assertThat(captor.getValue().getEmploymentType()).isEqualTo("Full Time;Part Time");
    }

    @Test
    void saveJobDto_ShouldJoinMultipleLocations_IntoSemicolonSeparatedColumn() {
        // Uses comma-containing city display strings deliberately — this is
        // exactly the case that broke when "," was used as the join
        // delimiter (VULN: location values collided with the delimiter).
        JobDTO dto = new JobDTO();
        dto.setTitle("Backend Engineer");
        dto.setCategoryId(1L);
        dto.setCompanyId(2L);
        dto.setEmploymentType(List.of("Full Time"));
        dto.setLocation(List.of("Hyderabad, Telangana, India", "Bangalore, Karnataka, India", "Remote"));
        when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));
        service.saveJob(dto, RECRUITER_ID);
        ArgumentCaptor<Job> captor = ArgumentCaptor.forClass(Job.class);
        verify(jobRepository).save(captor.capture());
        assertThat(captor.getValue().getLocation()).isEqualTo("Hyderabad, Telangana, India;Bangalore, Karnataka, India;Remote");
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
    // ---------- deleteJob ----------

    @Test
    void deleteJob_ShouldCascadeDeleteDynamicRequirementsAndApplications_WhenCallerOwnsJob() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        service.deleteJob(5L, RECRUITER_ID);
        verify(jobDynamicRequirementRepository).deleteByJobId(5L);
        verify(jobApplicationRepository).deleteByJob_Id(5L);
        verify(jobRepository).delete(job);
    }

    @Test
    void deleteJob_ShouldThrowUnauthorizedAccessException_WhenCallerDoesNotOwnJob() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId("someone-else");
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        assertThrows(UnauthorizedAccessException.class, () -> service.deleteJob(5L, RECRUITER_ID));
        verify(jobRepository, never()).delete(any());
    }

    @Test
    void deleteJob_ShouldThrowJobNotFoundException_WhenJobDoesNotExist() {
        when(jobRepository.findById(5L)).thenReturn(Optional.empty());
        assertThrows(JobNotFoundException.class, () -> service.deleteJob(5L, RECRUITER_ID));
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
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, null, null, null, null, null, null, 0, 10);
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
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenThrow(new RuntimeException("Adzuna down"));
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, null, null, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
    }

    @Test
    void getAllJobs_ShouldReturnLocalJobsFirst_ThenAdzunaJobs_ThenJoobleJobs() {
        Job localJob = new Job();
        localJob.setId(1L);
        localJob.setTitle("Java Developer");
        localJob.setCategoryId(1L);
        localJob.setCreatedAt(LocalDateTime.now());
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(localJob));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());

        JobSearchResponseDTO adzunaJob = new JobSearchResponseDTO();
        adzunaJob.setJobId("adzuna-1");
        adzunaJob.setExternalJob(true);
        adzunaJob.setSource("ADZUNA");
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of(adzunaJob));

        JobSearchResponseDTO joobleJob = new JobSearchResponseDTO();
        joobleJob.setJobId("jooble-1");
        joobleJob.setExternalJob(true);
        joobleJob.setSource("JOOBLE");
        when(joobleService.getJobs(anyString(), anyString())).thenReturn(List.of(joobleJob));

        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, null, null, null, null, null, null, 0, 10);

        assertThat(result).hasSize(3);
        assertThat(result.get(0).getExternalJob()).isFalse(); // in-house always first
        assertThat(result.get(1).getSource()).isEqualTo("ADZUNA");
        assertThat(result.get(2).getSource()).isEqualTo("JOOBLE");
    }

    @Test
    void getAllJobs_ShouldContinueWithLocalAndAdzuna_WhenJoobleThrows() {
        Job localJob = new Job();
        localJob.setId(1L);
        localJob.setTitle("Java Developer");
        localJob.setCreatedAt(LocalDateTime.now());
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(localJob));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());
        when(joobleService.getJobs(anyString(), anyString())).thenThrow(new RuntimeException("Jooble down"));
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, null, null, null, null, null, null, 0, 10);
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
        List<JobSearchResponseDTO> result = service.getAllJobs("java", null, null, null, null, null, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("Java Developer");
    }

    @Test
    void getAllJobs_ShouldNotReapplyTitleSubstringFilter_ToAdzunaOrJoobleResults() {
        // Adzuna/Jooble already did their own (broader, relevance-based)
        // search server-side for this exact term -- re-checking for a
        // literal title substring client-side was discarding real,
        // genuinely relevant results (confirmed live: Adzuna matching
        // "Electrical Design Engineer" for a search of "electrician").
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());
        JobSearchResponseDTO adzunaJob = new JobSearchResponseDTO();
        adzunaJob.setTitle("Electrical Design Engineer");
        adzunaJob.setSource("ADZUNA");
        adzunaJob.setExternalJob(true);
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of(adzunaJob));
        JobSearchResponseDTO joobleJob = new JobSearchResponseDTO();
        joobleJob.setTitle("Site Electrical Supervisor");
        joobleJob.setSource("JOOBLE");
        joobleJob.setExternalJob(true);
        when(joobleService.getJobs(anyString(), anyString())).thenReturn(List.of(joobleJob));

        List<JobSearchResponseDTO> result = service.getAllJobs("electrician", null, null, null, null, null, null, null, null, null, 0, 10);

        assertThat(result).extracting(JobSearchResponseDTO::getTitle)
                .containsExactlyInAnyOrder("Electrical Design Engineer", "Site Electrical Supervisor");
    }

    @Test
    void getAllJobs_ShouldStillApplyTitleSubstringFilter_ToGreenhouseLeverAndLocalResults() {
        // Greenhouse/Lever have no search of their own -- they return every
        // job every time, so the client-side title check is their only
        // narrowing mechanism and must stay strict for them.
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());
        when(joobleService.getJobs(anyString(), anyString())).thenReturn(List.of());
        JobSearchResponseDTO matchingGreenhouse = new JobSearchResponseDTO();
        matchingGreenhouse.setTitle("Electrician Apprentice");
        matchingGreenhouse.setSource("GREENHOUSE");
        matchingGreenhouse.setExternalJob(true);
        JobSearchResponseDTO nonMatchingGreenhouse = new JobSearchResponseDTO();
        nonMatchingGreenhouse.setTitle("Software Engineer");
        nonMatchingGreenhouse.setSource("GREENHOUSE");
        nonMatchingGreenhouse.setExternalJob(true);
        when(greenhouseService.getJobs()).thenReturn(List.of(matchingGreenhouse, nonMatchingGreenhouse));

        List<JobSearchResponseDTO> result = service.getAllJobs("electrician", null, null, null, null, null, null, null, null, null, 0, 10);

        assertThat(result).extracting(JobSearchResponseDTO::getTitle).containsExactly("Electrician Apprentice");
    }

    @Test
    void getAllJobs_ShouldReturnEmptyList_WhenPageStartExceedsResultSize() {
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, null, null, null, null, null, null, 5, 10);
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
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, null, null, "30000-70000", null, null, null, 0, 10);
        assertThat(result).hasSize(1);
    }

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
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, List.of("java"), null, null, null, null, null, null, 0, 10);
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
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, List.of("spring"), null, null, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
        verify(subSkillRepository, never()).findById(argThat(id -> id != 2L));
    }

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
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, "0-6", null, null, null, null, null, 0, 10);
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
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, "20-30", null, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobId()).isEqualTo("ext-1");
    }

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
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, null, "TODAY", null, null, null, null, 0, 10);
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
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, null, "LAST_7_DAYS", null, null, null, null, 0, 10);
        assertThat(result).isEmpty();
    }

    @Test
    void getAllJobs_ShouldMatchJob_WhenAnyOfItsOwnMultipleEmploymentTypesMatchesRequested() {
        // A job posted with multiple employment types ("Full Time;Contract")
        // must match a search for just one of those, not require an exact
        // full-string match against the whole semicolon-joined column.
        Job multiType = new Job();
        multiType.setId(1L);
        multiType.setTitle("Flexible Job");
        multiType.setEmploymentType("Full Time;Contract");
        multiType.setCreatedAt(LocalDateTime.now());
        Job partTimeOnly = new Job();
        partTimeOnly.setId(2L);
        partTimeOnly.setTitle("PT Job");
        partTimeOnly.setEmploymentType("Part Time");
        partTimeOnly.setCreatedAt(LocalDateTime.now());
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(multiType, partTimeOnly));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, List.of("Contract"), null, null, null, null, null, null, null, 0, 10);
        assertThat(result).extracting(JobSearchResponseDTO::getJobId).containsExactly("1");
        assertThat(result.get(0).getEmploymentType()).containsExactly("Full Time", "Contract");
    }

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
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, List.of("FULL_TIME"), null, null, null, null, null, null, null, 0, 10);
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
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, null, null, null, List.of("REMOTE"), null, null, 0, 10);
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
        List<JobSearchResponseDTO> result = service.getAllJobs(null, List.of("Hyderabad"), null, null, null, null, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getJobId()).isEqualTo("1");
    }

    @Test
    void getAllJobs_ShouldMatchJob_WhenAnyOfItsOwnMultipleLocationsMatchesRequested() {
        // A job posted for multiple locations ("Hyderabad, Telangana, India;
        // Bangalore, Karnataka, India") must match a search for just one of
        // those, not require an exact full-string match against the whole
        // semicolon-joined column. Uses comma-containing city display
        // strings deliberately, since that's exactly what broke with "," as
        // the join delimiter.
        Job multiLocation = new Job();
        multiLocation.setId(1L);
        multiLocation.setTitle("Multi-city Job");
        multiLocation.setLocation("Hyderabad, Telangana, India;Bangalore, Karnataka, India");
        multiLocation.setCreatedAt(LocalDateTime.now());
        Job mumbaiOnly = new Job();
        mumbaiOnly.setId(2L);
        mumbaiOnly.setTitle("Mumbai Job");
        mumbaiOnly.setLocation("Mumbai");
        mumbaiOnly.setCreatedAt(LocalDateTime.now());
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(multiLocation, mumbaiOnly));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());
        List<JobSearchResponseDTO> result = service.getAllJobs(null, List.of("Bangalore"), null, null, null, null, null, null, null, null, 0, 10);
        assertThat(result).extracting(JobSearchResponseDTO::getJobId).containsExactly("1");
        assertThat(result.get(0).getLocation()).containsExactly("Hyderabad, Telangana, India", "Bangalore, Karnataka, India");
    }

    @Test
    void getAllJobs_ShouldStillApplyCategoryFilter_WhenCombinedWithAnotherFilter() {
        // Regression guard: categoryId used to only be applied when it was
        // the ONLY filter in play — combining it with e.g. searchText
        // silently dropped the category restriction entirely.
        Job itJob = new Job();
        itJob.setId(1L);
        itJob.setTitle("Java Developer");
        itJob.setCategoryId(1L);
        itJob.setCreatedAt(LocalDateTime.now());
        Job salesJob = new Job();
        salesJob.setId(2L);
        salesJob.setTitle("Java Sales Executive");
        salesJob.setCategoryId(2L);
        salesJob.setCreatedAt(LocalDateTime.now());
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(itJob, salesJob));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());
        List<JobSearchResponseDTO> result = service.getAllJobs("java", null, null, null, null, null, null, null, 1L, null, 0, 10);
        assertThat(result).extracting(JobSearchResponseDTO::getJobId).containsExactly("1");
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
    // ---------- getJobCount / getJobs(String) ----------

    @Test
    void getJobCount_ShouldReturnCount() {
        when(jobRepository.countByCreatedByUserId(RECRUITER_ID)).thenReturn(4L);
        assertThat(service.getJobCount(RECRUITER_ID)).isEqualTo(4L);
    }

    @Test
    void getJobs_ShouldExcludeJobsWithBlankOrNullTitle() {
        Job validJob = new Job();
        validJob.setTitle("Backend Engineer");
        Job blankTitleJob = new Job();
        blankTitleJob.setTitle("   ");
        Job nullTitleJob = new Job();
        nullTitleJob.setTitle(null);
        when(jobRepository.findByCreatedByUserIdOrderByCreatedAtDesc(RECRUITER_ID)).thenReturn(List.of(validJob, blankTitleJob, nullTitleJob));
        List<Job> result = service.getJobs(RECRUITER_ID);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("Backend Engineer");
    }
    // ---------- saveJob (bookmark) / getSavedJobs ----------

    @Test
    void saveJobBookmark_ShouldSave_WhenNotAlreadySaved() {
        SaveJobDTO dto = new SaveJobDTO();
        dto.setUserId("someone-else");
        dto.setJobId("5");
        when(savedJobRepository.existsByUserIdAndJobId("u1", "5")).thenReturn(false);
        String result = service.saveJob(dto, "u1");
        assertThat(result).isEqualTo("Job Saved Successfully");
        ArgumentCaptor<SavedJob> captor = ArgumentCaptor.forClass(SavedJob.class);
        verify(savedJobRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).as("bookmark must be saved under the caller's id, not the body's userId").isEqualTo("u1");
    }

    @Test
    void saveJobBookmark_ShouldReturnAlreadySaved_WhenDuplicate() {
        SaveJobDTO dto = new SaveJobDTO();
        dto.setUserId("u1");
        dto.setJobId("5");
        when(savedJobRepository.existsByUserIdAndJobId("u1", "5")).thenReturn(true);
        String result = service.saveJob(dto, "u1");
        assertThat(result).isEqualTo("Job Already Saved");
        verify(savedJobRepository, never()).save(any());
    }

    @Test
    void getSavedJobs_ShouldReturnList() {
        when(savedJobRepository.findByUserId("u1")).thenReturn(List.of(new SavedJob()));
        assertThat(service.getSavedJobs("u1")).hasSize(1);
    }

    @Test
    void unsaveJob_ShouldDeleteBookmark_ForCallerAndJobId() {
        String result = service.unsaveJob("5", "u1");
        assertThat(result).isEqualTo("Job Removed From Saved");
        verify(savedJobRepository).deleteByUserIdAndJobId("u1", "5");
    }

    @Test
    void getAllJobs_ShouldMatchAnyOfMultipleEmploymentTypes() {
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
        Job contract = new Job();
        contract.setId(3L);
        contract.setTitle("Contract Job");
        contract.setEmploymentType("CONTRACT");
        contract.setCreatedAt(LocalDateTime.now());
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(fullTime, partTime, contract));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, List.of("FULL_TIME", "CONTRACT"), null, null, null, null, null, null, null, 0, 10);
        assertThat(result).extracting(JobSearchResponseDTO::getJobId).containsExactlyInAnyOrder("1", "3");
    }

    @Test
    void getAllJobs_ShouldMatchAnyOfMultipleWorkModes() {
        Job remote = new Job();
        remote.setId(1L);
        remote.setTitle("Remote Job");
        remote.setWorkMode("REMOTE");
        remote.setCreatedAt(LocalDateTime.now());
        Job hybrid = new Job();
        hybrid.setId(2L);
        hybrid.setTitle("Hybrid Job");
        hybrid.setWorkMode("HYBRID");
        hybrid.setCreatedAt(LocalDateTime.now());
        Job onsite = new Job();
        onsite.setId(3L);
        onsite.setTitle("Onsite Job");
        onsite.setWorkMode("ONSITE");
        onsite.setCreatedAt(LocalDateTime.now());
        when(jobRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(remote, hybrid, onsite));
        when(companyRepository.findById(any())).thenReturn(Optional.empty());
        when(adzunaService.getJobs(anyString(), anyString(), any())).thenReturn(List.of());
        List<JobSearchResponseDTO> result = service.getAllJobs(null, null, null, null, null, null, null, List.of("REMOTE", "HYBRID"), null, null, 0, 10);
        assertThat(result).extracting(JobSearchResponseDTO::getJobId).containsExactlyInAnyOrder("1", "2");
    }

    // ---------- saveJobDynamicRequirements ----------

    @Test
    void saveJobDynamicRequirements_ShouldDeleteExistingAndSaveNewEntries_WhenCallerOwnsJob() {
        JobDynamicRequirementDTO dto = new JobDynamicRequirementDTO();
        dto.setJobId(5L);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("skills", "[1,2]");
        fields.put("noticePeriod", "3");
        dto.setDynamicFields(fields);
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        service.saveJobDynamicRequirements(dto, RECRUITER_ID);
        verify(jobDynamicRequirementRepository).deleteByJobId(5L);
        ArgumentCaptor<JobDynamicRequirement> captor = ArgumentCaptor.forClass(JobDynamicRequirement.class);
        verify(jobDynamicRequirementRepository, times(2)).save(captor.capture());
        List<JobDynamicRequirement> saved = captor.getAllValues();
        assertThat(saved).anyMatch(r -> "skills".equals(r.getFieldKey()) && "[1,2]".equals(r.getFieldValue()));
        assertThat(saved).anyMatch(r -> "noticePeriod".equals(r.getFieldKey()) && "3".equals(r.getFieldValue()));
    }

    @Test
    void saveJobDynamicRequirements_ShouldThrowUnauthorizedAccessException_WhenCallerDoesNotOwnJob() {
        JobDynamicRequirementDTO dto = new JobDynamicRequirementDTO();
        dto.setJobId(5L);
        dto.setDynamicFields(new LinkedHashMap<>());
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId("someone-else");
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        assertThrows(UnauthorizedAccessException.class, () -> service.saveJobDynamicRequirements(dto, RECRUITER_ID));
        verify(jobDynamicRequirementRepository, never()).deleteByJobId(any());
    }

    @Test
    void saveJobDynamicRequirements_ShouldThrowJobNotFoundException_WhenJobMissing() {
        JobDynamicRequirementDTO dto = new JobDynamicRequirementDTO();
        dto.setJobId(5L);
        dto.setDynamicFields(new LinkedHashMap<>());
        when(jobRepository.findById(5L)).thenReturn(Optional.empty());
        assertThrows(JobNotFoundException.class, () -> service.saveJobDynamicRequirements(dto, RECRUITER_ID));
    }
    // ---------- getJobDynamicRequirements ----------

    @Test
    @SuppressWarnings("unchecked")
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
    // ---------- getJobDynamicRequirementsDisplay — thin wrapper over DynamicFieldResolverService ----------

    @Test
    void getJobDynamicRequirementsDisplay_ShouldFetchRawFieldsAndDelegateToResolver() {
        JobDynamicRequirement req = new JobDynamicRequirement();
        req.setFieldKey("currentCompany");
        req.setFieldValue("7");
        when(jobDynamicRequirementRepository.findByJobId(5L)).thenReturn(List.of(req));
        Map<String, Object> canned = Map.of("currentCompany", "Acme Corp");
        when(dynamicFieldResolverService.resolveDynamicFieldsForDisplay(anyMap())).thenReturn(canned);
        Map<String, Object> result = service.getJobDynamicRequirementsDisplay(5L);
        assertThat(result).isEqualTo(canned);
        ArgumentCaptor<Map<String, String>> captor = ArgumentCaptor.forClass(Map.class);
        verify(dynamicFieldResolverService).resolveDynamicFieldsForDisplay(captor.capture());
        assertThat(captor.getValue()).containsEntry("currentCompany", "7");
    }
}
