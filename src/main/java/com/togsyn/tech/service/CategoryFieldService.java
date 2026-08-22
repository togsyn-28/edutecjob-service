package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.entity.Currency;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.entity.Wallet;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import com.togsyn.tech.config.MasterConfig;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static java.util.Locale.filter;

@Slf4j
@Service
public class CategoryFieldService {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CategoryFieldRepository categoryFieldRepository;

    @Autowired
    private JobSeekerDynamicDataRepository jobSeekerDynamicDataRepository;

    @Autowired
    private SubSkillRepository subSkillRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private NoticePeriodRepository noticePeriodRepository;

    @Autowired
    private LicenseTypeRepository licenseTypeRepository;

    @Autowired
    private VehicleTypeRepository vehicleTypeRepository;

    @Autowired
    private MedicalQualificationRepository medicalQualificationRepository;

    @Autowired
    private MedicalSpecializationRepository medicalSpecializationRepository;

    @Autowired
    private JobDynamicRequirementRepository jobDynamicRequirementRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private RecruiterProfileRepository recruiterProfileRepository;

    @Autowired
    private JobSeekerProfileRepository jobSeekerProfileRepository;

    @Autowired
    private TeacherProfileRepository teacherProfileRepository;

    @Autowired
    private StudentProfileRepository studentProfileRepository;

    @Autowired
    private UserDetailsRepository userDetailsRepository;

    @Autowired
    private AdzunaService adzunaService;

    @Autowired
    private SavedJobRepository savedJobRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private ContactUnlockRepository contactUnlockRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private  WalletTransactionRepository walletTransactionRepository;

    @Autowired
    private MachineExpertiseRepository machineExpertiseRepository;

    @Autowired
    private QualityStandardRepository qualityStandardRepository;

    @Autowired
    private SafetyCertificationRepository safetyCertificationRepository;

    @Autowired
    private ProductionLineTypeRepository productionLineTypeRepository;

    @Autowired
    private SalesDomainExpertiseRepository salesDomainExpertiseRepository;

    @Autowired
    private MarketingToolRepository marketingToolRepository;

    @Autowired
    private PreferredSalesTypeRepository preferredSalesTypeRepository;

    @Autowired
    private FinanceDomainExpertiseRepository financeDomainExpertiseRepository;

    @Autowired
    private FinanceCertificationsRepository financeCertificationsRepository;

    @Autowired
    private FinanceSoftwareRepository financeSoftwareRepository;

    @Autowired
    private CompetitiveExamRepository competitiveExamRepository;

    @Autowired
    private GovernmentJobCategoryRepository governmentJobCategoryRepository;

    @Autowired
    private HospitalityDomainRepository hospitalityDomainRepository;

    @Autowired
    private HospitalityCertificationRepository hospitalityCertificationRepository;

    @Autowired
    private S3Service s3Service;

    @Autowired
    private CandidateShortlistRepository candidateShortlistRepository;

    @Autowired
    private CurrencyRepository currencyRepository;







    public List<CategoryField> getCategoryFields(Long skillId) {

        return categoryFieldRepository.findBySkillId(skillId);

    }



    @Transactional
    public void saveDynamicData(JobSeekerDynamicDataDTO dto, String callerUserId) {

        jobSeekerDynamicDataRepository
                .deleteByUserIdAndSkillId(callerUserId, dto.getSkillId());

        for (Map.Entry<String, Object> entry : dto.getDynamicFields().entrySet()) {

            JobSeekerDynamicData data = new JobSeekerDynamicData();
            data.setUserId(callerUserId);
            data.setSkillId(dto.getSkillId());
            data.setFieldKey(entry.getKey());
            data.setFieldValue(String.valueOf(entry.getValue()));

            jobSeekerDynamicDataRepository.save(data);
        }

        if (dto.getSkills() != null && !dto.getSkills().isEmpty()) {

            JobSeekerDynamicData data = new JobSeekerDynamicData();
            data.setUserId(callerUserId);
            data.setSkillId(dto.getSkillId());
            data.setFieldKey("skills");
            data.setFieldValue(dto.getSkills().toString());

            jobSeekerDynamicDataRepository.save(data);
        }
    }



    public Map<String, String> getDynamicData(
            String userId,
            Long skillId) {

        List<JobSeekerDynamicData> data =
                jobSeekerDynamicDataRepository
                        .findByUserIdAndSkillId(
                                userId,
                                skillId
                        );

        Map<String, String> result =
                new HashMap<>();

        for (JobSeekerDynamicData item : data) {

            result.put(
                    item.getFieldKey(),
                    item.getFieldValue()
            );
        }

        return result;
    }

    public Long getSelectedCategory(String userId) {

        List<JobSeekerDynamicData> data =
                jobSeekerDynamicDataRepository
                        .findByUserId(userId);

        if (data.isEmpty()) {
            return null;
        }

        return data.get(0).getSkillId();
    }

    public List<Company> getCompanies() {

        return companyRepository.findAll();

    }

    @Transactional
    public void saveJobDynamicRequirements(
            JobDynamicRequirementDTO dto) {

        jobDynamicRequirementRepository
                .deleteByJobId(
                        dto.getJobId()
                );

        for (Map.Entry<String, Object> entry :
                dto.getDynamicFields().entrySet()) {

            JobDynamicRequirement data =
                    new JobDynamicRequirement();

            data.setJobId(
                    dto.getJobId()
            );

            data.setFieldKey(
                    entry.getKey()
            );

            data.setFieldValue(
                    String.valueOf(
                            entry.getValue()
                    )
            );

            jobDynamicRequirementRepository
                    .save(data);
        }
    }
    @Transactional
    public Long saveJob(JobDTO dto, String callerUserId) {

        Job job;

        if (dto.getId() != null) {

            job = jobRepository.findById(dto.getId())
                    .orElseThrow(() -> new JobNotFoundException("Job not found: " + dto.getId()));

            if (!job.getCreatedByUserId().equals(callerUserId)) {
                log.warn("Blocked IDOR attempt on job save :: caller={} job={} owner={}",
                        callerUserId, dto.getId(), job.getCreatedByUserId());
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
        job.setEmploymentType(dto.getEmploymentType());
        job.setWorkMode(dto.getWorkMode());
        job.setLocation(dto.getLocation());
        job.setMinExperience(dto.getMinExperience());
        job.setMaxExperience(dto.getMaxExperience());
        job.setMinSalary(dto.getMinSalary());
        job.setMaxSalary(dto.getMaxSalary());
        job.setNoticePeriodId(dto.getNoticePeriodId());
        job.setOpenings(dto.getOpenings());
        job.setDescription(dto.getDescription());

        Job savedJob = jobRepository.save(job);

        return savedJob.getId();
    }

    public Map<String, Object> getJobDynamicRequirements(Long jobId) {

        List<JobDynamicRequirement> data = jobDynamicRequirementRepository.findByJobId(jobId);

        Map<String, Object> result = new HashMap<>();

        for (JobDynamicRequirement item : data) {

            if ("skills".equalsIgnoreCase(item.getFieldKey())) {

                String value = item.getFieldValue();

                List<Long> skillIds = Arrays.stream(
                                value.replace("[", "")
                                        .replace("]", "")
                                        .split(","))
                        .map(String::trim)
                        .filter(id -> !id.isEmpty())
                        .map(Long::parseLong)
                        .toList();

                result.put("skills", skillIds);



            } else {
                result.put(item.getFieldKey(), item.getFieldValue());
            }
        }

        return result;
    }
    public Map<String, Object> getJobDynamicRequirementsDisplay(Long jobId) {

        List<JobDynamicRequirement> data =
                jobDynamicRequirementRepository.findByJobId(jobId);

        Map<String, String> rawFields = new HashMap<>();

        for (JobDynamicRequirement item : data) {

            rawFields.put(
                    item.getFieldKey(),
                    item.getFieldValue()
            );

        }

        return resolveDynamicFieldsForDisplay(rawFields);
    }

    public List<CategoryField>
    getRecruiterCategoryFields(
            Long skillId) {

        return categoryFieldRepository
                .findBySkillIdAndRecruiterVisibleTrue(
                        skillId
                );

    }

    public List<Job> getJobs( String userId) {

        return jobRepository
                .findByCreatedByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .filter(job ->
                        job.getTitle() != null &&
                                !job.getTitle().trim().isEmpty()
                )
                .toList();

    }


    public Job getJob(Long jobId) {

        return jobRepository
                .findById(jobId)
                .orElseThrow();

    }
    public long getJobCount(String userId) {

        return jobRepository.countByCreatedByUserId(userId);

    }

    @Transactional
    public String applyJob(Long jobId, String userId) {

        JobSeekerProfile profile =
                jobSeekerProfileRepository
                        .findByUserDetailsUserId(userId)
                        .orElseThrow(() -> new ProfileNotFoundException(
                                "Job seeker profile not found for userId: " + userId));

        Job job =
                jobRepository
                        .findById(jobId)
                        .orElseThrow(() -> new JobNotFoundException("Job not found: " + jobId));

        boolean alreadyApplied = jobApplicationRepository
                .existsByJobIdAndJobSeekerProfile_Id(job.getId(), profile.getId());

        if (alreadyApplied) {
            return "Already Applied";
        }

        JobApplication application = new JobApplication();
        application.setJob(job);
        application.setJobSeekerProfile(profile);
        application.setStatus(ApplicationStatus.APPLIED);
        application.setAppliedAt(LocalDateTime.now());
        application.setUpdatedAt(LocalDateTime.now());

        jobApplicationRepository.save(application);

        return "Application Submitted Successfully";
    }


    public long getAppliedJobCount(String userId) {

        return jobApplicationRepository.findByJobSeekerProfile_UserDetails_UserId(
                        userId
                )
                .size();

    }

    public List<JobApplication> getApplicants(Long jobId, String callerUserId) {

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new JobNotFoundException("Job not found: " + jobId));

        if (!job.getCreatedByUserId().equals(callerUserId)) {
            log.warn("Blocked IDOR attempt on job-applicants :: caller={} job={} owner={}",
                    callerUserId, jobId, job.getCreatedByUserId());
            throw new UnauthorizedAccessException("Caller does not own this job");
        }

        return jobApplicationRepository.findByJob_Id(jobId);
    }
    public Map<String, Object> getCandidateProfile(
            Long profileId,
            String recruiterUserId
    ) {

        JobSeekerProfile profile =
                jobSeekerProfileRepository
                        .findById(profileId)
                        .orElseThrow();

        String candidateUserId =
                profile.getUserDetails()
                        .getUserId();

        boolean contactUnlocked = contactUnlockRepository
                .existsByUnlockedBy_UserIdAndTargetUser_UserId(
                        recruiterUserId,
                        candidateUserId
                );


        Map<String, Object> response =
                new HashMap<>();

        response.put("id",
                profile.getId());

        response.put(
                "userId",
                profile.getUserDetails()
                        .getUserId()
        );

        response.put("firstName",
                profile.getUserDetails()
                        .getFirstName());

        response.put("lastName",
                profile.getUserDetails()
                        .getLastName());

        response.put("headLine",
                profile.getHeadLine());

        response.put("qualification",
                profile.getQualification());

        response.put("specialization",
                profile.getSpecialization());

        response.put("yearsOfExperience",
                profile.getYearsOfExperience());

        response.put(
                "yearOfPassing",
                profile.getYearOfPassing()
        );

        response.put(
                "currentLocation",
                profile.getCurrentLocation()
        );

        response.put(
                "aboutMe",
                profile.getAboutMe()
        );
        response.put("resumeUnlocked", contactUnlocked);

        response.put(
                "contactUnlocked",
                contactUnlocked
        );

        response.put(
                "phone",
                contactUnlocked
                        ? profile.getUserDetails()
                        .getPhone()
                        : "**********"
        );

        response.put(
                "email",
                contactUnlocked
                        ? profile.getUserDetails()
                        .getEmail()
                        : "**************"
        );
        response.put(
                "resumeUrl",
                contactUnlocked && profile.getResumeS3Key() != null
                        ? s3Service.generatePresignedUrl(profile.getResumeS3Key())
                        : null
        );

        List<JobSeekerDynamicData> dynamicData =
                jobSeekerDynamicDataRepository
                        .findByUserId(
                                profile.getUserDetails()
                                        .getUserId()
                        );

        Map<String,Object> dynamicFields =
                new HashMap<>();

        for (JobSeekerDynamicData data : dynamicData) {

            dynamicFields.put(
                    data.getFieldKey(),
                    data.getFieldValue()
            );

        }

        response.put(
                "dynamicData",
                resolveDynamicFieldsForDisplay(
                        dynamicFields.entrySet()
                                .stream()
                                .collect(Collectors.toMap(
                                        Map.Entry::getKey,
                                        e -> String.valueOf(e.getValue())
                                ))
                )
        );




        return response;
    }


    public long getApplicantsCount(
            String userId) {

        return jobApplicationRepository
                .countByJob_CreatedByUserId(
                        userId
                );

    }



    public List<Map<String, Object>> getMatchingCandidates(
            String userId,
            Long jobId,
            List<String> skills,
            List<String> locations,
            String experienceRange,
            String profileUpdated,
            Long noticePeriodId,
            int page,
            int size){

        final Integer filterMinExperience;
        final Integer filterMaxExperience;

        if (experienceRange != null
                && !experienceRange.isBlank()) {

            String[] range =
                    experienceRange.split("-");

            filterMinExperience =
                    Integer.parseInt(
                            range[0]
                    );

            filterMaxExperience =
                    Integer.parseInt(
                            range[1]
                    );

        } else {

            filterMinExperience = null;

            filterMaxExperience = null;

        }

        Job targetJob;
        if (jobId != null){
            targetJob= jobRepository.findById(jobId)
                    .filter(j ->j.getCreatedByUserId().equals(userId))
                    .orElseThrow(()->{
                        log.warn("Blocked IDOR attempt on matching-candidates :: caller ={}",
                                userId,jobId);
                        return new UnauthorizedAccessException("Job not found or not owned by caller");
                    });

        } else {
            targetJob = jobRepository.findTopByCreatedByUserIdOrderByCreatedAtDesc(userId);

        }
        if (targetJob == null){
            return List.of();
        }
        Long categoryId = targetJob.getCategoryId();



        boolean filtersApplied =

                (skills != null && !skills.isEmpty())

                        || (locations != null && !locations.isEmpty())

                        || (experienceRange != null
                        && !experienceRange.isBlank())

                        || (profileUpdated != null
                        && !profileUpdated.isBlank())

                        || noticePeriodId != null;

        List<JobSeekerProfile> candidates;

        if (!filtersApplied) {

            candidates =
                    jobSeekerProfileRepository
                            .findBySkillIdAndActiveTrue(
                                    categoryId
                            );

        } else {

            candidates =
                    jobSeekerProfileRepository
                            .findByActiveTrue();

        }

        return candidates.stream()
                .filter(profile -> !Boolean.TRUE.equals(profile.getUserDetails()
                        .getDeleted()))
                .map(profile -> {

                    Map<String, Object> candidate =
                            new HashMap<>();

                    candidate.put(
                            "id",
                            profile.getId()
                    );

                    candidate.put(
                            "firstName",
                            profile.getUserDetails()
                                    .getFirstName()
                    );

                    candidate.put(
                            "lastName",
                            profile.getUserDetails()
                                    .getLastName()
                    );



                    candidate.put(
                            "headLine",
                            profile.getHeadLine()
                    );
                    List<JobSeekerDynamicData> dynamicData =
                            jobSeekerDynamicDataRepository
                                    .findByUserId(
                                            profile.getUserDetails()
                                                    .getUserId()
                                    );
                    System.out.println(
                            "Dynamic Data Count: "
                                    + dynamicData.size()
                    );

                    List<String> skillNames =
                            new ArrayList<>();

                    Long candidateNoticePeriodId = null;


                    for (JobSeekerDynamicData data : dynamicData) {
                        if ("noticePeriod".equalsIgnoreCase(
                                data.getFieldKey())) {

                            candidateNoticePeriodId =
                                    Long.parseLong(
                                            data.getFieldValue()
                                    );
                        }

                        System.out.println(
                                data.getFieldKey()
                                        + " = "
                                        + data.getFieldValue()
                        );




                        if ("skills".equalsIgnoreCase(
                                data.getFieldKey())) {

                            String value =
                                    data.getFieldValue();

                            if (value != null
                                    && !value.isBlank()) {

                                String[] ids =
                                        value.replace("[", "")
                                                .replace("]", "")
                                                .split(",");

                                for (String id : ids) {

                                    Long subSkillId =
                                            Long.parseLong(
                                                    id.trim()
                                            );

                                    SubSkill subSkill =
                                            subSkillRepository
                                                    .findById(subSkillId)
                                                    .orElse(null);

                                    if (subSkill != null) {

                                        skillNames.add(
                                                subSkill.getName()
                                        );
                                    }
                                }
                            }
                        }
                    }


                    candidate.put(
                            "currentLocation",
                            profile.getCurrentLocation()
                    );

                    candidate.put(
                            "specialization",
                            profile.getSpecialization()
                    );

                    candidate.put(
                            "qualification",
                            profile.getQualification() != null
                                    ? profile.getQualification().getName()
                                    : ""
                    );

                    candidate.put(
                            "yearOfPassing",
                            profile.getYearOfPassing()
                    );

                    candidate.put(
                            "yearsOfExperience",
                            profile.getYearsOfExperience()
                    );

                    candidate.put(
                            "profileUpdatedAt",
                            profile.getProfileUpdatedAt()
                    );

                    candidate.put(
                            "noticePeriodId",
                            candidateNoticePeriodId
                    );

                    candidate.put(
                            "skills",
                            skillNames
                    );
                    boolean applied =
                            jobApplicationRepository
                                    .existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(
                                            profile.getUserDetails().getUserId(),
                                            userId
                                    );



                    candidate.put(
                            "applied",
                            applied
                    );

                    return candidate;

                })

                .filter(candidate ->

                        skills == null
                                || skills.isEmpty()
                                || ((List<String>) candidate.get("skills"))
                                .stream()
                                .anyMatch(s ->
                                        skills.stream().anyMatch(requested ->
                                                requested != null
                                                        && !requested.isBlank()
                                                        && s.toLowerCase()
                                                        .contains(requested.toLowerCase())
                                        )
                                )

                )

                .filter(candidate ->

                        locations == null
                                || locations.isEmpty()
                                || locations.stream().anyMatch(requested ->
                                requested != null
                                        && !requested.isBlank()
                                        && String.valueOf(
                                                candidate.get("currentLocation")
                                        )
                                        .toLowerCase()
                                        .contains(requested.toLowerCase())
                        )

                )

                .filter(candidate -> {

                    Integer yearsOfExperience =
                            (Integer) candidate.get("yearsOfExperience");

                    if (filterMinExperience != null) {

                        if (yearsOfExperience == null
                                || yearsOfExperience < filterMinExperience) {
                            return false;
                        }
                    }

                    if (filterMaxExperience != null) {

                        if (yearsOfExperience == null
                                || yearsOfExperience > filterMaxExperience) {
                            return false;
                        }
                    }

                    return true;
                })

                .filter(candidate -> {

                    if (profileUpdated == null
                            || profileUpdated.isBlank()) {

                        return true;
                    }

                    LocalDateTime updatedAt =
                            (LocalDateTime) candidate.get(
                                    "profileUpdatedAt"
                            );

                    if (updatedAt == null) {

                        return false;
                    }

                    LocalDateTime now =
                            LocalDateTime.now();

                    return switch (profileUpdated) {

                        case "TODAY" ->
                                updatedAt.toLocalDate()
                                        .equals(
                                                now.toLocalDate()
                                        );

                        case "LAST_7_DAYS" ->
                                updatedAt.isAfter(
                                        now.minusDays(7)
                                );

                        case "LAST_30_DAYS" ->
                                updatedAt.isAfter(
                                        now.minusDays(30)
                                );

                        case "LAST_90_DAYS" ->
                                updatedAt.isAfter(
                                        now.minusDays(90)
                                );

                        default -> true;
                    };

                })
                .filter(candidate ->

                        noticePeriodId == null

                                || noticePeriodId.equals(

                                candidate.get(
                                        "noticePeriodId"
                                )

                        )

                )

                .toList();




    }

    public List<JobApplication>
    getAppliedJobs(String userId) {

        return jobApplicationRepository
                .findByJobSeekerProfile_UserDetails_UserId(
                        userId
                );
    }

    @Transactional
    public void activateJob(Long jobId, String callerUserId) {

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new JobNotFoundException("Job not found: " + jobId));

        if (!job.getCreatedByUserId().equals(callerUserId)) {
            log.warn("Blocked IDOR attempt on job activate :: caller={} job={} owner={}",
                    callerUserId, jobId, job.getCreatedByUserId());
            throw new UnauthorizedAccessException("Caller does not own this job");
        }

        job.setActive(true);
        jobRepository.save(job);
    }

    @Transactional
    public void deactivateJob(Long jobId, String callerUserId) {

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new JobNotFoundException("Job not found: " + jobId));

        if (!job.getCreatedByUserId().equals(callerUserId)) {
            log.warn("Blocked IDOR attempt on job deactivate :: caller={} job={} owner={}",
                    callerUserId, jobId, job.getCreatedByUserId());
            throw new UnauthorizedAccessException("Caller does not own this job");
        }

        job.setActive(false);
        jobRepository.save(job);
    }

    private static final List<String> ALLOWED_ROLES = List.of(
            "role_job_seeker", "role_teacher", "role_student", "role_recruiter"
    );

    @Transactional
    public void updateProfileStatus(String userId, ProfileStatusDTO dto) {

        log.info("Updating profile status :: userId={}, role={}, active={}",
                userId, dto.getRole(), dto.getActive());

        if (!ALLOWED_ROLES.contains(dto.getRole())) {
            log.warn("Rejected profile status update :: unrecognized role={} for userId={}",
                    dto.getRole(), userId);
            throw new InvalidRequestException("Unsupported role: " + dto.getRole());
        }

        switch (dto.getRole()) {

            case "role_job_seeker" -> {
                JobSeekerProfile profile = jobSeekerProfileRepository
                        .findByUserDetailsUserId(userId)
                        .orElseThrow(() -> new ProfileNotFoundException(
                                "Job seeker profile not found for userId: " + userId));
                profile.setActive(dto.getActive());
                jobSeekerProfileRepository.save(profile);
            }

            case "role_teacher" -> {
                TeacherProfile profile = teacherProfileRepository
                        .findByUserDetails_UserId(userId)
                        .orElseThrow(() -> new ProfileNotFoundException(
                                "Teacher profile not found for userId: " + userId));
                profile.setActive(dto.getActive());
                teacherProfileRepository.save(profile);
            }

            case "role_student" -> {
                StudentProfile profile = studentProfileRepository
                        .findByUserDetails_UserId(userId)
                        .orElseThrow(() -> new ProfileNotFoundException(
                                "Student profile not found for userId: " + userId));
                profile.setActive(dto.getActive());
                studentProfileRepository.save(profile);
            }

            case "role_recruiter" -> {
                UserDetails user = userDetailsRepository.findByUserId(userId);
                if (user == null) {
                    log.warn("Profile status update failed \u2014 user not found, userId={}", userId);
                    throw new UserNotFoundException("User not found for userId: " + userId);
                }
                user.setActive(dto.getActive());
                userDetailsRepository.save(user);
            }

            default -> throw new InvalidRequestException("Unsupported role: " + dto.getRole());
        }

        log.info("Profile status updated successfully :: userId={}, role={}, active={}",
                userId, dto.getRole(), dto.getActive());
    }
    public List<NoticePeriod> getNoticePeriods() {

        return noticePeriodRepository.findAll();

    }


    public List<LicenseType> getLicenseTypes() {

        return licenseTypeRepository.findAll();

    }

    public List<VehicleType> getVehicleTypes(){
        return  vehicleTypeRepository.findAll();
    }

    public List<MedicalQualification> getMedicalQualifications() {
        return medicalQualificationRepository.findAll();
    }

    public List<MedicalSpecialization> getMedicalSecialization(){
        return medicalSpecializationRepository.findAll();
    }

    public boolean hasApplied(
            Long jobId,
            String userId) {

        return jobApplicationRepository
                .existsByJob_IdAndJobSeekerProfile_UserDetails_UserId(
                        jobId,
                        userId
                );

    }

    public List<JobSearchResponseDTO> getAllJobs(
            String searchText,
            List<String> locations,
            String employmentType,
            List<String> skills,
            String experienceRange,
            String postedDate,
            String salaryRange,
            String workMode,
            Long categoryId,
            String userId,
            int page,
            int size) {

        final BigDecimal filterMinSalary;
        final BigDecimal filterMaxSalary;

        if (salaryRange != null
                && !salaryRange.isBlank()) {

            String[] range =
                    salaryRange.split("-");

            filterMinSalary =
                    new BigDecimal(range[0]);

            filterMaxSalary =
                    new BigDecimal(range[1]);

        } else {

            filterMinSalary = null;

            filterMaxSalary = null;
        }

        final Integer filterMinExperience;
        final Integer filterMaxExperience;

        if (experienceRange != null
                && !experienceRange.isBlank()) {

            String[] range =
                    experienceRange.split("-");

            filterMinExperience =
                    Integer.parseInt(
                            range[0]
                    );

            filterMaxExperience =
                    Integer.parseInt(
                            range[1]
                    );

        } else {

            filterMinExperience = null;

            filterMaxExperience = null;

        }




        Long resolvedCategoryId = categoryId;

        if (resolvedCategoryId == null && userId != null && !userId.isBlank()) {

            resolvedCategoryId = jobSeekerProfileRepository
                    .findByUserDetailsUserId(userId)
                    .map(JobSeekerProfile::getSkillId)
                    .orElse(null);
        }

        String categoryTag = null;

        if (resolvedCategoryId != null) {

            String skillName = skillRepository
                    .findById(resolvedCategoryId)
                    .map(Skill::getSkillName)
                    .orElse(null);

            categoryTag = adzunaService.resolveCategoryTag(skillName);
        }

        final Long categoryFilterId = resolvedCategoryId;
        boolean filtersApplied =

                (searchText != null
                        && !searchText.isBlank())

                        || (locations != null
                        && !locations.isEmpty())

                        || (employmentType != null
                        && !employmentType.isBlank())

                        || (skills != null
                        && !skills.isEmpty())

                        || (experienceRange != null
                        && !experienceRange.isBlank())

                        || (postedDate != null
                        && !postedDate.isBlank())

                        || (salaryRange != null
                        && !salaryRange.isBlank())

                        || (workMode != null
                        && !workMode.isBlank());

        List<JobSearchResponseDTO> result =
                new ArrayList<>();

        // Local Jobs - restricted to the user's associated category
        // (this is priority #1: our own DB jobs come first)

        List<JobSearchResponseDTO> localJobs;

        if (!filtersApplied) {

            localJobs =
                    jobRepository
                            .findAllByOrderByCreatedAtDesc()
                            .stream()
                            .filter(job ->
                                    categoryFilterId == null
                                            || categoryFilterId.equals(
                                            job.getCategoryId()
                                    )
                            )
                            .map(this::convertToResponse)
                            .toList();

        } else {

            localJobs =
                    jobRepository
                            .findAllByOrderByCreatedAtDesc()
                            .stream()
                            .map(this::convertToResponse)
                            .toList();

        }

        result.addAll(localJobs);

        // Adzuna Jobs - restricted to the matching Adzuna category tag
        // (this is priority #2: external jobs are appended after ours)

        String firstLocation =
                locations != null && !locations.isEmpty()
                        ? locations.get(0)
                        : null;
        String adzunaCategoryTag =
                filtersApplied
                        ? null
                        : categoryTag;

// CategoryFieldService.java — in getAllJobs(), replace the direct call:
        List<JobSearchResponseDTO> adzunaJobs;
        try {
            adzunaJobs = adzunaService.getJobs(
                    searchText != null && !searchText.isBlank() ? searchText : "jobs",
                    firstLocation != null && !firstLocation.isBlank() ? firstLocation : "India",
                    adzunaCategoryTag
            );
        } catch (Exception e) {
            log.warn("Adzuna API call failed, continuing with local jobs only :: {}", e.getMessage());
            adzunaJobs = List.of();
        }

        result.addAll(adzunaJobs);

        // Search Filters

        result = result.stream()

                .filter(job ->

                        searchText == null
                                || searchText.isBlank()
                                || (job.getTitle() != null
                                && job.getTitle()
                                .toLowerCase()
                                .contains(
                                        searchText.toLowerCase()
                                ))

                )

                .filter(job ->

                        locations == null
                                || locations.isEmpty()
                                || locations.stream().anyMatch(requested ->
                                requested != null
                                        && !requested.isBlank()
                                        && job.getLocation() != null
                                        && job.getLocation()
                                        .toLowerCase()
                                        .contains(requested.toLowerCase())
                        )

                )

                .filter(job ->

                        employmentType == null
                                || employmentType.isBlank()
                                || (job.getEmploymentType() != null
                                && job.getEmploymentType()
                                .equalsIgnoreCase(
                                        employmentType
                                ))

                )

                /*
                 * Skill and experience data only exists for EduTecJob's own
                 * postings, not for jobs pulled in from Adzuna. So external
                 * jobs are left untouched by these two filters rather than
                 * being dropped for lack of data.
                 */
                .filter(job ->

                        skills == null
                                || skills.isEmpty()
                                || (!Boolean.TRUE.equals(
                                job.getExternalJob()
                        ) && getJobSkillNames(
                                Long.valueOf(job.getJobId())
                        ).stream().anyMatch(skillName ->
                                skills.stream()
                                        .anyMatch(requested ->
                                                requested != null
                                                        && !requested.isBlank()
                                                        && skillName
                                                        .toLowerCase()
                                                        .contains(requested.toLowerCase())
                                        ))))

                .filter(job ->

                        Boolean.TRUE.equals(job.getExternalJob())
                                || (filterMinExperience == null
                                && filterMaxExperience == null)
                                || (
                                (filterMinExperience == null
                                        || job.getMaxExperience() == null
                                        || job.getMaxExperience() >= filterMinExperience)

                                        &&

                                        (filterMaxExperience == null
                                                || job.getMinExperience() == null
                                                || job.getMinExperience() <= filterMaxExperience)
                        )

                )
                .filter(job -> {

                    if (postedDate == null
                            || postedDate.isBlank()) {

                        return true;
                    }

                    if (job.getCreatedAt() == null) {

                        return false;
                    }

                    LocalDateTime now =
                            LocalDateTime.now();

                    return switch (postedDate) {

                        case "TODAY" ->
                                job.getCreatedAt()
                                        .toLocalDate()
                                        .equals(
                                                now.toLocalDate()
                                        );

                        case "LAST_7_DAYS" ->
                                job.getCreatedAt()
                                        .isAfter(
                                                now.minusDays(7)
                                        );

                        case "LAST_30_DAYS" ->
                                job.getCreatedAt()
                                        .isAfter(
                                                now.minusDays(30)
                                        );

                        default -> true;
                    };

                })

                .filter(job -> {

                    if (filterMinSalary == null
                            && filterMaxSalary == null) {

                        return true;
                    }

                    BigDecimal jobMinSalary =
                            job.getMinSalary();

                    BigDecimal jobMaxSalary =
                            job.getMaxSalary();

                    if (jobMinSalary == null
                            && jobMaxSalary == null) {

                        return false;
                    }

                    if (filterMinSalary != null) {

                        if (jobMaxSalary == null
                                || jobMaxSalary.compareTo(
                                filterMinSalary
                        ) < 0) {

                            return false;
                        }
                    }

                    if (filterMaxSalary != null) {

                        if (jobMinSalary == null
                                || jobMinSalary.compareTo(
                                filterMaxSalary
                        ) > 0) {

                            return false;
                        }
                    }

                    return true;

                })
                .filter(job ->

                        workMode == null
                                || workMode.isBlank()
                                || (job.getWorkMode() != null
                                && job.getWorkMode()
                                .equalsIgnoreCase(
                                        workMode
                                ))

                )


                .toList();

        // Keep EduTecJob jobs first
        result = new ArrayList<>(result);
        result.sort(
                (a, b) -> Boolean.compare(
                        a.getExternalJob(),
                        b.getExternalJob()
                )
        );

        // Pagination

        int start = page * size;

        if (start >= result.size()) {

            return List.of();

        }

        int end = Math.min(
                start + size,
                result.size()
        );

        return result.subList(
                start,
                end
        );
    }

    private List<String> getJobSkillNames(Long jobId) {

        List<JobDynamicRequirement> requirements =
                jobDynamicRequirementRepository.findByJobId(jobId);

        List<String> skillNames = new ArrayList<>();

        for (JobDynamicRequirement requirement : requirements) {

            if (!"skills".equalsIgnoreCase(requirement.getFieldKey())) {
                continue;
            }

            String value = requirement.getFieldValue();

            if (value == null || value.isBlank()) {
                continue;
            }

            String[] ids = value.replace("[", "")
                    .replace("]", "")
                    .split(",");

            for (String id : ids) {

                if (id.trim().isEmpty() || !id.trim().matches("\\d+")) {
                    continue;
                }

                subSkillRepository.findById(Long.parseLong(id.trim()))
                        .ifPresent(subSkill -> skillNames.add(subSkill.getName()));
            }
        }

        return skillNames;
    }

    private JobSearchResponseDTO convertToResponse(
            Job job) {

        JobSearchResponseDTO dto = new JobSearchResponseDTO();

        dto.setJobId(String.valueOf(job.getId()));

        dto.setTitle(job.getTitle());

        dto.setLocation(job.getLocation());

        dto.setDescription(job.getDescription());

        Company company = companyRepository
                .findById(job.getCompanyId())
                .orElse(null);
        dto.setCompanyName(company != null
                ? company.getCompanyName()
                : null
        );

        dto.setMinSalary(job.getMinSalary());

        dto.setMinExperience(job.getMinExperience());

        dto.setMaxExperience(job.getMaxExperience());

        dto.setMaxSalary(job.getMaxSalary());

        dto.setEmploymentType(job.getEmploymentType());

        dto.setCreatedAt(job.getCreatedAt());

        dto.setSource("EDUTECJOB");

        dto.setExternalJob(false);

        return dto;
    }

    @Transactional
    public String saveJob(SaveJobDTO dto) {

        boolean alreadySaved = savedJobRepository
                .existsByUserIdAndJobId(
                        dto.getUserId(),
                        dto.getJobId()
                );

        if (alreadySaved) {

            return "Job Already Saved";

        }

        SavedJob job = new SavedJob();

        job.setUserId(dto.getUserId());

        job.setJobId(dto.getJobId());

        job.setExternalJob(dto.getExternalJob());

        job.setTitle(dto.getTitle());

        job.setCompanyName(dto.getCompanyName());

        job.setLocation(dto.getLocation());

        job.setApplyUrl(dto.getApplyUrl());

        job.setSavedAt(LocalDateTime.now());

        savedJobRepository.save(job);

        return "Job Saved Successfully";
    }

    public List<SavedJob> getSavedJobs(
            String userId) {

        return savedJobRepository
                .findByUserId(userId);

    }

    // CategoryFieldService.java — unlockContact method
    @Transactional
    public String unlockContact(String recruiterUserId, String candidateUserId) {

        log.info("Unlock contact requested. recruiter:{} candidate:{}", recruiterUserId, candidateUserId);

        UserDetails recruiter = userDetailsRepository.findByUserId(recruiterUserId);
        if (recruiter == null) {
            log.warn("Recruiter not found for userId:{}", recruiterUserId);
            throw new UserNotFoundException("Recruiter not found");
        }

        UserDetails candidate = userDetailsRepository.findByUserId(candidateUserId);
        if (candidate == null) {
            log.warn("Candidate not found for userId:{}", candidateUserId);
            throw new UserNotFoundException("Candidate not found");
        }

        boolean alreadyUnlocked = contactUnlockRepository
                .existsByUnlockedBy_UserIdAndTargetUser_UserId(recruiterUserId, candidateUserId);

        if (alreadyUnlocked) {
            log.info("Contact already unlocked. recruiter:{} candidate:{}", recruiterUserId, candidateUserId);
            return "Already Unlocked";
        }

        // Row-locked read — same pattern as payFromWallet/viewUserProfile, prevents concurrent double-charge
        Wallet recruiterWallet = walletRepository.findByUserDetails_IdForUpdate(recruiter.getId())
                .orElseThrow(() -> {
                    log.warn("Wallet not found for recruiter:{}", recruiterUserId);
                    return new WalletNotFoundException("Wallet not found");
                });

        BigDecimal unlockCost =
                "INR".equalsIgnoreCase(recruiterWallet.getCurrencyCode())
                        ? BigDecimal.TEN
                        : BigDecimal.ONE;
        if (recruiterWallet.getBalance().compareTo(unlockCost) < 0) {
            log.warn("Insufficient balance for contact unlock. recruiter:{} balance:{} required:{}",
                    recruiterUserId, recruiterWallet.getBalance(), unlockCost);
            Currency currency = currencyRepository
                    .findById(recruiterWallet.getCurrencyCode())
                    .orElseThrow();

            throw new InsufficientBalanceException(
                    "Need at least "
                            + currency.getSymbol()
                            + unlockCost
                            + " to unlock contact details."
            );
        }

        recruiterWallet.setBalance(recruiterWallet.getBalance().subtract(unlockCost));
        walletRepository.save(recruiterWallet);

        WalletTransaction transaction = new WalletTransaction();
        transaction.setWalletId(recruiterWallet.getWalletId());
        transaction.setAmount(unlockCost);
        transaction.setCurrencyCode(recruiterWallet.getCurrencyCode());
        transaction.setTxnType("CONTACT_UNLOCK");
        transaction.setStatus("SUCCESS");
        walletTransactionRepository.save(transaction);

        ContactUnlock unlock = new ContactUnlock();
        unlock.setUnlockedBy(recruiter);
        unlock.setTargetUser(candidate);
        unlock.setTargetType("CONTACT");
        unlock.setAmountPaid(unlockCost);
        unlock.setUnlockedAt(LocalDateTime.now());

        try {
            contactUnlockRepository.save(unlock);
        } catch (DataIntegrityViolationException e) {
            // Concurrent request already unlocked this pair — refund the charge we just made.
            log.warn("Concurrent duplicate unlock detected, reverting charge. recruiter:{} candidate:{}",
                    recruiterUserId, candidateUserId);
            recruiterWallet.setBalance(recruiterWallet.getBalance().add(unlockCost));
            walletRepository.save(recruiterWallet);
            return "Already Unlocked";
        }

        log.info("Contact unlocked successfully. recruiter:{} candidate:{} remainingBalance:{}",
                recruiterUserId, candidateUserId, recruiterWallet.getBalance());

        return "Contact Unlocked Successfully";
    }

    public boolean isContactUnlocked(
            String recruiterUserId,
            String candidateUserId
    ) {

        return contactUnlockRepository
                .existsByUnlockedBy_UserIdAndTargetUser_UserId(
                        recruiterUserId,
                        candidateUserId
                );

    }

    public List<MachineExpertise> getMachineExpertise() {
        return machineExpertiseRepository.findAll();
    }

    public List<QualityStandard> getQualityStandards() {
        return qualityStandardRepository.findAll();
    }

    public List<SafetyCertification> getSafetyCertifications() {
        return safetyCertificationRepository.findAll();
    }

    public List<ProductionLineType> getProductionLineTypes() {
        return productionLineTypeRepository.findAll();
    }

    public List<SalesDomainExpertise> getSalesDomainExpertise(){
        return salesDomainExpertiseRepository.findAll();
    }

    public List<MarketingTool> getMarketingTools() {
        return marketingToolRepository.findAll();
    }

    public List<PreferredSalesType> getPreferredSalesTypes() {
        return preferredSalesTypeRepository.findAll();
    }

    public List<FinanceDomainExpertise> getFinanceDomainExpertise(){
        return financeDomainExpertiseRepository.findAll();
    }

    public List<FinanceCertifications> getFinanceCertifications(){
        return financeCertificationsRepository.findAll();
    }

    public List<FinanceSoftware> getFinanceSoftware(){
        return financeSoftwareRepository.findAll();
    }

    public List<CompetitiveExams> getCompetitiveExams(){
        return competitiveExamRepository.findAll();
    }

    public List<GovernmentJobCategory> getGovernmentJobCategories(){
        return governmentJobCategoryRepository.findAll();
    }

    public List<HospitalityDomain> getHospitalityDomain(){
        return hospitalityDomainRepository.findAll();
    }

    public List<HospitalityCertification> getHospitalityCertifications(){
        return hospitalityCertificationRepository.findAll();
    }


    private final Map<String, MasterConfig>
            MASTER_CONFIGS = Map.ofEntries(

            Map.entry(
                    "machineExpertise",
                    new MasterConfig(
                            "machine_expertise",
                            "expertise_name"
                    )
            ),

            Map.entry(
                    "qualityStandards",
                    new MasterConfig(
                            "quality_standards",
                            "quality_standard_name"
                    )
            ),

            Map.entry(
                    "safetyCertifications",
                    new MasterConfig(
                            "safety_certifications",
                            "safety_certification_name"
                    )
            ),

            Map.entry(
                    "salesDomainExpertise",
                    new MasterConfig(
                            "sales_domain_expertise",
                            "sales_domain_name"
                    )
            ),

            Map.entry(
                    "marketingTools",
                    new MasterConfig(
                            "marketing_tools",
                            "marketing_tool_name"
                    )
            ),

            Map.entry(
                    "financeDomainExpertise",
                    new MasterConfig(
                            "finance_domain_expertise",
                            "finance_domain_name"
                    )
            ),

            Map.entry(
                    "financeCertifications",
                    new MasterConfig(
                            "finance_certifications",
                            "finance_certification_name"
                    )
            ),

            Map.entry(
                    "financeSoftware",
                    new MasterConfig(
                            "finance_software",
                            "finance_software_name"
                    )
            ),

            Map.entry(
                    "competitiveExams",
                    new MasterConfig(
                            "competitive_exams",
                            "exam_name"
                    )
            ),

            Map.entry(
                    "governmentJobCategories",
                    new MasterConfig(
                            "government_job_category",
                            "government_job_category_name"
                    )
            ),

            Map.entry(
                    "hospitalityDomains",
                    new MasterConfig(
                            "hospitality_domains",
                            "hospitality_domain_name"
                    )
            ),

            Map.entry(
                    "hospitalityCertifications",
                    new MasterConfig(
                            "hospitality_certifications",
                            "hospitality_certification_name"
                    )
            ),
            Map.entry("companies",
                    new MasterConfig("companies", "company_name")

            )
    );
    public Map<String,Object> createMasterValue(
            MasterValueRequest request
    ) {

        MasterConfig config =
                MASTER_CONFIGS.get(
                        request.getType()
                );

        if(config == null){

            throw new RuntimeException(
                    "Invalid master type"
            );

        }

        String findSql =
                String.format(
                        """
                        select id
                        from %s
                        where lower(%s)=lower(?)
                        """,
                        config.getTableName(),
                        config.getColumnName()
                );

        List<Long> existingIds =
                jdbcTemplate.queryForList(
                        findSql,
                        Long.class,
                        request.getValue()
                );

        if(!existingIds.isEmpty()){

            return Map.of(
                    "id",
                    existingIds.get(0)
            );

        }

        String insertSql =
                String.format(
                        """
                        insert into %s(%s,active)
                        values (?,true)
                        """,
                        config.getTableName(),
                        config.getColumnName()
                );

        jdbcTemplate.update(
                insertSql,
                request.getValue()
        );

        Long id =
                jdbcTemplate.queryForObject(
                        findSql,
                        Long.class,
                        request.getValue()
                );

        return Map.of(
                "id",
                id
        );

    }
    @Transactional
    public String shortlistCandidate(
            String recruiterUserId,
            String candidateUserId) {

        if (candidateShortlistRepository
                .existsByRecruiterUserIdAndCandidateUserId(
                        recruiterUserId,
                        candidateUserId)) {

            return "Candidate already shortlisted";
        }

        CandidateShortlist shortlist =
                new CandidateShortlist();

        shortlist.setRecruiterUserId(recruiterUserId);
        shortlist.setCandidateUserId(candidateUserId);
        shortlist.setShortlistedAt(LocalDateTime.now());

        candidateShortlistRepository.save(shortlist);

        return "Candidate shortlisted successfully";
    }
    public Long getShortlistedCount(
            String recruiterUserId) {

        return candidateShortlistRepository
                .countByRecruiterUserId(
                        recruiterUserId);
    }
    public List<ShortlistedCandidateDTO> getShortlistedCandidates(
            String recruiterUserId) {

        List<CandidateShortlist> shortlist =
                candidateShortlistRepository
                        .findByRecruiterUserId(recruiterUserId);

        List<ShortlistedCandidateDTO> result =
                new ArrayList<>();

        for (CandidateShortlist item : shortlist) {

            UserDetails candidate =
                    userDetailsRepository
                            .findByUserId(item.getCandidateUserId());

            if (candidate == null) {
                continue;
            }

            ShortlistedCandidateDTO dto =
                    new ShortlistedCandidateDTO();

            dto.setUserId(candidate.getUserId());
            dto.setProfileId(candidate.getJobSeekerProfile().getId());

            dto.setFullName(
                    candidate.getFirstName() + " "
                            + candidate.getLastName()
            );
            if (candidate.getJobSeekerProfile() != null) {

                dto.setLocation(
                        candidate.getJobSeekerProfile()
                                .getCurrentLocation()
                );

            } else {

                dto.setLocation("");

            }



            if (candidate.getJobSeekerProfile() != null) {

                dto.setHeadline(
                        candidate.getJobSeekerProfile()
                                .getHeadLine()
                );

            } else {

                dto.setHeadline("");

            }

            result.add(dto);
        }

        return result;
    }
    @Transactional
    public String removeShortlist(
            String recruiterUserId,
            String candidateUserId) {

        candidateShortlistRepository
                .deleteByRecruiterUserIdAndCandidateUserId(
                        recruiterUserId,
                        candidateUserId
                );

        return "Shortlist removed successfully";
    }
    private static final Map<String, String> DYNAMIC_ID_FIELD_TABLES = Map.ofEntries(
            Map.entry("licenseType", "license_types,license_type_name"),
            Map.entry("vehicleTypesDriven", "vehicle_types,vehicle_type_name"),
            Map.entry("medicalQualification", "medical_qualifications,qualification_name"),
            Map.entry("medicalSpecializations", "medical_specializations,specialization_name"),
            Map.entry("noticePeriod", "notice_periods,notice_period_name"),
            Map.entry("currentCompany", "companies,company_name"),
            Map.entry("teachingLevels", "teaching_levels,level_name"),
            Map.entry("machineExpertise", "machine_expertise,expertise_name"),
            Map.entry("qualityStandards", "quality_standards,quality_standard_name"),
            Map.entry("safetyCertifications", "safety_certifications,safety_certification_name"),
            Map.entry("productionLineType", "production_line_type,production_line_type_name"),
            Map.entry("salesDomainExpertise", "sales_domain_expertise,sales_domain_name"),
            Map.entry("marketingTools", "marketing_tools,marketing_tool_name"),
            Map.entry("preferredSalesType", "preferred_sales_type,preferred_sales_type_name"),
            Map.entry("financeDomainExpertise", "finance_domain_expertise,finance_domain_name"),
            Map.entry("financeCertifications", "finance_certifications,finance_certification_name"),
            Map.entry("financeSoftwareProficiency", "finance_software,finance_software_name"),
            Map.entry("examsQualified", "competitive_exams,exam_name"),
            Map.entry("govJobCategory", "government_job_category,government_job_category_name"),
            Map.entry("hospitalityCertifications", "hospitality_certifications,hospitality_certification_name"),
            Map.entry("hospitalityDomain", "hospitality_domains,hospitality_domain_name"),
            Map.entry("subjectExpertise", "sub_skill,name")
    );

    private Map<String, Object> resolveDynamicFieldsForDisplay(Map<String, String> rawFields) {


        Map<String, Object> resolved = new HashMap<>();

        for (Map.Entry<String, String> entry : rawFields.entrySet()) {

            String fieldKey = entry.getKey();
            String rawValue = entry.getValue();

            if ("skills".equalsIgnoreCase(fieldKey)) {
                resolved.put(fieldKey, resolveSkillIdsToNames(rawValue));
                continue;
            }

            String tableConfig = DYNAMIC_ID_FIELD_TABLES.get(fieldKey);
            System.out.println(
                    "FIELD = " + fieldKey +
                            " VALUE = " + rawValue
            );

            if (tableConfig == null) {
                // Not an ID-backed field (e.g. drivingExperience, hasAccidentHistory) — pass through as-is
                resolved.put(fieldKey, rawValue);
                continue;
            }

            String[] parts = tableConfig.split(",");
            String tableName = parts[0];
            String columnName = parts[1];

            if (rawValue != null && rawValue.trim().startsWith("[")) {
                // Multi-select field, e.g. "[5, 4, 6]"
                List<String> ids = Arrays.stream(rawValue.replace("[", "").replace("]", "").split(","))
                        .map(String::trim)
                        .filter(id -> id.matches("\\d+"))
                        .toList();

                List<String> names = ids.stream()
                        .map(id -> lookupNameById(tableName, columnName, Long.parseLong(id)))
                        .filter(Objects::nonNull)
                        .toList();

                resolved.put(fieldKey, names);
            } else if (rawValue != null && rawValue.matches("\\d+")) {
                // Single-select field, e.g. "1"
                String name = lookupNameById(tableName, columnName, Long.parseLong(rawValue));
                resolved.put(fieldKey, name != null ? name : rawValue);
            } else {
                resolved.put(fieldKey, rawValue);
            }
        }

        return resolved;
    }

    private String lookupNameById(String tableName, String columnName, Long id) {
        try {
            String sql = String.format("select %s from %s where id = ?", columnName, tableName);
            return jdbcTemplate.queryForObject(sql, String.class, id);
        } catch (Exception e) {
            log.warn("Failed to resolve dynamic field id. table:{} id:{}", tableName, id);
            return null;
        }
    }

    private List<String> resolveSkillIdsToNames(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) return List.of();
        String[] ids = rawValue.replace("[", "").replace("]", "").split(",");
        List<String> names = new ArrayList<>();
        for (String id : ids) {
            if (id.trim().isEmpty() || !id.trim().matches("\\d+")) continue;
            subSkillRepository.findById(Long.parseLong(id.trim()))
                    .ifPresent(subSkill -> names.add(subSkill.getName()));
        }
        return names;
    }




}