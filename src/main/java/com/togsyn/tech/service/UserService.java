package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;


import com.togsyn.tech.entity.*;
import com.togsyn.tech.entity.Currency;
import com.togsyn.tech.event.ProfileSkillsUpdatedEvent;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.utility.JobSeekerProfileMapper;
import com.togsyn.tech.utility.KeycloakUtility;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.jspecify.annotations.NullMarked;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.web.client.RestTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

import com.togsyn.tech.service.S3Service;

@Service
public class UserService {
    private static final Logger logger = LoggerFactory.getLogger(UserService.class);

    @Autowired
    private TeacherProfileRepository teacherProfileRepository;

    @Autowired
    private TeacherProfileSkillRepository teacherProfileSkillRepository;

    @Autowired
    private StudentProfileRepository studentProfileRepository;


    @Autowired
    private JobSeekerProfileRepository jobSeekerProfileRepository;

    @Autowired
    private JobSeekerSkillRepository jobSeekerSkillRepository;

    @Autowired
    private RecruiterProfileRepository recruiterProfileRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private ModelMapper modelMapper;

    @Autowired
    private UserDetailsRepository userDetailsRepository;

    @Autowired
    private WalletService walletService;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletTransactionRepository walletTransactionRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private SubSkillRepository subSkillRepository;

    @Autowired
    private KeycloakUtility keycloakUtility;

    @Autowired
    private KeycloakService keycloakService;

    @Autowired
    private ViewCountRepository viewCountRepository;

    @Autowired
    private NotificationRepository userNotificationRepository;

    @Autowired
    private CountryRepository countryRepository;

    @Autowired
    private StateRepository stateRepository;

    @Autowired
    private StudentProfileInterestRepository studentProfileInterestRepository;

    @Autowired
    private S3Service s3Service;
    @Autowired
    private QualificationRepository qualificationRepository;

    @Autowired
    private CityRepository cityRepository;

    @Autowired
    private JobSeekerProfileMapper jobSeekerProfileMapper;

    @Autowired
    private ContactUnlockRepository contactUnlockRepository;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private CurrencyRepository currencyRepository;



    // ================= SAVE MORE INFO =================

    @Transactional
    public void saveUserProfile(UserDetailsDTO dto) {

        UserDetails user =
                getUser(dto.getUserId());

        updateBasicInfo(user, dto);

        saveAddress(user, dto.getAddress());

//        saveRoles(user, dto.getRoles());

        saveTeacherProfile(user, dto.getTeacherProfile());

        saveStudentProfile(user, dto.getStudentProfile());
        saveJobSeekerProfile(user, dto.getJobSeekerProfile());
        saveRecruiterProfile(user, dto.getRecruiterProfile());


        userDetailsRepository.save(user);

        logger.info(
                "Profile saved successfully. userId:{}",
                user.getUserId());
    }

    @Transactional
    public void saveJobSeekerProfile(JobSeekerProfileDTO dto) {

        UserDetails userDetails = userDetailsRepository
                .findByUserId(dto.getUserId());


        if (userDetails == null) {
            throw new RuntimeException("User not found");
        }



      /*  JobSeekerProfile profile;

        if (dto.getId() != null) {
            profile = jobSeekerProfileRepository
                    .findById(dto.getId())
                    .orElseThrow(() ->
                            new RuntimeException("Profile not found"));
        } else {
            profile = new JobSeekerProfile();
        }*/
        JobSeekerProfile profile =
                jobSeekerProfileRepository
                        .findByUserDetailsUserId(dto.getUserId())
                        .orElse(new JobSeekerProfile());

        profile.setUserDetails(userDetails);
        profile.setHeadLine(dto.getHeadLine());
        profile.setCurrentLocation(dto.getCurrentLocation());
        profile.setAboutMe(dto.getAboutMe());
        profile.setYearsOfExperience(dto.getYearsOfExperience());
        profile.setSkillId(dto.getCategoryId());
        profile.setResumeS3Key(dto.getResumeS3Key());
        profile.setProfileUpdatedAt(LocalDateTime.now());

        String resumeUrl =
                s3Service.generatePublicLink(dto.getResumeS3Key());

        profile.setResumeUrl(resumeUrl);
        if (dto.getResumeS3Key() != null
                && !dto.getResumeS3Key().isBlank()) {

            profile.setResumeUpdatedAt(
                    LocalDateTime.now()
            );

        }
        if (dto.getPhone() != null && !dto.getPhone().isBlank()
                && !dto.getPhone().equals(userDetails.getPhone())) {

            userDetails.setPhone(dto.getPhone());
            userDetailsRepository.save(userDetails);
        }

        profile.getJobSeekerSkill().clear();

        if (dto.getJobSeekerSkill() != null) {

            for (JobSeekerSkillDTO skillDTO : dto.getJobSeekerSkill()) {

                SubSkill subSkill = subSkillRepository
                        .findById(skillDTO.getSkillId())
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Skill not found : "
                                                + skillDTO.getSkillId()));

                JobSeekerSkill skill = new JobSeekerSkill();

                skill.setJobSeekerProfile(profile);
                skill.setSubSkill(subSkill);

                profile.getJobSeekerSkill().add(skill);
            }
        }
        // Educational Information

        if (dto.getQualificationId() != null) {

            Qualification qualification =
                    qualificationRepository
                            .findById(
                                    dto.getQualificationId()
                            )
                            .orElseThrow(() ->
                                    new RuntimeException(
                                            "Qualification not found"
                                    ));

            profile.setQualification(
                    qualification
            );
        }

        profile.setSpecialization(
                dto.getSpecialization()
        );

        profile.setYearOfPassing(
                dto.getYearOfPassing()
        );
        dto.setProfileUpdatedAt(
                profile.getProfileUpdatedAt()
        );


        jobSeekerProfileRepository.save(profile);
    }
    @Transactional
    public void saveJobSeekerProfile(JobSeekerProfileDTO dto, String callerUserId) {

        UserDetails userDetails = userDetailsRepository.findByUserId(callerUserId);

        if (userDetails == null) {
            throw new UserNotFoundException("User not found for userId: " + callerUserId);
        }

        JobSeekerProfile profile =
                jobSeekerProfileRepository
                        .findByUserDetailsUserId(callerUserId)
                        .orElse(new JobSeekerProfile());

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
        }
        // resumeUrl is no longer stored here — see VULN-REC-008 fix below,
        // it's now generated on read as a short-lived presigned URL instead.

        profile.getJobSeekerSkill().clear();

        if (dto.getJobSeekerSkill() != null) {
            for (JobSeekerSkillDTO skillDTO : dto.getJobSeekerSkill()) {
                SubSkill subSkill = subSkillRepository.findById(skillDTO.getSkillId())
                        .orElseThrow(() -> new SkillNotFoundException(
                                "Skill not found : " + skillDTO.getSkillId()));

                JobSeekerSkill skill = new JobSeekerSkill();
                skill.setJobSeekerProfile(profile);
                skill.setSubSkill(subSkill);
                profile.getJobSeekerSkill().add(skill);
            }
        }

        if (dto.getQualificationId() != null) {
            Qualification qualification = qualificationRepository.findById(dto.getQualificationId())
                    .orElseThrow(() -> new QualificationNotFoundException("Qualification not found"));
            profile.setQualification(qualification);
        }

        profile.setSpecialization(dto.getSpecialization());
        profile.setYearOfPassing(dto.getYearOfPassing());

        // phone update from VULN-JOB-005 / mobile-persist fix belongs here too:
        if (dto.getPhone() != null && !dto.getPhone().isBlank()
                && !dto.getPhone().equals(userDetails.getPhone())) {
            userDetails.setPhone(dto.getPhone());
            userDetailsRepository.save(userDetails);
        }

        jobSeekerProfileRepository.save(profile);
    }
    // UserService.java
    @Transactional
    public void deleteResume(String callerUserId) {

        JobSeekerProfile profile = jobSeekerProfileRepository
                .findByUserDetailsUserId(callerUserId)
                .orElseThrow(() -> new ProfileNotFoundException(
                        "Job seeker profile not found for userId: " + callerUserId));

        profile.setResumeS3Key(null);
        profile.setResumeUpdatedAt(null);

        jobSeekerProfileRepository.save(profile);

        // Note: this clears the DB reference only, not the S3 object itself.
        // Add s3Service.deleteObject(oldKey) here once that method exists on S3Service,
        // to avoid orphaned files accumulating in the bucket.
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


        recruiterProfileRepository.save(profile);
    }

    private UserDetails getUser(
            String userId) {

        return userDetailsRepository.findByUserId(userId);
    }

    // UserService.updateBasicInfo — defensive check even though @Valid should catch it first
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

    /**
     * ROLE-002 root cause fix: the previous version did
     * user.getUserRoles().clear() then re-inserted EVERY requested role,
     * including ones the user already had. That re-insert of an
     * already-existing (user_id, role_id) row is exactly what produced the
     * duplicate-key violation at commit time (ROLE-003's 500 — the violation
     * surfaces outside repository method boundaries during flush/commit, so
     * it bypasses GlobalExceptionHandler's specific DataIntegrityViolation
     * handler and falls through to the generic 500 handler).
     *
     * This version diffs requested vs. existing roles and only touches what
     * actually changed, and explicitly deletes removed assignments via the
     * repository rather than relying on collection-clear + cascade, so it's
     * correct regardless of the UserRole/UserDetails orphanRemoval config.
     */
    private void saveRoles(UserDetails user, List<String> requestedRoleCodes) {

        if (requestedRoleCodes == null || requestedRoleCodes.isEmpty()) {
            // Fixes ROLE-006: previously silently returned (no-op) instead
            // of rejecting an attempt to leave the user with zero roles.
            throw new IllegalArgumentException("At least one role must remain assigned.");
        }

        List<Role> requestedRoles = requestedRoleCodes.stream()
                .distinct()
                .map(code -> roleRepository.findByRoleCode(code)
                        // Fixes ROLE-009 (bare RuntimeException landing on
                        // the catch-all 500 handler)
                        .orElseThrow(() -> new RoleNotFoundException("Invalid role: " + code)))
                .toList();

        java.util.Set<Role> existingRoles = user.getUserRoles().stream()
                .map(UserRole::getRole)
                .collect(java.util.stream.Collectors.toSet());
        java.util.Set<Role> requestedRoleSet = new java.util.HashSet<>(requestedRoles);

        List<Role> rolesToAdd = requestedRoleSet.stream()
                .filter(r -> !existingRoles.contains(r))
                .toList();

        List<UserRole> assignmentsToRemove = user.getUserRoles().stream()
                .filter(ur -> !requestedRoleSet.contains(ur.getRole()))
                .toList();

        if (rolesToAdd.isEmpty() && assignmentsToRemove.isEmpty()) {
            // Idempotent no-op — also makes an accidental double Save click
            // (ROLE-007) harmless instead of erroring on the second click.
            logger.info("SaveRoles :: no-op, roles unchanged for userId:{}", user.getUserId());
            return;
        }

        logger.info("SaveRoles :: userId:{} adding={} removing={}",
                user.getUserId(),
                rolesToAdd.stream().map(Role::getRoleCode).toList(),
                assignmentsToRemove.stream().map(a -> a.getRole().getRoleCode()).toList());

        // Keycloak first, DB second, with compensation on failure — same
        // pattern as SignUpService's Keycloak-then-DB compensating rollback.
        // Fixes ROLE-001: role names are normalized via KeycloakRoleMapper
        // before being sent to Keycloak (e.g. "role_student" -> "student"),
        // and KeycloakService now throws instead of the old
        // updateKeycloakRole's silent catch-and-swallow, so a mismatch is
        // surfaced instead of quietly leaving Keycloak out of sync.
        List<String> keycloakRolesAdded = new ArrayList<>();
        try {
            for (Role role : rolesToAdd) {
                String kcRole = com.togsyn.tech.utility.KeycloakRoleMapper.toKeycloakRoleName(role.getRoleCode());
                keycloakService.addRealmRoleToUser(user.getUserId(), kcRole);
                keycloakRolesAdded.add(kcRole);
            }
            for (UserRole assignment : assignmentsToRemove) {
                String kcRole = com.togsyn.tech.utility.KeycloakRoleMapper.toKeycloakRoleName(
                        assignment.getRole().getRoleCode());
                keycloakService.removeRealmRoleFromUser(user.getUserId(), kcRole);
            }
        } catch (Exception ex) {
            logger.error("SaveRoles :: Keycloak sync failed for userId:{}, compensating {} added roles",
                    user.getUserId(), keycloakRolesAdded.size(), ex);
            for (String addedRole : keycloakRolesAdded) {
                try {
                    keycloakService.removeRealmRoleFromUser(user.getUserId(), addedRole);
                } catch (Exception compensationEx) {
                    logger.error("SaveRoles :: compensation FAILED removing role={} for userId={}. " +
                                    "Manual reconciliation required.",
                            addedRole, user.getUserId(), compensationEx);
                }
            }
            throw new KeycloakException("Failed to synchronize roles with identity provider", ex);
        }

        // DB write — explicit repository delete instead of collection-clear,
        // so removal is guaranteed regardless of orphanRemoval config.
        if (!assignmentsToRemove.isEmpty()) {
            userRoleRepository.deleteAll(assignmentsToRemove);
            user.getUserRoles().removeAll(assignmentsToRemove);
        }

        for (Role role : rolesToAdd) {
            UserRole userRole = new UserRole();
            userRole.setUserDetails(user);
            userRole.setRole(role);
            user.getUserRoles().add(userRole);
        }
    }

    @Transactional
    public void updateUserRoles(String userId,
                                List<String> roles) {

        UserDetails user =
                userDetailsRepository
                        .findByUserId(userId);

        if (user == null) {
            // Fixes ROLE-009: was a bare RuntimeException, landing on the
            // catch-all 500 handler instead of the existing 404 mapping.
            throw new UserNotFoundException("User not found: " + userId);
        }

        saveRoles(user, roles);

        userDetailsRepository.save(user);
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
        List<Long> subSkillIds = dto.getSkills() == null ? List.of() :
              dto.getSkills().stream().map(TeacherProfileSkillDTO::getSubSkillId)
                      .filter(Objects ::nonNull)
                      .toList();
        eventPublisher.publishEvent(new ProfileSkillsUpdatedEvent(this, user.getUserId(), "TEACHER", subSkillIds));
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
        saveStudentInterests(profile, dto.getInterests()
        );
        List<Long> subSkillIds = dto.getInterests() == null ? List.of() :
                dto.getInterests().stream()
                        .map(StudentProfileInterestDTO::getSubSkillId)
                        .filter(Objects::nonNull)
                        .toList();

        eventPublisher.publishEvent(
                new ProfileSkillsUpdatedEvent(this, user.getUserId(), "STUDENT", subSkillIds)
        );
    }

    private void saveStudentInterests(StudentProfile profile, List<StudentProfileInterestDTO> interests) {
        if (interests == null) {
            return;
        }
        studentProfileInterestRepository.deleteByStudentProfileId(
                profile.getId());
        List<StudentProfileInterest> entities = new ArrayList<>();
        for (StudentProfileInterestDTO dto : interests) {
            if (dto.getSubSkillId() == null){
                logger.warn("Skipped student interest entry with null subSkillId :: profileId={}", profile.getId());
                continue;
            }
            SubSkill subSkill = subSkillRepository.findById(dto.getSubSkillId())
                    .orElseThrow(() ->
                            new RuntimeException("SubSkill not found"));
            StudentProfileInterest interest = new StudentProfileInterest();
            interest.setStudentProfile(profile);
            interest.setSubSkill(subSkill);
            entities.add(interest);
        }
        studentProfileInterestRepository.saveAll(entities);
    }

    private void saveJobSeekerProfile(
            UserDetails user,
            JobSeekerProfileDTO dto) {

        if (dto == null) {
            return;
        }

        System.out.println(
                "METHOD 2 CALLED"
        );

        JobSeekerProfile profile = jobSeekerProfileRepository
                .findByUserDetails_Id(user.getId())
                .orElse(new JobSeekerProfile());

        profile.setUserDetails(user);
        profile.setHeadLine(dto.getHeadLine());
        profile.setCurrentLocation(dto.getCurrentLocation());
        profile.setAboutMe(dto.getAboutMe());
        profile.setResumeUrl(dto.getResumeUrl());
        profile.setYearsOfExperience(dto.getYearsOfExperience());
        profile.setProfileUpdatedAt(LocalDateTime.now());

        // Remove existing skills
        profile.getJobSeekerSkill().clear();

        if (dto.getJobSeekerSkill() != null
                && !dto.getJobSeekerSkill().isEmpty()) {

            for (JobSeekerSkillDTO skillDto : dto.getJobSeekerSkill()) {

                if (skillDto.getSkillId() == null) {
                    continue;
                }

                SubSkill subSkill = subSkillRepository
                        .findById(skillDto.getSkillId())
                        .orElseThrow(() -> new RuntimeException(
                                "Skill not found: "
                                        + skillDto.getSkillId()));

                JobSeekerSkill skill = new JobSeekerSkill();
                skill.setJobSeekerProfile(profile);
                skill.setSubSkill(subSkill);

                profile.getJobSeekerSkill().add(skill);
            }
        }
        if (dto.getQualificationId() != null) {

            Qualification qualification =
                    qualificationRepository
                            .findById(dto.getQualificationId())
                            .orElseThrow(() ->
                                    new RuntimeException(
                                            "Qualification not found"
                                    ));

            profile.setQualification(
                    qualification
            );
        }

        profile.setSpecialization(
                dto.getSpecialization()
        );

        profile.setYearOfPassing(
                dto.getYearOfPassing()
        );

        jobSeekerProfileRepository.save(profile);
    }




    public JobSeekerProfileDTO getJobSeekerProfile(String userId) {
        JobSeekerProfile profile = jobSeekerProfileRepository
                .findByUserDetailsUserId(userId)
                .orElse(null);

        if (profile == null) {
            return null;
        }

        JobSeekerProfileDTO dto = new JobSeekerProfileDTO();

        dto.setId(profile.getId());
        dto.setUserId(userId);
        dto.setHeadLine(profile.getHeadLine());
        dto.setCurrentLocation(profile.getCurrentLocation());
        dto.setAboutMe(profile.getAboutMe());
        dto.setResumeUrl(profile.getResumeUrl());
        dto.setResumeS3Key(profile.getResumeS3Key());
        dto.setProfileViews(profile.getProfileViews());
        dto.setActive(profile.getActive());
        dto.setYearsOfExperience(profile.getYearsOfExperience());
        dto.setCategoryId(profile.getSkillId());
        dto.setResumeUpdatedAt(profile.getResumeUpdatedAt());
        dto.setProfileUpdatedAt(profile.getProfileUpdatedAt());

        // Educational Information

        if (profile.getQualification() != null) {

            dto.setQualificationId(
                    profile.getQualification()
                            .getId()
            );
        }

        dto.setSpecialization(
                profile.getSpecialization()
        );

        dto.setYearOfPassing(
                profile.getYearOfPassing()
        );

        // Skills

        List<JobSeekerSkillDTO> skillDtos =
                profile.getJobSeekerSkill()
                        .stream()
                        .map(skill -> {

                            JobSeekerSkillDTO skillDto =
                                    new JobSeekerSkillDTO();

                            skillDto.setId(
                                    skill.getId()
                            );

                            if (skill.getSubSkill() != null) {

                                skillDto.setSkillId(
                                        skill.getSubSkill()
                                                .getId()
                                );

                                skillDto.setSkillName(
                                        skill.getSubSkill()
                                                .getName()
                                );
                            }

                            return skillDto;
                        })
                        .toList();

        dto.setJobSeekerSkill(skillDtos);

        return dto;
    }

    public List<Map<String, Object>> searchCities(
            String keyword) {

        return cityRepository
                .findTop20ByCityNameContainingIgnoreCase(keyword)
                .stream()
                .map(city -> {

                    Map<String, Object> map =
                            new HashMap<>();

                    map.put(
                            "id",
                            city.getId());

                    map.put(
                            "displayName",
                            city.getCityName()
                                    + ", "
                                    + city.getState()
                                    .getStateName()
                                    + ", "
                                    + city.getState()
                                    .getCountry()
                                    .getCountryName());

                    return map;
                })
                .toList();
    }
    public UserDetailsDTO getUserByUserId(String userId) {

        logger.info("Fetching user profile for userId:{}", userId);

        UserDetails user = userDetailsRepository.findByUserId(userId);

        if (user == null) {
            logger.warn("User profile not found for userId:{}", userId);
            throw new UserNotFoundException("User not found");
        }

        if (Boolean.TRUE.equals(user.getDeleted())) {
            logger.warn("Blocked profile fetch for deleted account, userId:{}", userId);
            throw new AccountDeletedException("ACCOUNT_DELETED");
        }

        logger.info("User profile fetched successfully for userId:{}", userId);

        return mapToUserDTO(user);
    }



    private void updateKeycloakRole(String email, String roleName) {
        try {
            RestTemplate restTemplate = new RestTemplate();
            String adminToken = keycloakUtility.getAdminToken();
            UserDetails userDetails = userDetailsRepository.findByEmail(email);
            String userId = userDetails.getUserId();

            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(adminToken);
            headers.setContentType(MediaType.APPLICATION_JSON);

            ResponseEntity<Map> roleResponse = restTemplate.exchange(
                    "http://localhost:8084/admin/realms/togsyn/roles/" + roleName.toLowerCase(),
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    Map.class
            );

            Map<String, Object> role = roleResponse.getBody();
            HttpEntity<List<Map<String, Object>>> entity = new HttpEntity<>(List.of(role), headers);

            restTemplate.postForEntity(
                    "http://localhost:8084/admin/realms/togsyn/users/" + userId + "/role-mappings/realm",
                    entity,
                    String.class
            );
        } catch (Exception e) {
            System.err.println("Error assigning role in Keycloak: " + e.getMessage());
        }
    }

    // ================= GET ALL SKILLS =================
    public List<Skill> getAllSkills() {
        logger.info("Fetching all skills from repository");
        List<Skill> skills = skillRepository.findAll();
        logger.info("Total skills fetched:{}", skills.size());
        return skills;
    }

    // ================= GET ALL ROLES =================
    public List<Role> getAllRoles() {

        logger.info("Fetching all roles from repository");

        List<Role> roles = roleRepository.findAll();

        logger.info("Total roles fetched: {}", roles.size());

        return roles;
    }

    @NullMarked
    public Page<UserDetailsDTO> getOppositeUsers(String callerUserId, String role, Pageable pageable, Map<String, String> filters) {
        String oppositeRole;
        if ("role_teacher".equalsIgnoreCase(role)) {
            oppositeRole = "STUDENT";
        } else if ("role_student".equalsIgnoreCase(role)) {
            oppositeRole = "TEACHER";
        } else {
            throw new RuntimeException("Unsupported role: " + role);
        }
        logger.info("Logged In Role: {}", role);

        logger.info("Searching For: {}", oppositeRole);
        List<Long> effectiveSubSkillIds;
        if (filters.containsKey("subskills") && !filters.get("subskills").isBlank()) {
            effectiveSubSkillIds = parseLongListFilter("subskills", filters.get("subskills"));
        } else if ("STUDENT".equalsIgnoreCase(oppositeRole)) {
            effectiveSubSkillIds = teacherProfileSkillRepository.findSubSkillIdsByUserId(callerUserId);
        } else {
            effectiveSubSkillIds = studentProfileInterestRepository.findSubSkillIdsByUserId(callerUserId);
        }
        logger.info("Effective subskill intersection :: callerUserId={} ids={}", callerUserId, effectiveSubSkillIds);

        final List<Long> subSkillIdsForSpec = effectiveSubSkillIds;

        Specification<UserDetails> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            /** ROLE FILTER*/
            predicates.add(cb.equal(
                    cb.lower(root.join("userRoles").join("role").get("roleName")),
                    oppositeRole.toLowerCase()
            ));

            /*
             * PROFILE COMPLETION FILTER
             */
            Join<UserDetails, ?> profileJoin = null;

            if ("STUDENT".equalsIgnoreCase(oppositeRole)) {
                predicates.add(cb.isNotNull(root.get("studentProfile")));
                profileJoin = root.join("studentProfile");
                predicates.add(cb.isTrue(profileJoin.get("active")));
            }

            if ("TEACHER".equalsIgnoreCase(oppositeRole)) {
                predicates.add(cb.isNotNull(root.get("teacherProfile")));
                profileJoin = root.join("teacherProfile");
                predicates.add(cb.isTrue(profileJoin.get("active")));
            }
            predicates.add(cb.or(cb.isNull(root.get("deleted")), cb.isFalse(root.get("deleted"))));

            /** ACTIVE FILTER*/
            if (filters.containsKey("active") && !filters.get("active").isBlank()) {
                predicates.add(cb.equal(root.get("active"), Boolean.parseBoolean(filters.get("active"))));
            }
            /** COUNTRY / STATE / CITY FILTERS — unchanged, already correct */
            if (filters.containsKey("country") && !filters.get("country").isBlank()) {
                predicates.add(cb.equal(root.join("address").get("countryCode"), filters.get("country")));
            }
            if (filters.containsKey("state") && !filters.get("state").isBlank()) {
                predicates.add(cb.equal(root.join("address").get("stateCode"), filters.get("state")));
            }
            if (filters.containsKey("city") && !filters.get("city").isBlank()) {
                predicates.add(cb.equal(root.join("address").get("city"), filters.get("city")));
            }
            /** GENDER FILTER — new. Reuses the profileJoin captured above. */
            if (filters.containsKey("gender") && !filters.get("gender").isBlank() && profileJoin != null) {
                logger.info("Applying gender filter :: gender={}", filters.get("gender"));
                predicates.add(cb.equal(cb.lower(profileJoin.get("gender")), filters.get("gender").toLowerCase()));
            }
            if (filters.containsKey("mode")
                    && !filters.get("mode").isBlank()
                    && profileJoin != null) {

                predicates.add(
                        cb.equal(
                                cb.lower(profileJoin.get("mode")),
                                filters.get("mode").toLowerCase()
                        )
                );
            }
            if (subSkillIdsForSpec.isEmpty()) {
                predicates.add(cb.disjunction()); // never fall back to "all users"
            } else if ("TEACHER".equalsIgnoreCase(oppositeRole)) {
                Subquery<Long> sub = query.subquery(Long.class);
                Root<TeacherProfileSkill> subRoot = sub.from(TeacherProfileSkill.class);
                sub.select(subRoot.get("teacherProfile").get("id"))
                        .where(subRoot.get("subSkill").get("id").in(subSkillIdsForSpec));
                predicates.add(root.join("teacherProfile").get("id").in(sub));
            } else {
                Subquery<Long> sub = query.subquery(Long.class);
                Root<StudentProfileInterest> subRoot = sub.from(StudentProfileInterest.class);
                sub.select(subRoot.get("studentProfile").get("id"))
                        .where(subRoot.get("subSkill").get("id").in(subSkillIdsForSpec));
                predicates.add(root.join("studentProfile").get("id").in(sub));
            }
            if (filters.containsKey("createdOn") && !filters.get("createdOn").isBlank()) {

                String createdOn = filters.get("createdOn");
                LocalDateTime now = LocalDateTime.now();

                switch (createdOn) {

                    case "TODAY" ->
                            predicates.add(cb.greaterThanOrEqualTo(root.get("updatedDate"), now.toLocalDate().atStartOfDay()));

                    case "LAST_7_DAYS" ->
                            predicates.add(cb.greaterThanOrEqualTo(root.get("updatedDate"), now.minusDays(7)));

                    case "LAST_30_DAYS" ->
                            predicates.add(cb.greaterThanOrEqualTo(root.get("updatedDate"), now.minusDays(30)));
                }
            }
            query.distinct(true);
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<UserDetails> users = userDetailsRepository.findAll(spec, pageable);
        Page<UserDetailsDTO> dtoPage = users.map(this::mapToUserDTO);
        enrichAddressNames(dtoPage.getContent());

        return dtoPage;
    }

    private Long parseLongFilter(String filterName, String rawValue) {
        try {
            return Long.valueOf(rawValue.trim());

        } catch (NumberFormatException ex) {
            logger.warn("Invalid {} filter value rejected :: value={}", filterName, rawValue);
            throw new InvalidRequestException("Invalid value for filter '" + filterName + "': " + rawValue);
        }
    }

    private List<Long> parseLongListFilter(String filterName, String rawValue) {
        try {
            return Arrays.stream(rawValue.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(Long::valueOf)
                    .toList();
        } catch (NumberFormatException ex) {
            logger.warn("Invalid {} filter value rejected :: value={}", filterName, rawValue);
            throw new InvalidRequestException("Invalid value for filter '" + filterName + "': " + rawValue);
        }
    }

    private UserDetailsDTO mapToUserDTO(UserDetails user) {

        UserDetailsDTO dto = modelMapper.map(user, UserDetailsDTO.class);
        dto.setRoles(user.getUserRoles()
                .stream()
                .map(userRole ->
                        userRole.getRole()
                                .getRoleCode())
                .toList());

        dto.setViewsReceived(viewCountRepository.countByViewed(user));

        dto.setViewsMade(viewCountRepository.countByViewer(user));
        if (dto.getTeacherProfile() != null) {
            List<TeacherProfileSkill> teacherSkills = teacherProfileSkillRepository.
                    findByTeacherProfile_Id(dto.getTeacherProfile().getId()
                    );
            List<TeacherProfileSkillDTO> skillDtos = new ArrayList<>();

            for (TeacherProfileSkill skill : teacherSkills) {
                TeacherProfileSkillDTO skillDto = new TeacherProfileSkillDTO();
                skillDto.setId(skill.getId());
                skillDto.setSubSkillId(skill.getSubSkill().getId());
                skillDto.setSubSkillName(skill.getSubSkill().getName()
                );
                skillDto.setSkillName(skill.getSubSkill()
                        .getSkill()
                        .getSkillName()
                );

                skillDto.setYearsOfExperience(skill.getYearsOfExperience());

                skillDto.setPrimarySkill(skill.getPrimarySkill());
                skillDtos.add(skillDto);
            }
            dto.getTeacherProfile().setSkills(skillDtos);
        }
        if (dto.getStudentProfile() != null) {

            List<StudentProfileInterest> interests =
                    studentProfileInterestRepository
                            .findByStudentProfile_Id(
                                    dto.getStudentProfile()
                                            .getId());

            List<StudentProfileInterestDTO>
                    interestDtos =
                    new ArrayList<>();

            for (StudentProfileInterest interest
                    : interests) {

                StudentProfileInterestDTO dtoInterest =
                        new StudentProfileInterestDTO();

                dtoInterest.setSubSkillId(
                        interest.getSubSkill().getId());

                dtoInterest.setSubSkillName(
                        interest.getSubSkill().getName());

                dtoInterest.setSkillName(
                        interest.getSubSkill()
                                .getSkill()
                                .getSkillName());

                interestDtos.add(dtoInterest);
            }

            dto.getStudentProfile()
                    .setInterests(interestDtos);
        }
        if (user.getMobileCountry() != null) {

            dto.setDialCode(
                    user.getMobileCountry()
                            .getDialCode()
            );

            dto.setCountryName(
                    user.getMobileCountry()
                            .getCountryName()
            );
        }
        if (user.getProfilePhoto() !=null && !user.getProfilePhoto().isBlank()){
            if (user.getProfilePhoto().startsWith("/profile-photos")){
                dto.setProfilePhoto(s3Service.generatePublicLink(user.getProfilePhoto()));
            }else {
                dto.setProfilePhoto(user.getProfilePhoto());
            }
        }
        Wallet wallet = walletRepository.findByUserDetails_Id(user.getId());

        if (wallet != null) {

            WalletDTO walletDTO = new WalletDTO();

            walletDTO.setWalletId(wallet.getWalletId());
            walletDTO.setBalance(wallet.getBalance().intValue());
            walletDTO.setUpdatedAt(wallet.getUpdatedAt());

            Currency currency = currencyRepository
                    .findById(wallet.getCurrencyCode())
                    .orElseThrow();

            walletDTO.setCurrencyCode(wallet.getCurrencyCode());
            walletDTO.setCurrencySymbol(currency.getSymbol());

            dto.setWallet(walletDTO);
        }
        return dto;
    }
    private void enrichAddressNames(List<UserDetailsDTO> dtos) {

        Set<Long> countryIds = new HashSet<>();
        Set<Long> stateIds = new HashSet<>();
        Set<Long> cityIds = new HashSet<>();

        for (UserDetailsDTO dto : dtos) {
            AddressDTO address = dto.getAddress();
            if (address == null) continue;
            parseLongSafe(address.getCountryCode()).ifPresent(countryIds::add);
            parseLongSafe(address.getStateCode()).ifPresent(stateIds::add);
            parseLongSafe(address.getCity()).ifPresent(cityIds::add);
        }

        Map<Long, String> countryNames = countryRepository.findAllById(countryIds).stream()
                .collect(Collectors.toMap(Country::getId, Country::getCountryName));

        Map<Long, String> stateNames = stateRepository.findAllById(stateIds).stream()
                .collect(Collectors.toMap(State::getId, State::getStateName));

        Map<Long, String> cityNames = cityRepository.findAllById(cityIds).stream()
                .collect(Collectors.toMap(City::getId, City::getCityName));

        for (UserDetailsDTO dto : dtos) {
            AddressDTO address = dto.getAddress();
            if (address == null) continue;
            parseLongSafe(address.getCountryCode()).ifPresent(id -> address.setCountryName(countryNames.get(id)));
            parseLongSafe(address.getStateCode()).ifPresent(id -> address.setStateName(stateNames.get(id)));
            parseLongSafe(address.getCity()).ifPresent(id -> address.setCityName(cityNames.get(id)));
        }
    }

    private Optional<Long> parseLongSafe(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        try {
            return Optional.of(Long.valueOf(raw.trim()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    @Transactional
    public ProfileViewResponseDTO viewUserProfile(String viewerUserId, String targetUserId) {

        logger.info("Viewer:{} requested profile of:{}", viewerUserId, targetUserId);

        if (viewerUserId.equals(targetUserId)) {
            logger.info("Self-view detected, skipping charge. userId:{}", viewerUserId);
            UserDetails self = userDetailsRepository.findByUserId(viewerUserId);
            if (self == null) {
                throw new UserNotFoundException("Viewer not found");
            }
            ProfileViewResponseDTO resp = new ProfileViewResponseDTO();
            resp.setProfile(mapToUserDTO(self));
            enrichAddressNames(List.of(resp.getProfile()));
            resp.setAmountCharged(null);
            resp.setAlreadyUnlocked(false);
            Wallet selfWallet = walletRepository.findByUserDetails_Id(self.getId());
            if (selfWallet != null) {
                resp.setRemainingBalance(selfWallet.getBalance());
                Currency currency = currencyRepository.findById(selfWallet.getCurrencyCode()).orElseThrow();
                resp.setCurrencyCode(selfWallet.getCurrencyCode());
                resp.setCurrencySymbol(currency.getSymbol());
            }

            return resp;
        }

        UserDetails viewer = userDetailsRepository.findByUserId(viewerUserId);
        if (viewer == null) {
            throw new UserNotFoundException("Viewer not found");
        }

        UserDetails target = userDetailsRepository.findByUserId(targetUserId);
        if (target == null) {
            throw new UserNotFoundException("Target user not found");
        }

        boolean alreadyUnlocked = contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target);
        if (alreadyUnlocked) {
            logger.info("Profile already unlocked, no new charge or view record. Viewer:{} Target:{}", viewerUserId, targetUserId);

            ProfileViewResponseDTO resp = new ProfileViewResponseDTO();
            resp.setProfile(mapToUserDTO(target));
            enrichAddressNames(List.of(resp.getProfile()));
            resp.setAmountCharged(null);
            resp.setAlreadyUnlocked(true);
            Wallet viewerWalletForBalance = walletRepository.findByUserDetails_Id(viewer.getId());
            if (viewerWalletForBalance != null) {
                resp.setRemainingBalance(viewerWalletForBalance.getBalance());

                Currency currency = currencyRepository
                        .findById(viewerWalletForBalance.getCurrencyCode())
                        .orElseThrow();

                resp.setCurrencyCode(viewerWalletForBalance.getCurrencyCode());
                resp.setCurrencySymbol(currency.getSymbol());
            }
            return resp;
        }


        Wallet viewerWallet = walletRepository.findByUserDetails_IdForUpdate(viewer.getId())
                .orElseThrow(() -> new WalletNotFoundException("Wallet not found for viewer"));

        String viewerCountry = viewer.getMobileCountry().getCountryCode();
        String targetCountry = target.getMobileCountry().getCountryCode();
        boolean viewerIsIndian = "IND".equalsIgnoreCase(viewerCountry);

        boolean targetIsIndian = "IND".equalsIgnoreCase(targetCountry);
        BigDecimal amountCharged;

        if (viewerIsIndian) {
            if (targetIsIndian) {
                amountCharged = BigDecimal.valueOf(10);
            } else {
                amountCharged = BigDecimal.valueOf(20);
            }

        } else {

            amountCharged = BigDecimal.ONE;
        }
        logger.info(
                "VIEW CHARGE => viewerCountry={} targetCountry={} amount={}",
                viewerCountry,
                targetCountry,
                amountCharged
        );



        if (viewerWallet.getBalance().compareTo(amountCharged) < 0) {
            throw new InsufficientBalanceException("Insufficient balance. This action requires " + amountCharged);
        }

        viewerWallet.setBalance(viewerWallet.getBalance().subtract(amountCharged));
        walletRepository.save(viewerWallet);
        walletService.createTransaction(
                viewerWallet.getWalletId(),
                amountCharged,
                "CONTACT_UNLOCK",
                "SUCCESS");

        ContactUnlock unlock = new ContactUnlock();
        unlock.setUnlockedBy(viewer);
        unlock.setTargetUser(target);
        unlock.setTargetType("CONTACT");
        unlock.setUnlockedAt(LocalDateTime.now());
        unlock.setAmountPaid(amountCharged);

        try {
            contactUnlockRepository.save(unlock);
        } catch (DataIntegrityViolationException e) {
            logger.warn("Concurrent duplicate unlock detected :: viewer:{} target:{} — refund happens in fresh transaction",
                    viewerUserId, targetUserId);

            // The current transaction is aborted at the DB level after this failure —
            // any further query on it will also fail. Refund and re-fetch must run
            // in a NEW transaction, not this one.
            refundAfterDuplicateUnlock(viewer.getId(), amountCharged);

            return buildAlreadyUnlockedResponse(viewerUserId, targetUserId);
        }
        logger.info("Wallet deducted successfully. Remaining balance:{} for viewer:{}",
                viewerWallet.getBalance(), viewerUserId);

        maybeNotifyLowBalance(viewer, viewerWallet.getBalance());
        recordView(viewer, target);

        ProfileViewResponseDTO resp = new ProfileViewResponseDTO();
        resp.setProfile(mapToUserDTO(target));
        enrichAddressNames(List.of(resp.getProfile()));   // ← add
        resp.setAmountCharged(amountCharged);
        resp.setRemainingBalance(viewerWallet.getBalance());
        resp.setAlreadyUnlocked(false);

        Currency currency = currencyRepository
                .findById(viewerWallet.getCurrencyCode())
                .orElseThrow();

        resp.setCurrencyCode(viewerWallet.getCurrencyCode());
        resp.setCurrencySymbol(currency.getSymbol());
        return resp;
    }
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void refundAfterDuplicateUnlock(Long viewerUserDetailsId, BigDecimal amountCharged) {
        Wallet viewerWallet = walletRepository.findByUserDetails_IdForUpdate(viewerUserDetailsId)
                .orElseThrow(() -> new WalletNotFoundException("Wallet not found for viewer"));
        viewerWallet.setBalance(viewerWallet.getBalance().add(amountCharged));
        walletRepository.save(viewerWallet);
    }
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ProfileViewResponseDTO buildAlreadyUnlockedResponse(String viewerUserId, String targetUserId) {
        UserDetails viewer = userDetailsRepository.findByUserId(viewerUserId);
        UserDetails target = userDetailsRepository.findByUserId(targetUserId);

        ProfileViewResponseDTO resp = new ProfileViewResponseDTO();
        resp.setProfile(mapToUserDTO(target));
        resp.setAmountCharged(null);
        resp.setAlreadyUnlocked(true);

        Wallet viewerWallet = walletRepository.findByUserDetails_Id(viewer.getId());
        if (viewerWallet != null) {
            resp.setRemainingBalance(viewerWallet.getBalance());
        }
        return resp;
    }

    private void recordView(UserDetails viewer, UserDetails target) {
        ViewCount viewCount = new ViewCount();
        viewCount.setViewer(viewer);
        viewCount.setViewed(target);
        viewCount.setViewedAt(LocalDateTime.now());
        viewCountRepository.save(viewCount);
        logger.info("Profile view recorded. Viewer:{} Target:{}", viewer.getUserId(), target.getUserId());
    }
    // UserService.java
    public ViewCostResponseDTO getViewCost(String viewerUserId, String targetUserId) {
        if (viewerUserId.equals(targetUserId)) {
            ViewCostResponseDTO r = new ViewCostResponseDTO();
            r.setAmount(BigDecimal.ZERO);
            r.setAlreadyUnlocked(true);
            return r;
        }

        UserDetails viewer = userDetailsRepository.findByUserId(viewerUserId);
        if (viewer == null) throw new UserNotFoundException("Viewer not found");
        UserDetails target = userDetailsRepository.findByUserId(targetUserId);
        if (target == null) throw new UserNotFoundException("Target user not found");

        boolean alreadyUnlocked = contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target);
        ViewCostResponseDTO r = new ViewCostResponseDTO();
        r.setAlreadyUnlocked(alreadyUnlocked);
        if (alreadyUnlocked) {
            r.setAmount(BigDecimal.ZERO);
            return r;
        }

        String viewerCountry =
                viewer.getMobileCountry().getCountryCode();

        String targetCountry =
                target.getMobileCountry().getCountryCode();

        boolean viewerIsIndian =
                "IND".equalsIgnoreCase(viewerCountry);

        boolean targetIsIndian =
                "IND".equalsIgnoreCase(targetCountry);

        BigDecimal amount;

        if (viewerIsIndian) {

            if (targetIsIndian) {
                amount = BigDecimal.valueOf(10);
            } else {
                amount = BigDecimal.valueOf(20);
            }

        } else {

            amount = BigDecimal.ONE;
        }
        logger.info(
                "VIEW COST => viewerCountry={} targetCountry={} amount={}",
                viewerCountry,
                targetCountry,
                amount
        );
        r.setAmount(amount);
        return r;
    }

    private void maybeNotifyLowBalance(UserDetails viewer, BigDecimal balance) {
        BigDecimal threshold = new BigDecimal("50");
        if (balance.compareTo(BigDecimal.ZERO) > 0 && balance.compareTo(threshold) <= 0) {
            boolean hasUnreadNotice = userNotificationRepository
                    .existsByReceiverAndFlagAndMessageContaining(viewer, "N", "wallet balance is low");
            if (!hasUnreadNotice) {
                UserNotification notification = new UserNotification();
                notification.setReceiver(viewer);
                notification.setFlag("N");
                notification.setMessage("⚠️ Your wallet balance is low. Remaining balance: " + balance + ". Please recharge soon.");
                userNotificationRepository.save(notification);
                logger.info("Low balance notification created. viewer:{} balance:{}", viewer.getUserId(), balance);
            }
        }
    }

    private String resolveCountryName(
            String countryCode) {

        if (countryCode == null) {
            return "";
        }

        try {

            Long countryId = Long.valueOf(countryCode);

            return countryRepository.findById(countryId).map(Country::getCountryName).orElse("");

        } catch (Exception e) {

            return countryCode;
        }
    }

    public long getViewsMade(String viewerUserId) {
        logger.info("Fetching views made count for viewer:{}", viewerUserId);
        UserDetails viewer = userDetailsRepository.findByUserId(viewerUserId);
        if (viewer == null) {
            logger.warn("Viewer not found for userId:{}", viewerUserId);
            throw new UserNotFoundException("Viewer not found");
        }
        long count = viewCountRepository.countByViewer(viewer);
        logger.info("Views made count:{} for viewer:{}", count, viewerUserId);
        return count;
    }

    private void generateNotifications(UserDetails newUser) {

        logger.info(
                "Generating notifications for userId:{}",
                newUser.getUserId()
        );

        if (newUser.getUserRoles() == null || newUser.getUserRoles().isEmpty()) {

            logger.info(
                    "No roles found for userId:{}",
                    newUser.getUserId()
            );
            return;
        }

        List<String> newUserRoles = newUser.getUserRoles()
                .stream()
                .map(userRole ->
                        userRole.getRole().getRoleName())
                .toList();

        List<UserDetails> allUsers = userDetailsRepository.findAll();

        for (UserDetails existingUser : allUsers) {

            if (existingUser.getId().equals(newUser.getId())) {
                continue;
            }

            if (existingUser.getUserRoles() == null || existingUser.getUserRoles().isEmpty()) {
                continue;
            }

            List<String> existingRoles =
                    existingUser.getUserRoles()
                            .stream()
                            .map(userRole ->
                                    userRole.getRole().getRoleName())
                            .toList();

            boolean shouldNotify = false;

            /*
             * Teacher -> Student
             */
            if (newUserRoles.contains("TEACHER")
                    && existingRoles.contains("STUDENT")) {

                shouldNotify = true;
            }

            /*
             * Student -> Teacher
             */
            if (newUserRoles.contains("STUDENT")
                    && existingRoles.contains("TEACHER")) {

                shouldNotify = true;
            }

            /*
             * Job Seeker -> Recruiter
             */
            if (newUserRoles.contains("JOB_SEEKER")
                    && existingRoles.contains("RECRUITER")) {

                shouldNotify = true;
            }

            /*
             * Recruiter -> Job Seeker
             */
            if (newUserRoles.contains("RECRUITER")
                    && existingRoles.contains("JOB_SEEKER")) {

                shouldNotify = true;
            }

            if (!shouldNotify) {
                continue;
            }

            UserNotification notification =
                    new UserNotification();

            notification.setReceiver(existingUser);

            notification.setTargetUser(newUser);

            notification.setFlag("N");

            notification.setMessage(
                    buildNotificationMessage(newUserRoles)
            );

            userNotificationRepository.save(notification);

            logger.info(
                    "Notification generated for receiver:{}",
                    existingUser.getUserId()
            );
        }
    }

    private String buildNotificationMessage(
            List<String> roles) {

        if (roles.contains("TEACHER")) {
            return "A new teacher profile matching your interests has been created.";
        }

        if (roles.contains("STUDENT")) {
            return "A new student profile matching your expertise has been created.";
        }

        if (roles.contains("JOB_SEEKER")) {
            return "A new job seeker profile has been added.";
        }

        if (roles.contains("RECRUITER")) {
            return "A new recruiter profile has been added.";

        }

        return "A new profile has been added.";
    }

    public List<NotificationDTO> getNotifications(
            String receiverUserId) {

        logger.info(
                "Fetching notifications for receiver:{}",
                receiverUserId
        );

        List<UserNotification> notifications =
                userNotificationRepository
                        .findByReceiver_UserIdAndFlag(
                                receiverUserId,
                                "N"
                        );

        if (notifications.isEmpty()) {

            logger.info(
                    "No notifications found for receiver:{}",
                    receiverUserId
            );

            return List.of();
        }

        List<NotificationDTO> result =
                new ArrayList<>();

        for (UserNotification notification : notifications) {

            NotificationDTO dto =
                    new NotificationDTO();

            dto.setNotificationId(
                    notification.getId());

            dto.setMessage(
                    notification.getMessage());

            dto.setFlag(
                    notification.getFlag());

            if (notification.getTargetUser() != null) {

                UserDetails targetUser =
                        notification.getTargetUser();

                dto.setTargetUserId(
                        targetUser.getUserId());

                dto.setProfilePhoto(
                        targetUser.getProfilePhoto());

                dto.setRole(
                        targetUser.getUserRoles()
                                .stream()
                                .map(userRole ->
                                        userRole.getRole()
                                                .getRoleName())
                                .toList()
                );
            }

            result.add(dto);
        }

        logger.info(
                "Notifications fetched successfully. Count:{} receiver:{}",
                result.size(),
                receiverUserId
        );

        return result;
    }
    @Transactional
    public void consumeNotification(String callerUserId, Long notificationId) {

        UserNotification notification = userNotificationRepository
                .findById(notificationId)
                .orElseThrow(() -> {
                    logger.warn("Notification not found. notificationId:{}", notificationId);
                    return new NotificationNotFoundException("Notification not found");
                });

        // Ownership check — added at the same time this endpoint is created,
        // so it's never exposed without it (the equivalent bug fixed in
        // Issue A, just caught before it shipped this time).
        String ownerUserId = notification.getReceiver() != null
                ? notification.getReceiver().getUserId() : null;

        if (ownerUserId == null || !ownerUserId.equals(callerUserId)) {
            logger.warn("Blocked IDOR attempt on notification consume :: caller={} tried to consume " +
                    "notificationId={} owned by={}", callerUserId, notificationId, ownerUserId);
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }

        notification.setFlag("Y");
        userNotificationRepository.save(notification);
        logger.info("Notification consumed :: notificationId={}, userId={}", notificationId, callerUserId);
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

        // Local DB is updated first, inside the transaction. This is the
        // source of truth the rest of the app already enforces (see
        // getUserByUserId, which blocks access once deleted=true). If this
        // fails, nothing external has changed yet and the operation rolls
        // back cleanly — no orphaned state.
        user.setDeleted(true);
        user.setActive(false);
        userDetailsRepository.save(user);

        // Keycloak is an external system and cannot participate in the DB
        // transaction. The account is already correctly blocked at the
        // application level regardless of this call's outcome, so a Keycloak
        // failure here is logged loudly for reconciliation rather than
        // rolled back or surfaced as a user-facing failure.
        try {
            keycloakService.deleteUserFromKeycloak(userId);
            logger.info("Keycloak account deleted successfully :: userId={}", userId);
        } catch (Exception e) {
            logger.error(
                    "Keycloak deletion failed after local DB deletion succeeded \u2014 RECONCILIATION NEEDED :: userId={} :: {}",
                    userId, e.getMessage(), e);
        }

        logger.info("Account deletion completed :: userId={}", userId);
    }
    public List<ProfileViewerDTO> getProfileViewers(String userId) {

        List<ViewCount> views = viewCountRepository
                        .findByViewed_UserIdOrderByViewedAtDesc(userId);

        return views.stream()
                .map(view -> {

                    UserDetails viewer = view.getViewer();

                    ProfileViewerDTO dto = new ProfileViewerDTO();

                    dto.setUserId(viewer.getUserId());

                    dto.setName(viewer.getFirstName()
                                    + " "
                                    + viewer.getLastName()
                    );

                    dto.setEmail(viewer.getEmail());

                    dto.setViewedAt(view.getViewedAt());
                    if (viewer.getTeacherProfile() != null) {
                        dto.setRole("Teacher");
                        dto.setBudget(viewer.getTeacherProfile().getBudget());
                    }
                    else if (viewer.getStudentProfile() != null) {
                        dto.setRole("Student");
                        dto.setBudget(viewer.getStudentProfile().getBudget());
                    }
                    return dto;

                })
                .toList();
    }
}