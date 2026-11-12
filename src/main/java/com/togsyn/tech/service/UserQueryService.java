package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.entity.Currency;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.utility.Constants;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserQueryService {

    private static final Logger logger = LoggerFactory.getLogger(UserQueryService.class);
    private final UserDetailsRepository userDetailsRepository;
    private final JobSeekerProfileRepository jobSeekerProfileRepository;
    private final TeacherProfileSkillRepository teacherProfileSkillRepository;
    private final StudentProfileInterestRepository studentProfileInterestRepository;
    private final SkillRepository skillRepository;
    private final RoleRepository roleRepository;
    private final ModelMapper modelMapper;
    private final ViewCountRepository viewCountRepository;
    private final CountryRepository countryRepository;
    private final StateRepository stateRepository;
    private final CityRepository cityRepository;
    private final S3Service s3Service;
    private final WalletRepository walletRepository;
    private final CurrencyRepository currencyRepository;

    public JobSeekerProfileDTO getJobSeekerProfile(String userId) {
        JobSeekerProfile profile = jobSeekerProfileRepository.findByUserDetailsUserId(userId).orElse(null);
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
            dto.setQualificationId(profile.getQualification().getId());
        }
        dto.setSpecialization(profile.getSpecialization());
        dto.setYearOfPassing(profile.getYearOfPassing());
        // Skills
        List<JobSeekerSkillDTO> skillDtos = profile.getJobSeekerSkill().stream().map(skill -> {
            JobSeekerSkillDTO skillDto = new JobSeekerSkillDTO();
            skillDto.setId(skill.getId());
            if (skill.getSubSkill() != null) {
                skillDto.setSkillId(skill.getSubSkill().getId());
                skillDto.setSkillName(skill.getSubSkill().getName());
            }
            return skillDto;
        }).toList();
        dto.setJobSeekerSkill(skillDtos);
        return dto;
    }

    public List<Map<String, Object>> searchCities(String keyword) {
        return cityRepository.findTop20ByCityNameContainingIgnoreCase(keyword).stream().map(city -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", city.getId());
            map.put("displayName", city.getCityName() + ", " + city.getState().getStateName() + ", " + city.getState().getCountry().getCountryName());
            return map;
        }).toList();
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

    // ================= GET ALL SKILLS =================
    public List<Skill> getAllSkills() {
        logger.info("Fetching all skills from repository");
        List<Skill> skills = skillRepository.findAllByOrderBySkillNameAsc();
        logger.info("Total skills fetched:{}", skills.size());
        return skills;
    }

    // ================= GET ALL ROLES =================
    // Deliberately excludes role_admin -- this feeds the public signup/role
    // picker (GET /users/roles), and admin is never self-service. It still
    // exists as a real Role row (for FK integrity on the UserRole it's
    // assigned to), it's just never offered here.
    public List<Role> getAllRoles() {
        logger.info("Fetching all roles from repository");
        List<Role> roles = roleRepository.findAll().stream()
                .filter(r -> !Constants.ROLE_CODE_ADMIN.equals(r.getRoleCode()))
                .collect(Collectors.toList());
        logger.info("Total roles fetched: {}", roles.size());
        return roles;
    }

    @NullMarked
    public Page<UserDetailsDTO> getOppositeUsers(String callerUserId, String role, Pageable pageable, Map<String, String> filters) {
        String oppositeRole;
        if (Constants.ROLE_CODE_TEACHER.equalsIgnoreCase(role)) {
            oppositeRole = Constants.ROLE_STUDENT;
        } else if (Constants.ROLE_CODE_STUDENT.equalsIgnoreCase(role)) {
            oppositeRole = Constants.ROLE_TEACHER;
        } else {
            throw new RuntimeException("Unsupported role: " + role);
        }
        logger.info("Logged In Role: {}", role);
        logger.info("Searching For: {}", oppositeRole);
        List<Long> effectiveSubSkillIds;
        if (filters.containsKey("subskills") && !filters.get("subskills").isBlank()) {
            effectiveSubSkillIds = parseLongListFilter("subskills", filters.get("subskills"));
        } else if (Constants.ROLE_STUDENT.equalsIgnoreCase(oppositeRole)) {
            effectiveSubSkillIds = teacherProfileSkillRepository.findSubSkillIdsByUserId(callerUserId);
        } else {
            effectiveSubSkillIds = studentProfileInterestRepository.findSubSkillIdsByUserId(callerUserId);
        }
        logger.info("Effective subskill intersection :: callerUserId={} ids={}", callerUserId, effectiveSubSkillIds);
        final List<Long> subSkillIdsForSpec = effectiveSubSkillIds;
        // BUG FIX: this must match against role.roleCode (the stable
        // "role_teacher"/"role_student" identifier), not role.roleName --
        // roleName is a display label (e.g. "Trainer"/"Trainee") that's free
        // to change independently, and this query silently returned zero
        // results for everyone once roleName stopped being the literal word
        // "Teacher"/"Student".
        final String oppositeRoleCode = Constants.ROLE_STUDENT.equalsIgnoreCase(oppositeRole)
                ? Constants.ROLE_CODE_STUDENT
                : Constants.ROLE_CODE_TEACHER;
        Specification<UserDetails> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(cb.lower(root.join("userRoles").join("role").get("roleCode")), oppositeRoleCode.toLowerCase()));
            Join<UserDetails, ?> profileJoin = null;
            if (Constants.ROLE_STUDENT.equalsIgnoreCase(oppositeRole)) {
                predicates.add(cb.isNotNull(root.get("studentProfile")));
                profileJoin = root.join("studentProfile");
                predicates.add(cb.isTrue(profileJoin.get("active")));
            }
            if (Constants.ROLE_TEACHER.equalsIgnoreCase(oppositeRole)) {
                predicates.add(cb.isNotNull(root.get("teacherProfile")));
                profileJoin = root.join("teacherProfile");
                predicates.add(cb.isTrue(profileJoin.get("active")));
            }
            predicates.add(cb.or(cb.isNull(root.get("deleted")), cb.isFalse(root.get("deleted"))));
            if (filters.containsKey("active") && !filters.get("active").isBlank()) {
                predicates.add(cb.equal(root.get("active"), Boolean.parseBoolean(filters.get("active"))));
            }
            if (filters.containsKey("country") && !filters.get("country").isBlank()) {
                predicates.add(cb.equal(root.join("address").get("countryCode"), filters.get("country")));
            }
            if (filters.containsKey("state") && !filters.get("state").isBlank()) {
                predicates.add(cb.equal(root.join("address").get("stateCode"), filters.get("state")));
            }
            if (filters.containsKey("city") && !filters.get("city").isBlank()) {
                predicates.add(cb.equal(root.join("address").get("city"), filters.get("city")));
            }
            if (filters.containsKey("gender") && !filters.get("gender").isBlank() && profileJoin != null) {
                logger.info("Applying gender filter :: gender={}", filters.get("gender"));
                predicates.add(cb.equal(cb.lower(profileJoin.get("gender")), filters.get("gender").toLowerCase()));
            }
            if (filters.containsKey("mode") && !filters.get("mode").isBlank() && profileJoin != null) {
                String modeFilter = filters.get("mode").toLowerCase();
                // "Both" means the searcher is fine with either online or
                // offline — it's an OR over the two, not a requirement that
                // the candidate's own mode field literally equal "both".
                // So it broadens the search (no mode restriction at all)
                // rather than narrowing it to only candidates who marked
                // themselves as doing both.
                if (!"both".equals(modeFilter)) {
                    predicates.add(cb.equal(cb.lower(profileJoin.get("mode")), modeFilter));
                }
            }
            if (subSkillIdsForSpec.isEmpty()) {
                predicates.add(cb.disjunction());
            } else if (Constants.ROLE_TEACHER.equalsIgnoreCase(oppositeRole)) {
                Subquery<Long> sub = query.subquery(Long.class);
                Root<TeacherProfileSkill> subRoot = sub.from(TeacherProfileSkill.class);
                sub.select(subRoot.get("teacherProfile").get("id")).where(subRoot.get("subSkill").get("id").in(subSkillIdsForSpec));
                predicates.add(root.join("teacherProfile").get("id").in(sub));
            } else {
                Subquery<Long> sub = query.subquery(Long.class);
                Root<StudentProfileInterest> subRoot = sub.from(StudentProfileInterest.class);
                sub.select(subRoot.get("studentProfile").get("id")).where(subRoot.get("subSkill").get("id").in(subSkillIdsForSpec));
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
        // SECURITY: mapToUserDTO() is shared with the legitimate "view my own
        // profile" path (getUserByUserId), where returning email/phone/wallet
        // is correct. This is a search over OTHER users' profiles, so those
        // fields must never leave the server here -- contact details are only
        // meant to be reachable through the paid Contact Unlock flow, and
        // wallet balance is nobody else's business regardless. Previously
        // this endpoint returned all three to any authenticated caller, for
        // any role, with no unlock required.
        dtoPage.getContent().forEach(dto -> {
            dto.setEmail(null);
            dto.setPhone(null);
            dto.setWallet(null);
        });
        return dtoPage;
    }

    private List<Long> parseLongListFilter(String filterName, String rawValue) {
        try {
            return Arrays.stream(rawValue.split(",")).map(String::trim).filter(s -> !s.isEmpty()).map(Long::valueOf).toList();
        } catch (NumberFormatException ex) {
            logger.warn("Invalid {} filter value rejected :: value={}", filterName, rawValue);
            throw new InvalidRequestException("Invalid value for filter '" + filterName + "': " + rawValue);
        }
    }

    UserDetailsDTO mapToUserDTO(UserDetails user) {
        UserDetailsDTO dto = modelMapper.map(user, UserDetailsDTO.class);
        dto.setRoles(user.getUserRoles().stream().map(userRole -> userRole.getRole().getRoleCode()).toList());
        dto.setViewsReceived(viewCountRepository.countByViewed(user));
        dto.setViewsMade(viewCountRepository.countByViewer(user));
        if (dto.getTeacherProfile() != null) {
            List<TeacherProfileSkill> teacherSkills = teacherProfileSkillRepository.findByTeacherProfile_Id(dto.getTeacherProfile().getId());
            List<TeacherProfileSkillDTO> skillDtos = new ArrayList<>();
            for (TeacherProfileSkill skill : teacherSkills) {
                TeacherProfileSkillDTO skillDto = new TeacherProfileSkillDTO();
                skillDto.setId(skill.getId());
                skillDto.setSubSkillId(skill.getSubSkill().getId());
                skillDto.setSubSkillName(skill.getSubSkill().getName());
                skillDto.setSkillName(skill.getSubSkill().getSkill().getSkillName());
                skillDto.setYearsOfExperience(skill.getYearsOfExperience());
                skillDto.setPrimarySkill(skill.getPrimarySkill());
                skillDtos.add(skillDto);
            }
            dto.getTeacherProfile().setSkills(skillDtos);
        }
        if (dto.getJobSeekerProfile() != null) {
            // ModelMapper's STRICT matching strategy won't bridge the entity's
            // `skillId` to the DTO's `categoryId` (deliberately renamed across
            // that boundary) -- has to be set explicitly, same as every other
            // manually-enriched field in this method.
            dto.getJobSeekerProfile().setCategoryId(user.getJobSeekerProfile().getSkillId());
        }
        if (dto.getStudentProfile() != null) {
            List<StudentProfileInterest> interests = studentProfileInterestRepository.findByStudentProfile_Id(dto.getStudentProfile().getId());
            List<StudentProfileInterestDTO> interestDtos = new ArrayList<>();
            for (StudentProfileInterest interest : interests) {
                StudentProfileInterestDTO dtoInterest = new StudentProfileInterestDTO();
                dtoInterest.setSubSkillId(interest.getSubSkill().getId());
                dtoInterest.setSubSkillName(interest.getSubSkill().getName());
                dtoInterest.setSkillName(interest.getSubSkill().getSkill().getSkillName());
                interestDtos.add(dtoInterest);
            }
            dto.getStudentProfile().setInterests(interestDtos);
        }
        if (user.getMobileCountry() != null) {
            dto.setDialCode(user.getMobileCountry().getDialCode());
            dto.setCountryName(user.getMobileCountry().getCountryName());
        }
        if (user.getProfilePhoto() != null && !user.getProfilePhoto().isBlank()) {
            if (user.getProfilePhoto().startsWith(Constants.PROFILE_PHOTO_S3_PREFIX)) {
                // The bucket blocks public unsigned reads (default S3
                // behavior), so a plain generatePublicLink() URL always
                // 403s -- must be presigned, same as resumes elsewhere.
                dto.setProfilePhoto(s3Service.generatePresignedUrl(user.getProfilePhoto()));
            } else {
                dto.setProfilePhoto(user.getProfilePhoto());
            }
        }
        Wallet wallet = walletRepository.findByUserDetails_Id(user.getId());
        if (wallet != null) {
            WalletDTO walletDTO = new WalletDTO();
            walletDTO.setWalletId(wallet.getWalletId());
            walletDTO.setBalance(wallet.getBalance().intValue());
            walletDTO.setUpdatedAt(wallet.getUpdatedAt());
            walletDTO.setCurrencyCode(wallet.getCurrencyCode());
            walletDTO.setCurrencySymbol(resolveCurrencySymbol(wallet.getCurrencyCode()));
            dto.setWallet(walletDTO);
        }
        return dto;
    }

    /**
     * Package-visible so ProfileViewService can reuse the same address enrichment.
     */
    void enrichAddressNames(List<UserDetailsDTO> dtos) {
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
        Map<Long, String> countryNames = countryRepository.findAllById(countryIds).stream().collect(Collectors.toMap(Country::getId, Country::getCountryName));
        Map<Long, String> stateNames = stateRepository.findAllById(stateIds).stream().collect(Collectors.toMap(State::getId, State::getStateName));
        Map<Long, String> cityNames = cityRepository.findAllById(cityIds).stream().collect(Collectors.toMap(City::getId, City::getCityName));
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

    /**
     * Falls back to the raw currency code instead of throwing when the currency
     * reference table is missing a row for it — a data-seeding gap shouldn't 500
     * an entire profile fetch.
     */
    private String resolveCurrencySymbol(String currencyCode) {
        return currencyRepository.findById(currencyCode)
                .map(Currency::getSymbol)
                .orElseGet(() -> {
                    logger.warn("No currency reference row found for code:{} — falling back to raw code", currencyCode);
                    return currencyCode;
                });
    }

    public List<ProfileViewerDTO> getProfileViewers(String userId) {
        List<ViewCount> views = viewCountRepository.findByViewed_UserIdOrderByViewedAtDesc(userId);
        return views.stream().map(view -> {
            UserDetails viewer = view.getViewer();
            ProfileViewerDTO dto = new ProfileViewerDTO();
            dto.setUserId(viewer.getUserId());
            dto.setName(viewer.getFirstName() + " " + viewer.getLastName());
            dto.setEmail(viewer.getEmail());
            dto.setViewedAt(view.getViewedAt());
            if (viewer.getTeacherProfile() != null) {
                dto.setRole("Teacher");
                dto.setBudget(viewer.getTeacherProfile().getBudget());
            } else if (viewer.getStudentProfile() != null) {
                dto.setRole("Student");
                dto.setBudget(viewer.getStudentProfile().getBudget());
            }
            return dto;
        }).toList();
    }
}
