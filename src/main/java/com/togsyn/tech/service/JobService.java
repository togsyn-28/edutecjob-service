package com.togsyn.tech.service;

import com.togsyn.tech.dto.JobDTO;
import com.togsyn.tech.dto.JobDynamicRequirementDTO;
import com.togsyn.tech.dto.JobSearchResponseDTO;
import com.togsyn.tech.dto.SaveJobDTO;
import com.togsyn.tech.entity.Company;
import com.togsyn.tech.entity.Job;
import com.togsyn.tech.entity.JobDynamicRequirement;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.SavedJob;
import com.togsyn.tech.entity.Skill;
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
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobService {

    private final JobRepository jobRepository;
    private final JobDynamicRequirementRepository jobDynamicRequirementRepository;
    private final JobSeekerProfileRepository jobSeekerProfileRepository;
    private final SkillRepository skillRepository;
    private final AdzunaService adzunaService;
    private final JoobleService joobleService;
    private final GreenhouseService greenhouseService;
    private final LeverService leverService;
    private final CompanyRepository companyRepository;
    private final SubSkillRepository subSkillRepository;
    private final SavedJobRepository savedJobRepository;
    private final DynamicFieldResolverService dynamicFieldResolverService;
    private final JobApplicationRepository jobApplicationRepository;

    @Transactional
    public void saveJobDynamicRequirements(JobDynamicRequirementDTO dto, String callerUserId) {
        log.info("Saving job dynamic requirements :: caller={} jobId={}", callerUserId, dto.getJobId());
        Job job = jobRepository.findById(dto.getJobId()).orElseThrow(() -> {
            log.warn("Job not found for dynamic requirements save :: caller={} jobId={}", callerUserId, dto.getJobId());
            return new JobNotFoundException("Job not found: " + dto.getJobId());
        });
        if (!job.getCreatedByUserId().equals(callerUserId)) {
            log.warn("Blocked IDOR attempt on job dynamic requirements save :: caller={} job={} owner={}", callerUserId, dto.getJobId(), job.getCreatedByUserId());
            throw new UnauthorizedAccessException("Caller does not own this job");
        }
        jobDynamicRequirementRepository.deleteByJobId(dto.getJobId());
        for (Map.Entry<String, Object> entry : dto.getDynamicFields().entrySet()) {
            JobDynamicRequirement data = new JobDynamicRequirement();
            data.setJobId(dto.getJobId());
            data.setFieldKey(entry.getKey());
            data.setFieldValue(String.valueOf(entry.getValue()));
            jobDynamicRequirementRepository.save(data);
        }
        log.info("Job dynamic requirements saved successfully :: jobId={}", dto.getJobId());
    }

    @Transactional
    public Long saveJob(JobDTO dto, String callerUserId) {
        log.info("Saving job :: caller={} jobId={}", callerUserId, dto.getId());
        boolean isNewPosting = dto.getId() == null;
        Job job;
        if (dto.getId() != null) {
            job = jobRepository.findById(dto.getId()).orElseThrow(() -> {
                log.warn("Job not found for update :: caller={} jobId={}", callerUserId, dto.getId());
                return new JobNotFoundException("Job not found: " + dto.getId());
            });
            if (!job.getCreatedByUserId().equals(callerUserId)) {
                log.warn("Blocked IDOR attempt on job save :: caller={} job={} owner={}", callerUserId, dto.getId(), job.getCreatedByUserId());
                throw new UnauthorizedAccessException("Caller does not own this job");
            }
        } else {
            job = new Job();
            job.setCreatedAt(LocalDateTime.now());
            job.setCreatedByUserId(callerUserId);
            job.setActive(true);
        }
        job.setTitle(dto.getTitle());
        job.setCategoryId(dto.getCategoryId());
        job.setCompanyId(dto.getCompanyId());
        job.setEmploymentType(dto.getEmploymentType() != null ? String.join(CSV_DELIMITER, dto.getEmploymentType()) : null);
        job.setWorkMode(dto.getWorkMode());
        job.setLocation(dto.getLocation() != null ? String.join(CSV_DELIMITER, dto.getLocation()) : null);
        job.setMinExperience(dto.getMinExperience());
        job.setMaxExperience(dto.getMaxExperience());
        job.setMinSalary(dto.getMinSalary());
        job.setMaxSalary(dto.getMaxSalary());
        job.setNoticePeriodId(dto.getNoticePeriodId());
        job.setOpenings(dto.getOpenings());
        job.setDescription(dto.getDescription());
        Job savedJob = jobRepository.save(job);
        log.info("Job saved successfully :: caller={} jobId={}", callerUserId, savedJob.getId());
        if (isNewPosting) {
            // Funnel visibility (launch-readiness Priority 6) -- only a
            // genuine new posting counts, not an edit of an existing one.
            log.info("FUNNEL_EVENT event=JOB_POSTING_CREATED jobId={} createdBy={}", savedJob.getId(), callerUserId);
        }
        return savedJob.getId();
    }

    public Map<String, Object> getJobDynamicRequirements(Long jobId) {
        log.debug("Fetching job dynamic requirements :: jobId={}", jobId);
        List<JobDynamicRequirement> data = jobDynamicRequirementRepository.findByJobId(jobId);
        Map<String, Object> result = new HashMap<>();
        for (JobDynamicRequirement item : data) {
            if ("skills".equalsIgnoreCase(item.getFieldKey())) {
                String value = item.getFieldValue();
                List<Long> skillIds = Arrays.stream(value.replace("[", "").replace("]", "").split(",")).map(String::trim).filter(id -> !id.isEmpty()).map(Long::parseLong).toList();
                result.put("skills", skillIds);
            } else {
                result.put(item.getFieldKey(), item.getFieldValue());
            }
        }
        return result;
    }

    public Map<String, Object> getJobDynamicRequirementsDisplay(Long jobId) {
        log.debug("Fetching job dynamic requirements for display :: jobId={}", jobId);
        List<JobDynamicRequirement> data = jobDynamicRequirementRepository.findByJobId(jobId);
        Map<String, String> rawFields = new HashMap<>();
        for (JobDynamicRequirement item : data) {
            rawFields.put(item.getFieldKey(), item.getFieldValue());
        }
        return dynamicFieldResolverService.resolveDynamicFieldsForDisplay(rawFields);
    }

    public List<Job> getJobs(String userId) {
        log.debug("Fetching jobs created by user :: userId={}", userId);
        return jobRepository.findByCreatedByUserIdOrderByCreatedAtDesc(userId).stream().filter(job -> job.getTitle() != null && !job.getTitle().trim().isEmpty()).toList();
    }

    public Job getJob(Long jobId) {
        log.debug("Fetching job details :: jobId={}", jobId);
        return jobRepository.findById(jobId).orElseThrow();
    }

    public long getJobCount(String userId) {
        log.debug("Fetching job count :: userId={}", userId);
        return jobRepository.countByCreatedByUserId(userId);
    }

    @Transactional
    public void activateJob(Long jobId, String callerUserId) {
        log.info("Activating job :: caller={} jobId={}", callerUserId, jobId);
        Job job = jobRepository.findById(jobId).orElseThrow(() -> {
            log.warn("Job not found for activation :: caller={} jobId={}", callerUserId, jobId);
            return new JobNotFoundException("Job not found: " + jobId);
        });
        if (!job.getCreatedByUserId().equals(callerUserId)) {
            log.warn("Blocked IDOR attempt on job activate :: caller={} job={} owner={}", callerUserId, jobId, job.getCreatedByUserId());
            throw new UnauthorizedAccessException("Caller does not own this job");
        }
        job.setActive(true);
        jobRepository.save(job);
        log.info("Job activated successfully :: caller={} jobId={}", callerUserId, jobId);
    }

    @Transactional
    public void deactivateJob(Long jobId, String callerUserId) {
        log.info("Deactivating job :: caller={} jobId={}", callerUserId, jobId);
        Job job = jobRepository.findById(jobId).orElseThrow(() -> {
            log.warn("Job not found for deactivation :: caller={} jobId={}", callerUserId, jobId);
            return new JobNotFoundException("Job not found: " + jobId);
        });
        if (!job.getCreatedByUserId().equals(callerUserId)) {
            log.warn("Blocked IDOR attempt on job deactivate :: caller={} job={} owner={}", callerUserId, jobId, job.getCreatedByUserId());
            throw new UnauthorizedAccessException("Caller does not own this job");
        }
        job.setActive(false);
        jobRepository.save(job);
        log.info("Job deactivated successfully :: caller={} jobId={}", callerUserId, jobId);
    }

    @Transactional
    public void deleteJob(Long jobId, String callerUserId) {
        log.info("Deleting job :: caller={} jobId={}", callerUserId, jobId);
        Job job = jobRepository.findById(jobId).orElseThrow(() -> {
            log.warn("Job not found for deletion :: caller={} jobId={}", callerUserId, jobId);
            return new JobNotFoundException("Job not found: " + jobId);
        });
        if (!job.getCreatedByUserId().equals(callerUserId)) {
            log.warn("Blocked IDOR attempt on job delete :: caller={} job={} owner={}", callerUserId, jobId, job.getCreatedByUserId());
            throw new UnauthorizedAccessException("Caller does not own this job");
        }
        jobDynamicRequirementRepository.deleteByJobId(jobId);
        jobApplicationRepository.deleteByJob_Id(jobId);
        jobRepository.delete(job);
        log.info("Job deleted successfully :: caller={} jobId={}", callerUserId, jobId);
    }

    public List<JobSearchResponseDTO> getAllJobs(String searchText, List<String> locations, List<String> employmentType, List<String> skills, String experienceRange, String postedDate, String salaryRange, List<String> workMode, Long categoryId, String userId, int page, int size) {
        log.info("All-jobs search :: searchText={} categoryId={} userId={} page={} size={}", searchText, categoryId, userId, page, size);
        final BigDecimal filterMinSalary;
        final BigDecimal filterMaxSalary;
        if (salaryRange != null && !salaryRange.isBlank()) {
            String[] range = salaryRange.split("-");
            filterMinSalary = new BigDecimal(range[0]);
            filterMaxSalary = new BigDecimal(range[1]);
        } else {
            filterMinSalary = null;
            filterMaxSalary = null;
        }
        final Integer filterMinExperience;
        final Integer filterMaxExperience;
        if (experienceRange != null && !experienceRange.isBlank()) {
            String[] range = experienceRange.split("-");
            filterMinExperience = Integer.parseInt(range[0]);
            filterMaxExperience = Integer.parseInt(range[1]);
        } else {
            filterMinExperience = null;
            filterMaxExperience = null;
        }
        Long resolvedCategoryId = categoryId;
        if (resolvedCategoryId == null && userId != null && !userId.isBlank()) {
            resolvedCategoryId = jobSeekerProfileRepository.findByUserDetailsUserId(userId).map(JobSeekerProfile::getSkillId).orElse(null);
        }
        String categoryTag = null;
        if (resolvedCategoryId != null) {
            String skillName = skillRepository.findById(resolvedCategoryId).map(Skill::getSkillName).orElse(null);
            categoryTag = adzunaService.resolveCategoryTag(skillName);
        }
        final Long categoryFilterId = resolvedCategoryId;
        boolean filtersApplied = (searchText != null && !searchText.isBlank()) || (locations != null && !locations.isEmpty()) || (employmentType != null && !employmentType.isEmpty()) || (skills != null && !skills.isEmpty()) || (experienceRange != null && !experienceRange.isBlank()) || (postedDate != null && !postedDate.isBlank()) || (salaryRange != null && !salaryRange.isBlank()) || (workMode != null && !workMode.isEmpty());
        List<JobSearchResponseDTO> result = new ArrayList<>();
        // Local Jobs - category restriction is applied uniformly below in the
        // shared filter chain (this is priority #1: our own DB jobs come first)
        List<JobSearchResponseDTO> localJobs = jobRepository.findAllByOrderByCreatedAtDesc().stream().map(this::convertToResponse).toList();
        result.addAll(localJobs);
        log.debug("Local jobs resolved :: count={}", localJobs.size());
        // Adzuna Jobs - restricted to the matching Adzuna category tag
        // (this is priority #2: external jobs are appended after ours)
        String firstLocation = locations != null && !locations.isEmpty() ? locations.get(0) : null;
        String adzunaCategoryTag = filtersApplied ? null : categoryTag;
        List<JobSearchResponseDTO> adzunaJobs;
        try {
            adzunaJobs = adzunaService.getJobs(searchText != null && !searchText.isBlank() ? searchText : "jobs", firstLocation != null && !firstLocation.isBlank() ? firstLocation : "India", adzunaCategoryTag);
        } catch (Exception e) {
            log.warn("Adzuna API call failed, continuing with local jobs only :: {}", e.getMessage());
            adzunaJobs = List.of();
        }
        result.addAll(adzunaJobs);
        log.debug("Adzuna jobs merged :: count={}", adzunaJobs.size());
        // Jooble Jobs - second external source, no category tag of its own
        // (see JoobleService's Javadoc) -- still appended after local jobs,
        // same priority #2 as Adzuna, just more of it for broader coverage.
        List<JobSearchResponseDTO> joobleJobs;
        try {
            joobleJobs = joobleService.getJobs(searchText != null && !searchText.isBlank() ? searchText : "jobs", firstLocation != null && !firstLocation.isBlank() ? firstLocation : "India");
        } catch (Exception e) {
            log.warn("Jooble API call failed, continuing without it :: {}", e.getMessage());
            joobleJobs = List.of();
        }
        result.addAll(joobleJobs);
        log.debug("Jooble jobs merged :: count={}", joobleJobs.size());
        // Greenhouse + Lever -- direct-to-company-ATS sources (see
        // GreenhouseService's Javadoc), no keyword/location params since
        // neither has a server-side search; the shared filter chain below
        // (which already runs on the full merged result) does that
        // narrowing for these just like it does, redundantly but
        // harmlessly, for Adzuna/Jooble's already-server-filtered results.
        List<JobSearchResponseDTO> greenhouseJobs;
        try {
            greenhouseJobs = greenhouseService.getJobs();
        } catch (Exception e) {
            log.warn("Greenhouse API call failed, continuing without it :: {}", e.getMessage());
            greenhouseJobs = List.of();
        }
        result.addAll(greenhouseJobs);
        log.debug("Greenhouse jobs merged :: count={}", greenhouseJobs.size());
        List<JobSearchResponseDTO> leverJobs;
        try {
            leverJobs = leverService.getJobs();
        } catch (Exception e) {
            log.warn("Lever API call failed, continuing without it :: {}", e.getMessage());
            leverJobs = List.of();
        }
        result.addAll(leverJobs);
        log.debug("Lever jobs merged :: count={}", leverJobs.size());
        log.debug("Jobs merged before filtering :: total={} adzuna={} jooble={} greenhouse={} lever={}",
                result.size(), adzunaJobs.size(), joobleJobs.size(), greenhouseJobs.size(), leverJobs.size());
        // Search Filters
        result = result.stream().filter(job -> categoryFilterId == null || Boolean.TRUE.equals(job.getExternalJob()) || categoryFilterId.equals(job.getCategoryId()))
                /*
                 * Adzuna and Jooble already did their own (broader,
                 * relevance-based, description-inclusive) search server-side
                 * using this exact searchText -- re-checking for a literal
                 * substring in just the TITLE here was discarding most of
                 * their real results (e.g. Adzuna matching "Electrical
                 * Design Engineer" for "electrician", or "Driver" for
                 * "drivers", neither of which literally contains the search
                 * term). Confirmed live via per-filter-stage diagnostic
                 * logging: searchText was the stage taking merged results
                 * from 4500+ down to 0. Greenhouse/Lever have no search of
                 * their own, so they (and EduTecJob's own postings) still
                 * need this exact-substring check -- it's just skipped for
                 * the two sources that already filtered properly upstream.
                 */
                .filter(job -> searchText == null || searchText.isBlank()
                        || "ADZUNA".equals(job.getSource()) || "JOOBLE".equals(job.getSource())
                        || (job.getTitle() != null && job.getTitle().toLowerCase().contains(searchText.toLowerCase())))
                .filter(job -> locations == null || locations.isEmpty() || (job.getLocation() != null && job.getLocation().stream().anyMatch(jobLoc -> locations.stream().anyMatch(requested -> requested != null && !requested.isBlank() && jobLoc.toLowerCase().contains(requested.toLowerCase())))))
                .filter(job -> employmentType == null || employmentType.isEmpty() || (job.getEmploymentType() != null && job.getEmploymentType().stream().anyMatch(jobType -> employmentType.stream().anyMatch(requested -> requested != null && jobType.equalsIgnoreCase(requested)))))
                /*
                 * Skill and experience data only exists for EduTecJob's own
                 * postings, not for jobs pulled in from Adzuna. So external
                 * jobs are left untouched by these two filters rather than
                 * being dropped for lack of data.
                 */
                .filter(job -> skills == null || skills.isEmpty() || (!Boolean.TRUE.equals(job.getExternalJob()) && getJobSkillNames(Long.valueOf(job.getJobId())).stream().anyMatch(skillName -> skills.stream().anyMatch(requested -> requested != null && !requested.isBlank() && skillName.toLowerCase().contains(requested.toLowerCase())))))
                .filter(job -> Boolean.TRUE.equals(job.getExternalJob()) || (filterMinExperience == null && filterMaxExperience == null) || ((filterMinExperience == null || job.getMaxExperience() == null || job.getMaxExperience() >= filterMinExperience) && (filterMaxExperience == null || job.getMinExperience() == null || job.getMinExperience() <= filterMaxExperience)))
                .filter(job -> {
                    if (postedDate == null || postedDate.isBlank()) {
                        return true;
                    }
                    if (job.getCreatedAt() == null) {
                        return false;
                    }
                    LocalDateTime now = LocalDateTime.now();
                    return switch (postedDate) {
                        case "TODAY" -> job.getCreatedAt().toLocalDate().equals(now.toLocalDate());
                        case "LAST_7_DAYS" -> job.getCreatedAt().isAfter(now.minusDays(7));
                        case "LAST_30_DAYS" -> job.getCreatedAt().isAfter(now.minusDays(30));
                        default -> true;
                    };
                })
                .filter(job -> {
                    if (filterMinSalary == null && filterMaxSalary == null) {
                        return true;
                    }
                    BigDecimal jobMinSalary = job.getMinSalary();
                    BigDecimal jobMaxSalary = job.getMaxSalary();
                    if (jobMinSalary == null && jobMaxSalary == null) {
                        return false;
                    }
                    if (filterMinSalary != null) {
                        if (jobMaxSalary == null || jobMaxSalary.compareTo(filterMinSalary) < 0) {
                            return false;
                        }
                    }
                    if (filterMaxSalary != null) {
                        if (jobMinSalary == null || jobMinSalary.compareTo(filterMaxSalary) > 0) {
                            return false;
                        }
                    }
                    return true;
                })
                .filter(job -> workMode == null || workMode.isEmpty() || (job.getWorkMode() != null && workMode.stream().anyMatch(requested -> requested != null && job.getWorkMode().equalsIgnoreCase(requested))))
                .toList();
        log.debug("Jobs remaining after filtering :: count={}", result.size());
        // Keep EduTecJob jobs first
        result = new ArrayList<>(result);
        result.sort((a, b) -> Boolean.compare(a.getExternalJob(), b.getExternalJob()));
        // Pagination
        int start = page * size;
        if (start >= result.size()) {
            log.debug("All-jobs search page out of range :: start={} totalSize={}", start, result.size());
            return List.of();
        }
        int end = Math.min(start + size, result.size());
        List<JobSearchResponseDTO> pageResult = result.subList(start, end);
        log.debug("All-jobs search resolved :: totalFiltered={} pageResultCount={}", result.size(), pageResult.size());
        return pageResult;
    }

    private List<String> getJobSkillNames(Long jobId) {
        List<JobDynamicRequirement> requirements = jobDynamicRequirementRepository.findByJobId(jobId);
        List<String> skillNames = new ArrayList<>();
        for (JobDynamicRequirement requirement : requirements) {
            if (!"skills".equalsIgnoreCase(requirement.getFieldKey())) {
                continue;
            }
            String value = requirement.getFieldValue();
            if (value == null || value.isBlank()) {
                continue;
            }
            String[] ids = value.replace("[", "").replace("]", "").split(",");
            for (String id : ids) {
                if (id.trim().isEmpty() || !id.trim().matches("\\d+")) {
                    continue;
                }
                subSkillRepository.findById(Long.parseLong(id.trim())).ifPresent(subSkill -> skillNames.add(subSkill.getName()));
            }
        }
        return skillNames;
    }

    private JobSearchResponseDTO convertToResponse(Job job) {
        JobSearchResponseDTO dto = new JobSearchResponseDTO();
        dto.setJobId(String.valueOf(job.getId()));
        dto.setCategoryId(job.getCategoryId());
        dto.setTitle(job.getTitle());
        dto.setLocation(splitCsv(job.getLocation()));
        dto.setDescription(job.getDescription());
        Company company = companyRepository.findById(job.getCompanyId()).orElse(null);
        dto.setCompanyName(company != null ? company.getCompanyName() : null);
        dto.setMinSalary(job.getMinSalary());
        dto.setMinExperience(job.getMinExperience());
        dto.setMaxExperience(job.getMaxExperience());
        dto.setMaxSalary(job.getMaxSalary());
        dto.setEmploymentType(splitCsv(job.getEmploymentType()));
        dto.setWorkMode(job.getWorkMode());
        dto.setCreatedAt(job.getCreatedAt());
        dto.setSource("EDUTECJOB");
        dto.setExternalJob(false);
        return dto;
    }

    // Job.employmentType and Job.location are each stored as a delimiter-joined
    // string (e.g. "Full Time;Part Time") in a single column — this is the
    // read-side inverse of the String.join(CSV_DELIMITER, ...) done when saving.
    // Uses ";" rather than "," because location values are themselves
    // comma-joined city display strings ("Hyderabad, Telangana, India") —
    // joining/splitting those on "," would corrupt them into separate entries.
    private static final String CSV_DELIMITER = ";";

    private List<String> splitCsv(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(CSV_DELIMITER)).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    @Transactional
    public String saveJob(SaveJobDTO dto, String callerUserId) {
        log.info("Saving job bookmark :: userId={} jobId={}", callerUserId, dto.getJobId());
        boolean alreadySaved = savedJobRepository.existsByUserIdAndJobId(callerUserId, dto.getJobId());
        if (alreadySaved) {
            log.debug("Job bookmark already exists :: userId={} jobId={}", callerUserId, dto.getJobId());
            return "Job Already Saved";
        }
        SavedJob job = new SavedJob();
        job.setUserId(callerUserId);
        job.setJobId(dto.getJobId());
        job.setExternalJob(dto.getExternalJob());
        job.setTitle(dto.getTitle());
        job.setCompanyName(dto.getCompanyName());
        job.setLocation(dto.getLocation());
        job.setApplyUrl(dto.getApplyUrl());
        job.setSavedAt(LocalDateTime.now());
        savedJobRepository.save(job);
        log.info("Job bookmark saved successfully :: userId={} jobId={}", callerUserId, dto.getJobId());
        return "Job Saved Successfully";
    }

    public List<SavedJob> getSavedJobs(String userId) {
        log.debug("Fetching saved jobs :: userId={}", userId);
        return savedJobRepository.findByUserId(userId);
    }

    @Transactional
    public String unsaveJob(String jobId, String callerUserId) {
        log.info("Removing job bookmark :: userId={} jobId={}", callerUserId, jobId);
        savedJobRepository.deleteByUserIdAndJobId(callerUserId, jobId);
        log.info("Job bookmark removed successfully :: userId={} jobId={}", callerUserId, jobId);
        return "Job Removed From Saved";
    }
}
