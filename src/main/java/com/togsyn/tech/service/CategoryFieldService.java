package com.togsyn.tech.service;

import com.togsyn.tech.dto.ApplyJobDTO;
import com.togsyn.tech.dto.JobDTO;
import com.togsyn.tech.dto.JobDynamicRequirementDTO;
import com.togsyn.tech.dto.JobSeekerDynamicDataDTO;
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

        Job job = new Job();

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

                String value = item.getFieldValue();

                List<String> skillNames = new ArrayList<>();

                String[] ids = value.replace("[", "")
                                .replace("]", "")
                                .split(",");

                for (String id : ids) {
                    if (!id.trim().isEmpty()) {
                        SubSkill subSkill = subSkillRepository
                                        .findById(Long.parseLong(
                                                        id.trim()))
                                        .orElse(null);
                        if (subSkill != null) {
                            skillNames.add(subSkill.getName());
                        }
                    }
                }
                result.put("skills", skillNames);
            } else {
                result.put(item.getFieldKey(),
                        item.getFieldValue());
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



    public List<Map<String, Object>>
    getMatchingCandidates() {

        Job latestJob = jobRepository.findTopByOrderByCreatedAtDesc();

        Long categoryId = latestJob.getCategoryId();

        List<JobSeekerProfile> candidates = jobSeekerProfileRepository
                        .findBySkillId(categoryId);

        return candidates.stream()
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




    }