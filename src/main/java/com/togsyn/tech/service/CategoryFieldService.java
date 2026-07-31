package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static java.util.Locale.filter;

@Service
public class CategoryFieldService {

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





    public List<CategoryField> getCategoryFields(Long skillId) {

        return categoryFieldRepository.findBySkillId(skillId);

    }



    @Transactional
    public void saveDynamicData(JobSeekerDynamicDataDTO dto) {

        System.out.println("Skills = " + dto.getSkills());

        jobSeekerDynamicDataRepository
                .deleteByUserIdAndSkillId(
                        dto.getUserId(),
                        dto.getSkillId()
                );

        for (Map.Entry<String, Object> entry :
                dto.getDynamicFields().entrySet()) {

            JobSeekerDynamicData data =
                    new JobSeekerDynamicData();

            data.setUserId(dto.getUserId());

            data.setSkillId(dto.getSkillId());

            data.setFieldKey(entry.getKey());

            data.setFieldValue(
                    String.valueOf(entry.getValue())
            );

            jobSeekerDynamicDataRepository.save(data);
        }
        if (dto.getSkills() != null &&
                !dto.getSkills().isEmpty()) {

            JobSeekerDynamicData data =
                    new JobSeekerDynamicData();

            data.setUserId(dto.getUserId());

            data.setSkillId(dto.getSkillId());

            data.setFieldKey("skills");

            data.setFieldValue(
                    dto.getSkills().toString()
            );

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

    public Long saveJob(JobDTO dto) {
        Job job;
        if (dto.getId()!=null){
            job = jobRepository.findById(dto.getId())
                    .orElseThrow();
        } else {
            job = new Job();
            job.setCreatedAt(LocalDateTime.now());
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

        job.setActive(true);
        job.setCreatedAt(LocalDateTime.now());

        Job savedJob = jobRepository.save(job);

        return savedJob.getId();
    }

    public Map<String, Object> getJobDynamicRequirements(
            Long jobId) {

        List<JobDynamicRequirement> data = jobDynamicRequirementRepository
                        .findByJobId(jobId);

        Map<String, Object> result = new HashMap<>();

        for (JobDynamicRequirement item : data) {
            if ("skills".equalsIgnoreCase(
                    item.getFieldKey())) {

                String value =
                        item.getFieldValue();

                String[] ids =
                        value.replace("[", "")
                                .replace("]", "")
                                .split(",");

                List<Long> skillIds =
                        new ArrayList<>();

                for (String id : ids) {

                    if (!id.trim().isEmpty()) {

                        if (id.trim().matches("\\d+")) {

                            skillIds.add(
                                    Long.parseLong(
                                            id.trim()
                                    )
                            );

                        }
                    }
                }

                result.put(
                        "skills",
                        skillIds
                );

            } else {

                result.put(
                        item.getFieldKey(),
                        item.getFieldValue()
                );

            }


        }

        return result;
    }

    public List<CategoryField>
    getRecruiterCategoryFields(
            Long skillId) {

        return categoryFieldRepository
                .findBySkillIdAndRecruiterVisibleTrue(
                        skillId
                );

    }

    public List<Job> getJobs() {

        return jobRepository
                .findAllByOrderByCreatedAtDesc()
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
    public long getJobCount() {

        return jobRepository.count();

    }

    @Transactional
    public String applyJob(
            ApplyJobDTO dto) {

        JobSeekerProfile profile =
                jobSeekerProfileRepository
                        .findByUserDetailsUserId(
                                dto.getUserId()
                        )
                        .orElseThrow();

        Job job =
                jobRepository
                        .findById(
                                dto.getJobId()
                        )
                        .orElseThrow();

        boolean alreadyApplied = jobApplicationRepository
                        .existsByJobIdAndJobSeekerProfile_Id(
                                job.getId(),
                                profile.getId()
                        );

        if (alreadyApplied) {

            return "Already Applied";

        }

        JobApplication application =
                new JobApplication();

        application.setJob(job);

        application.setJobSeekerProfile(
                profile
        );

        application.setStatus(
                ApplicationStatus.APPLIED
        );

        application.setAppliedAt(
                LocalDateTime.now()
        );

        application.setUpdatedAt(
                LocalDateTime.now()
        );

        jobApplicationRepository.save(
                application
        );

        return "Application Submitted Successfully";

    }



    public long getAppliedJobCount(String userId) {

        return jobApplicationRepository.findByJobSeekerProfile_UserDetails_UserId(
                        userId
                )
                .size();

    }

    public List<JobApplication>
    getApplicants(Long jobId) {

        return jobApplicationRepository
                .findByJob_Id(jobId);

    }

    public JobSeekerProfile getCandidateProfile(
            Long profileId) {

        return jobSeekerProfileRepository
                .findById(profileId)
                .orElseThrow();

    }


    public long getApplicantsCount() {

        return jobApplicationRepository.count();

    }



    public List<Map<String, Object>> getMatchingCandidates(
            String skill,
            String location,
            String experience,
            int page,
            int size){

        Job latestJob = jobRepository.findTopByOrderByCreatedAtDesc();

        Long categoryId = latestJob.getCategoryId();

        List<JobSeekerProfile> candidates = jobSeekerProfileRepository
                        .findBySkillIdAndActiveTrue(categoryId);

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

                    for (JobSeekerDynamicData data : dynamicData) {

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
                            "skills",
                            skillNames
                    );
                    boolean applied =
                            !jobApplicationRepository
                                    .findByJobSeekerProfile_UserDetails_UserId(
                                            profile.getUserDetails()
                                                    .getUserId()
                                    )
                                    .isEmpty();
                    candidate.put(
                            "applied",
                            applied
                    );

                    return candidate;

                })

                .filter(candidate ->

                        skill == null
                                || skill.isBlank()
                                || ((List<String>) candidate.get("skills"))
                                .stream()
                                .anyMatch(s ->
                                        s.toLowerCase()
                                                .contains(
                                                        skill.toLowerCase()
                                                )
                                )

                )

                .filter(candidate ->

                        location == null
                                || location.isBlank()
                                || String.valueOf(
                                        candidate.get("currentLocation")
                                )
                                .toLowerCase()
                                .contains(
                                        location.toLowerCase()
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
    public void activateJob(
            Long jobId) {

        Job job =
                jobRepository
                        .findById(jobId)
                        .orElseThrow();

        job.setActive(true);

        jobRepository.save(job);

    }

    @Transactional
    public void deactivateJob(
            Long jobId) {

        Job job =
                jobRepository
                        .findById(jobId)
                        .orElseThrow();

        job.setActive(false);

        jobRepository.save(job);

    }

    @Transactional
    public void updateProfileStatus(ProfileStatusDTO dto) {

        switch (dto.getRole()) {

            case "role_job_seeker" -> {
                JobSeekerProfile profile = jobSeekerProfileRepository
                                .findByUserDetailsUserId(dto.getUserId()
                                ).orElseThrow();

                profile.setActive(dto.getActive());
                jobSeekerProfileRepository.save(profile);
            }

            case "role_teacher" -> {

                TeacherProfile profile = teacherProfileRepository
                                .findByUserDetails_UserId(dto.getUserId())
                                .orElseThrow();

                profile.setActive(dto.getActive());

                teacherProfileRepository.save(profile);
            }

            case "role_student" -> {

                StudentProfile profile = studentProfileRepository
                                .findByUserDetails_UserId(dto.getUserId())
                                .orElseThrow();

                profile.setActive(dto.getActive());

                studentProfileRepository.save(profile);
            }

            case "role_recruiter" -> {

                UserDetails user =
                        userDetailsRepository
                                .findByUserId(dto.getUserId());

                user.setActive(dto.getActive());

                userDetailsRepository.save(user);
            }

        }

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
            String location,
            String employmentType,
            int page,
            int size) {

        List<JobSearchResponseDTO> result =
                new ArrayList<>();

        // Local Jobs

        List<JobSearchResponseDTO> localJobs =
                jobRepository.findAllByOrderByCreatedAtDesc()
                        .stream()
                        .map(this::convertToResponse)
                        .toList();

        result.addAll(localJobs);

        // Adzuna Jobs

        List<JobSearchResponseDTO> adzunaJobs =
                adzunaService.getJobs(

                        searchText != null
                                && !searchText.isBlank()
                                ? searchText
                                : "jobs",

                        location != null
                                && !location.isBlank()
                                ? location
                                : "India"
                );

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

                        location == null
                                || location.isBlank()
                                || (job.getLocation() != null
                                && job.getLocation()
                                .toLowerCase()
                                .contains(
                                        location.toLowerCase()
                                ))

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


}