package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.event.ProfileSkillsUpdatedEvent;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.utility.Constants;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class UserProfileService {

    private static final Logger logger = LoggerFactory.getLogger(UserProfileService.class);
    private final TeacherProfileRepository teacherProfileRepository;
    private final TeacherProfileSkillRepository teacherProfileSkillRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final StudentProfileInterestRepository studentProfileInterestRepository;
    private final JobSeekerProfileRepository jobSeekerProfileRepository;
    private final RecruiterProfileRepository recruiterProfileRepository;
    private final UserDetailsRepository userDetailsRepository;
    private final SubSkillRepository subSkillRepository;
    private final QualificationRepository qualificationRepository;
    private final S3Service s3Service;
    private final ApplicationEventPublisher eventPublisher;
    private final KeycloakService keycloakService;

    @Transactional
    public void saveUserProfile(UserDetailsDTO dto) {
        UserDetails user = getUser(dto.getUserId());
        String previousPhoto = user.getProfilePhoto();
        updateBasicInfo(user, dto);
        saveAddress(user, dto.getAddress());
        saveTeacherProfile(user, dto.getTeacherProfile());
        saveStudentProfile(user, dto.getStudentProfile());
        saveJobSeekerProfile(user, dto.getJobSeekerProfile());
        saveRecruiterProfile(user, dto.getRecruiterProfile());
        userDetailsRepository.save(user);
        logger.info("Profile saved successfully. userId:{}", user.getUserId());

        String newPhoto = user.getProfilePhoto();
        if (previousPhoto != null && !previousPhoto.isBlank()
                && !previousPhoto.equals(newPhoto)
                && previousPhoto.startsWith(Constants.PROFILE_PHOTO_S3_PREFIX)) {
            s3Service.deleteObject(previousPhoto);
        }
    }

    @Transactional
    public void saveJobSeekerProfile(JobSeekerProfileDTO dto) {
        UserDetails userDetails = userDetailsRepository.findByUserId(dto.getUserId());
        if (userDetails == null) {
            throw new RuntimeException("User not found");
        }
        JobSeekerProfile profile = jobSeekerProfileRepository.findByUserDetailsUserId(dto.getUserId()).orElse(new JobSeekerProfile());
        profile.setUserDetails(userDetails);
        profile.setHeadLine(dto.getHeadLine());
        profile.setCurrentLocation(dto.getCurrentLocation());
        profile.setAboutMe(dto.getAboutMe());
        profile.setYearsOfExperience(dto.getYearsOfExperience());
        profile.setSkillId(dto.getCategoryId());
        profile.setResumeS3Key(dto.getResumeS3Key());
        profile.setProfileUpdatedAt(LocalDateTime.now());
        String resumeUrl = s3Service.generatePublicLink(dto.getResumeS3Key());
        profile.setResumeUrl(resumeUrl);
        if (dto.getResumeS3Key() != null && !dto.getResumeS3Key().isBlank()) {
            profile.setResumeUpdatedAt(LocalDateTime.now());
            profile.setResumeOriginalName(dto.getResumeOriginalName());
        }
        if (dto.getPhone() != null && !dto.getPhone().isBlank() && !dto.getPhone().equals(userDetails.getPhone())) {
            userDetails.setPhone(dto.getPhone());
            userDetailsRepository.save(userDetails);
        }
        profile.getJobSeekerSkill().clear();
        if (dto.getJobSeekerSkill() != null) {
            for (JobSeekerSkillDTO skillDTO : dto.getJobSeekerSkill()) {
                SubSkill subSkill = subSkillRepository.findById(skillDTO.getSkillId()).orElseThrow(() -> new RuntimeException("Skill not found : " + skillDTO.getSkillId()));
                JobSeekerSkill skill = new JobSeekerSkill();
                skill.setJobSeekerProfile(profile);
                skill.setSubSkill(subSkill);
                profile.getJobSeekerSkill().add(skill);
            }
        }
        if (dto.getQualificationId() != null) {
            Qualification qualification = qualificationRepository.findById(dto.getQualificationId()).orElseThrow(() -> new RuntimeException("Qualification not found"));
            profile.setQualification(qualification);
        }
        profile.setSpecialization(dto.getSpecialization());
        profile.setYearOfPassing(dto.getYearOfPassing());
        dto.setProfileUpdatedAt(profile.getProfileUpdatedAt());
        jobSeekerProfileRepository.save(profile);
    }

    @Transactional
    public void saveJobSeekerProfile(JobSeekerProfileDTO dto, String callerUserId) {
        UserDetails userDetails = userDetailsRepository.findByUserId(callerUserId);
        if (userDetails == null) {
            throw new UserNotFoundException("User not found for userId: " + callerUserId);
        }
        JobSeekerProfile profile = jobSeekerProfileRepository.findByUserDetailsUserId(callerUserId).orElse(new JobSeekerProfile());
        profile.setUserDetails(userDetails);
        profile.setHeadLine(dto.getHeadLine());
        profile.setCurrentLocation(dto.getCurrentLocation());
        profile.setAboutMe(dto.getAboutMe());
        profile.setYearsOfExperience(dto.getYearsOfExperience());
        profile.setSkillId(dto.getCategoryId());
        profile.setResumeS3Key(dto.getResumeS3Key());
        profile.setProfileUpdatedAt(LocalDateTime.now());
        if (dto.getResumeS3Key() != null && !dto.getResumeS3Key().isBlank()) {
            profile.setResumeUpdatedAt(LocalDateTime.now());
            profile.setResumeOriginalName(dto.getResumeOriginalName());
        }
        profile.getJobSeekerSkill().clear();
        if (dto.getJobSeekerSkill() != null) {
            for (JobSeekerSkillDTO skillDTO : dto.getJobSeekerSkill()) {
                SubSkill subSkill = subSkillRepository.findById(skillDTO.getSkillId()).orElseThrow(() -> new SkillNotFoundException("Skill not found : " + skillDTO.getSkillId()));
                JobSeekerSkill skill = new JobSeekerSkill();
                skill.setJobSeekerProfile(profile);
                skill.setSubSkill(subSkill);
                profile.getJobSeekerSkill().add(skill);
            }
        }
        if (dto.getQualificationId() != null) {
            Qualification qualification = qualificationRepository.findById(dto.getQualificationId()).orElseThrow(() -> new QualificationNotFoundException("Qualification not found"));
            profile.setQualification(qualification);
        }
        profile.setSpecialization(dto.getSpecialization());
        profile.setYearOfPassing(dto.getYearOfPassing());
        if (dto.getPhone() != null && !dto.getPhone().isBlank() && !dto.getPhone().equals(userDetails.getPhone())) {
            userDetails.setPhone(dto.getPhone());
            userDetailsRepository.save(userDetails);
        }
        jobSeekerProfileRepository.save(profile);
    }

    @Transactional
    public void deleteResume(String callerUserId) {
        JobSeekerProfile profile = jobSeekerProfileRepository.findByUserDetailsUserId(callerUserId).orElseThrow(() -> new ProfileNotFoundException("Job seeker profile not found for userId: " + callerUserId));
        profile.setResumeS3Key(null);
        profile.setResumeUpdatedAt(null);
        profile.setResumeOriginalName(null);
        jobSeekerProfileRepository.save(profile);
    }

    private void saveRecruiterProfile(UserDetails user, RecruiterProfileDTO dto) {
        if (dto == null) {
            return;
        }
        RecruiterProfile profile = recruiterProfileRepository.findByUserDetails_Id(user.getId()).orElse(new RecruiterProfile());
        profile.setUserDetails(user);
        profile.setCompanyName(dto.getCompanyName());
        profile.setCompanyLogo(dto.getCompanyLogo());
        profile.setWebsite(dto.getWebsite());
        profile.setIndustry(dto.getIndustry());
        profile.setCompanySize(dto.getCompanySize());
        profile.setAboutCompany(dto.getAboutCompany());
        profile.setHeadLine(dto.getHeadLine());
        profile.setCategoryId(dto.getCategoryId());
        recruiterProfileRepository.save(profile);
    }

    private UserDetails getUser(String userId) {
        return userDetailsRepository.findByUserId(userId);
    }

    private void updateBasicInfo(UserDetails user, UserDetailsDTO dto) {
        user.setPhone(dto.getPhone());
        user.setProfilePhoto(dto.getProfilePhoto());   // now an S3 key, e.g. "profile-photos/<userId>/<uuid>.jpg"
        user.setActive(true);
    }

    private void saveAddress(UserDetails user, AddressDTO dto) {
        if (dto == null) {
            return;
        }
        Address address = user.getAddress();
        if (address == null) {
            address = new Address();
            address.setUserDetails(user);
        }
        address.setAddressLine1(dto.getAddressLine1());
        address.setAddressLine2(dto.getAddressLine2());
        address.setCountryCode(dto.getCountryCode());
        address.setStateCode(dto.getStateCode());
        address.setCity(dto.getCity());
        address.setZipCode(dto.getZipCode());
        user.setAddress(address);
    }

    private void saveTeacherProfile(UserDetails user, TeacherProfileDTO dto) {
        if (dto == null) {
            return;
        }
        TeacherProfile profile = teacherProfileRepository.findByUserDetails_UserId(user.getUserId()).orElse(new TeacherProfile());
        profile.setUserDetails(user);
        profile.setHeadline(dto.getHeadline());
        profile.setExperienceYears(dto.getExperienceYears());
        profile.setBudget(dto.getBudget());
        profile.setCurrency(dto.getCurrency());
        profile.setBudgetType(dto.getBudgetType());
        profile.setMode(dto.getMode());
        profile.setQualification(dto.getQualification());
        profile.setGender(dto.getGender());
        profile.setAboutMe(dto.getAboutMe());
        profile.setLanguagesKnown(dto.getLanguagesKnown());
        profile.setActive(true);
        teacherProfileRepository.save(profile);
        saveTeacherSkills(profile, dto.getSkills());
        List<Long> subSkillIds = dto.getSkills() == null ? List.of() : dto.getSkills().stream().map(TeacherProfileSkillDTO::getSubSkillId).filter(Objects::nonNull).toList();
        eventPublisher.publishEvent(new ProfileSkillsUpdatedEvent(this, user.getUserId(), Constants.ROLE_TEACHER, subSkillIds));
    }

    private void saveTeacherSkills(TeacherProfile profile, List<TeacherProfileSkillDTO> skills) {
        if (skills == null) {
            return;
        }
        teacherProfileSkillRepository.deleteByTeacherProfileId(profile.getId());
        List<TeacherProfileSkill> entities = new ArrayList<>();
        for (TeacherProfileSkillDTO dto : skills) {
            if (dto.getSubSkillId() == null) {
                logger.warn("Skipped teacher skill entry with null subSkillId: : profileId={}", profile.getId());
                continue;
            }
            SubSkill subSkill = subSkillRepository.findById(dto.getSubSkillId()).orElseThrow(() -> new RuntimeException("SubSkill not found"));
            TeacherProfileSkill skill = new TeacherProfileSkill();
            skill.setTeacherProfile(profile);
            skill.setSubSkill(subSkill);
            skill.setYearsOfExperience(dto.getYearsOfExperience());
            skill.setPrimarySkill(dto.getPrimarySkill());
            entities.add(skill);
        }
        teacherProfileSkillRepository.saveAll(entities);
    }

    private void saveStudentProfile(UserDetails user, StudentProfileDTO dto) {
        if (dto == null) {
            return;
        }
        StudentProfile profile = studentProfileRepository.findByUserDetails_UserId(user.getUserId()).orElse(new StudentProfile());
        profile.setUserDetails(user);
        profile.setQualification(dto.getQualification());
        profile.setMode(dto.getMode());
        profile.setAboutMe(dto.getAboutMe());
        profile.setBudget(dto.getBudget());
        profile.setCurrency(dto.getCurrency());
        profile.setBudgetType(dto.getBudgetType());
        profile.setGender(dto.getGender());
        profile.setHeadLine(dto.getHeadLine());
        studentProfileRepository.save(profile);
        saveStudentInterests(profile, dto.getInterests());
        List<Long> subSkillIds = dto.getInterests() == null ? List.of() : dto.getInterests().stream().map(StudentProfileInterestDTO::getSubSkillId).filter(Objects::nonNull).toList();
        eventPublisher.publishEvent(new ProfileSkillsUpdatedEvent(this, user.getUserId(), Constants.ROLE_STUDENT, subSkillIds));
    }

    private void saveStudentInterests(StudentProfile profile, List<StudentProfileInterestDTO> interests) {
        if (interests == null) {
            return;
        }
        studentProfileInterestRepository.deleteByStudentProfileId(profile.getId());
        List<StudentProfileInterest> entities = new ArrayList<>();
        for (StudentProfileInterestDTO dto : interests) {
            if (dto.getSubSkillId() == null) {
                logger.warn("Skipped student interest entry with null subSkillId :: profileId={}", profile.getId());
                continue;
            }
            SubSkill subSkill = subSkillRepository.findById(dto.getSubSkillId()).orElseThrow(() -> new RuntimeException("SubSkill not found"));
            StudentProfileInterest interest = new StudentProfileInterest();
            interest.setStudentProfile(profile);
            interest.setSubSkill(subSkill);
            entities.add(interest);
        }
        studentProfileInterestRepository.saveAll(entities);
    }

    private void saveJobSeekerProfile(UserDetails user, JobSeekerProfileDTO dto) {
        if (dto == null) {
            return;
        }
        JobSeekerProfile profile = jobSeekerProfileRepository.findByUserDetails_Id(user.getId()).orElse(new JobSeekerProfile());
        profile.setUserDetails(user);
        profile.setHeadLine(dto.getHeadLine());
        profile.setCurrentLocation(dto.getCurrentLocation());
        profile.setAboutMe(dto.getAboutMe());
        profile.setResumeUrl(dto.getResumeUrl());
        profile.setYearsOfExperience(dto.getYearsOfExperience());
        profile.setProfileUpdatedAt(LocalDateTime.now());
        // Remove existing skills
        profile.getJobSeekerSkill().clear();
        if (dto.getJobSeekerSkill() != null && !dto.getJobSeekerSkill().isEmpty()) {
            for (JobSeekerSkillDTO skillDto : dto.getJobSeekerSkill()) {
                if (skillDto.getSkillId() == null) {
                    continue;
                }
                SubSkill subSkill = subSkillRepository.findById(skillDto.getSkillId()).orElseThrow(() -> new RuntimeException("Skill not found: " + skillDto.getSkillId()));
                JobSeekerSkill skill = new JobSeekerSkill();
                skill.setJobSeekerProfile(profile);
                skill.setSubSkill(subSkill);
                profile.getJobSeekerSkill().add(skill);
            }
        }
        if (dto.getQualificationId() != null) {
            Qualification qualification = qualificationRepository.findById(dto.getQualificationId()).orElseThrow(() -> new RuntimeException("Qualification not found"));
            profile.setQualification(qualification);
        }
        profile.setSpecialization(dto.getSpecialization());
        profile.setYearOfPassing(dto.getYearOfPassing());
        jobSeekerProfileRepository.save(profile);
    }

    @Transactional
    public void deleteAccount(String userId) {
        logger.info("Processing account deletion :: userId={}", userId);
        UserDetails user = userDetailsRepository.findByUserId(userId);
        if (user == null) {
            logger.warn("Account deletion requested for non-existent userId={}", userId);
            throw new UserNotFoundException("User not found for userId: " + userId);
        }
        if (Boolean.TRUE.equals(user.getDeleted())) {
            logger.warn("Account deletion requested for already-deleted userId={}", userId);
            throw new AccountDeletedException("ACCOUNT_DELETED");
        }
        user.setDeleted(true);
        user.setActive(false);
        // email has a DB-level unique constraint -- without freeing it here,
        // a deleted account permanently squats on its email address and
        // blocks anyone (including the original owner) from ever signing up
        // again with it. userId is the Keycloak UUID, so this is always
        // unique and never collides with a future deletion of this same row.
        if (user.getEmail() != null) {
            user.setEmail("deleted-" + userId + "-" + user.getEmail());
        }
        userDetailsRepository.save(user);
        try {
            keycloakService.deleteUserFromKeycloak(userId);
            logger.info("Keycloak account deleted successfully :: userId={}", userId);
        } catch (Exception e) {
            logger.error("Keycloak deletion failed after local DB deletion succeeded — RECONCILIATION NEEDED :: userId={} :: {}", userId, e.getMessage(), e);
        }
        logger.info("Account deletion completed :: userId={}", userId);
    }
}
