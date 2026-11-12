package com.togsyn.tech.service;

import com.togsyn.tech.entity.Job;
import com.togsyn.tech.entity.JobSeekerDynamicData;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.SkillGroupMember;
import com.togsyn.tech.entity.SubSkill;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.ContactUnlockRepository;
import com.togsyn.tech.repo.JobApplicationRepository;
import com.togsyn.tech.repo.JobRepository;
import com.togsyn.tech.repo.JobSeekerDynamicDataRepository;
import com.togsyn.tech.repo.JobSeekerProfileRepository;
import com.togsyn.tech.repo.SkillGroupMemberRepository;
import com.togsyn.tech.repo.SubSkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateMatchingService {

    private final JobSeekerProfileRepository jobSeekerProfileRepository;
    private final ContactUnlockRepository contactUnlockRepository;
    private final S3Service s3Service;
    private final JobSeekerDynamicDataRepository jobSeekerDynamicDataRepository;
    private final SubSkillRepository subSkillRepository;
    private final SkillGroupMemberRepository skillGroupMemberRepository;
    private final JobRepository jobRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final DynamicFieldResolverService dynamicFieldResolverService;

    // "Backend Development", "Frontend Development" etc. are real, selectable
    // subskills (rows in the subskills table), but almost no candidate tags
    // themselves with that literal umbrella term — they tag the specific
    // technologies they actually used (Java, Spring Boot, React...). Without
    // this expansion, selecting "Backend Development" in the search UI
    // matched nobody. Groupings live in skill_group_members (editable via
    // SQL like the rest of the skill taxonomy) rather than hardcoded here, so
    // adding/adjusting a grouping doesn't need a redeploy.
    private List<String> expandSkillGroups(List<String> requestedSkills) {
        if (requestedSkills == null || requestedSkills.isEmpty()) {
            return requestedSkills;
        }
        List<String> expanded = new ArrayList<>(requestedSkills);
        for (String requested : requestedSkills) {
            if (requested == null || requested.isBlank()) {
                continue;
            }
            subSkillRepository.findByNameIgnoreCase(requested.trim()).ifPresent(groupSkill -> {
                List<SkillGroupMember> members = skillGroupMemberRepository.findByGroupSubskillId(groupSkill.getId());
                for (SkillGroupMember member : members) {
                    subSkillRepository.findById(member.getMemberSubskillId())
                            .ifPresent(memberSkill -> expanded.add(memberSkill.getName()));
                }
            });
        }
        return expanded;
    }

    public Map<String, Object> getCandidateProfile(Long profileId, String recruiterUserId) {
        log.info("Recruiter viewing candidate profile :: recruiter={} profileId={}", recruiterUserId, profileId);
        JobSeekerProfile profile = jobSeekerProfileRepository.findById(profileId).orElseThrow();
        String candidateUserId = profile.getUserDetails().getUserId();
        boolean contactUnlocked = contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(recruiterUserId, candidateUserId);
        Map<String, Object> response = new HashMap<>();
        response.put("id", profile.getId());
        response.put("userId", profile.getUserDetails().getUserId());
        response.put("firstName", profile.getUserDetails().getFirstName());
        response.put("lastName", profile.getUserDetails().getLastName());
        response.put("headLine", profile.getHeadLine());
        response.put("qualification", profile.getQualification());
        response.put("specialization", profile.getSpecialization());
        response.put("yearsOfExperience", profile.getYearsOfExperience());
        response.put("yearOfPassing", profile.getYearOfPassing());
        response.put("currentLocation", profile.getCurrentLocation());
        response.put("aboutMe", profile.getAboutMe());
        response.put("resumeUnlocked", contactUnlocked);
        response.put("contactUnlocked", contactUnlocked);
        response.put("phone", contactUnlocked ? profile.getUserDetails().getPhone() : "**********");
        response.put("email", contactUnlocked ? profile.getUserDetails().getEmail() : "**************");
        response.put("resumeUrl", contactUnlocked && profile.getResumeS3Key() != null ? s3Service.generatePresignedUrl(profile.getResumeS3Key()) : null);
        List<JobSeekerDynamicData> dynamicData = jobSeekerDynamicDataRepository.findByUserId(profile.getUserDetails().getUserId());
        Map<String, Object> dynamicFields = new HashMap<>();
        for (JobSeekerDynamicData data : dynamicData) {
            dynamicFields.put(data.getFieldKey(), data.getFieldValue());
        }
        response.put("dynamicData", dynamicFieldResolverService.resolveDynamicFieldsForDisplay(dynamicFields.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> String.valueOf(e.getValue())))));
        log.debug("Candidate profile resolved :: recruiter={} profileId={} contactUnlocked={}", recruiterUserId, profileId, contactUnlocked);
        return response;
    }

    public List<Map<String, Object>> getMatchingCandidates(String userId, Long jobId, List<String> skills, List<String> locations, String experienceRange, String profileUpdated, Long noticePeriodId, Long categoryId, Long minSalary, Long maxSalary, List<String> employmentTypes, int page, int size) {
        log.info("Matching candidates search :: caller={} jobId={} categoryId={} page={} size={}", userId, jobId, categoryId, page, size);
        List<String> expandedSkills = expandSkillGroups(skills);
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
        // An explicit categoryId (from the Category filter) is authoritative.
        // Otherwise fall back to the category of the caller's job, as before.
        Long effectiveCategoryId = categoryId;
        if (effectiveCategoryId == null) {
            Job targetJob;
            if (jobId != null) {
                targetJob = jobRepository.findById(jobId).filter(j -> j.getCreatedByUserId().equals(userId)).orElseThrow(() -> {
                    log.warn("Blocked IDOR attempt on matching-candidates :: caller={} jobId={}", userId, jobId);
                    return new UnauthorizedAccessException("Job not found or not owned by caller");
                });
            } else {
                targetJob = jobRepository.findTopByCreatedByUserIdOrderByCreatedAtDesc(userId);
            }
            if (targetJob == null) {
                log.debug("No target job resolved for matching-candidates :: caller={}", userId);
                return List.of();
            }
            effectiveCategoryId = targetJob.getCategoryId();
        }
        // Category is always applied as the base pool now, on top of which the
        // other filters below stack — previously any other filter silently
        // dropped the category scope and searched every active candidate.
        List<JobSeekerProfile> candidates = jobSeekerProfileRepository.findBySkillIdAndActiveTrue(effectiveCategoryId);
        List<Map<String, Object>> result = candidates.stream().filter(profile -> !Boolean.TRUE.equals(profile.getUserDetails().getDeleted())).map(profile -> {
            Map<String, Object> candidate = new HashMap<>();
            candidate.put("id", profile.getId());
            candidate.put("firstName", profile.getUserDetails().getFirstName());
            candidate.put("lastName", profile.getUserDetails().getLastName());
            candidate.put("headLine", profile.getHeadLine());
            List<JobSeekerDynamicData> dynamicData = jobSeekerDynamicDataRepository.findByUserId(profile.getUserDetails().getUserId());
            log.debug("Dynamic data count :: userId={} count={}", profile.getUserDetails().getUserId(), dynamicData.size());
            List<String> skillNames = new ArrayList<>();
            List<String> preferredJobTypes = new ArrayList<>();
            Long candidateNoticePeriodId = null;
            Long candidateExpectedSalary = null;
            for (JobSeekerDynamicData data : dynamicData) {
                if ("noticePeriod".equalsIgnoreCase(data.getFieldKey())) {
                    candidateNoticePeriodId = Long.parseLong(data.getFieldValue());
                }
                if ("expectedSalary".equalsIgnoreCase(data.getFieldKey())) {
                    try {
                        candidateExpectedSalary = Long.parseLong(data.getFieldValue());
                    } catch (NumberFormatException ex) {
                        log.warn("Non-numeric expectedSalary for userId={} value={}", profile.getUserDetails().getUserId(), data.getFieldValue());
                    }
                }
                if ("skills".equalsIgnoreCase(data.getFieldKey())) {
                    String value = data.getFieldValue();
                    if (value != null && !value.isBlank()) {
                        String[] ids = value.replace("[", "").replace("]", "").split(",");
                        for (String id : ids) {
                            Long subSkillId = Long.parseLong(id.trim());
                            SubSkill subSkill = subSkillRepository.findById(subSkillId).orElse(null);
                            if (subSkill != null) {
                                skillNames.add(subSkill.getName());
                            }
                        }
                    }
                }
                if ("preferredJobType".equalsIgnoreCase(data.getFieldKey())) {
                    String value = data.getFieldValue();
                    if (value != null && !value.isBlank()) {
                        for (String type : value.replace("[", "").replace("]", "").split(",")) {
                            String trimmed = type.trim();
                            if (!trimmed.isEmpty()) {
                                preferredJobTypes.add(trimmed);
                            }
                        }
                    }
                }
            }
            candidate.put("currentLocation", profile.getCurrentLocation());
            candidate.put("specialization", profile.getSpecialization());
            candidate.put("qualification", profile.getQualification() != null ? profile.getQualification().getName() : "");
            candidate.put("yearOfPassing", profile.getYearOfPassing());
            candidate.put("yearsOfExperience", profile.getYearsOfExperience());
            candidate.put("profileUpdatedAt", profile.getProfileUpdatedAt());
            candidate.put("noticePeriodId", candidateNoticePeriodId);
            candidate.put("expectedSalary", candidateExpectedSalary);
            candidate.put("skills", skillNames);
            candidate.put("preferredJobTypes", preferredJobTypes);
            boolean applied = jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(profile.getUserDetails().getUserId(), userId);
            candidate.put("applied", applied);
            return candidate;
        }).filter(candidate -> expandedSkills == null || expandedSkills.isEmpty() || ((List<String>) candidate.get("skills")).stream().anyMatch(s -> expandedSkills.stream().anyMatch(requested -> requested != null && !requested.isBlank() && s.toLowerCase().contains(requested.toLowerCase())))).filter(candidate -> locations == null || locations.isEmpty() || locations.stream().anyMatch(requested -> requested != null && !requested.isBlank() && String.valueOf(candidate.get("currentLocation")).toLowerCase().contains(requested.toLowerCase()))).filter(candidate -> {
            Integer yearsOfExperience = (Integer) candidate.get("yearsOfExperience");
            if (filterMinExperience != null) {
                if (yearsOfExperience == null || yearsOfExperience < filterMinExperience) {
                    return false;
                }
            }
            if (filterMaxExperience != null) {
                if (yearsOfExperience == null || yearsOfExperience > filterMaxExperience) {
                    return false;
                }
            }
            return true;
        }).filter(candidate -> {
            if (profileUpdated == null || profileUpdated.isBlank()) {
                return true;
            }
            LocalDateTime updatedAt = (LocalDateTime) candidate.get("profileUpdatedAt");
            if (updatedAt == null) {
                return false;
            }
            LocalDateTime now = LocalDateTime.now();
            return switch (profileUpdated) {
                case "TODAY" -> updatedAt.toLocalDate().equals(now.toLocalDate());
                case "LAST_7_DAYS" -> updatedAt.isAfter(now.minusDays(7));
                case "LAST_30_DAYS" -> updatedAt.isAfter(now.minusDays(30));
                case "LAST_90_DAYS" -> updatedAt.isAfter(now.minusDays(90));
                default -> true;
            };
        }).filter(candidate -> noticePeriodId == null || noticePeriodId.equals(candidate.get("noticePeriodId"))).filter(candidate -> {
            if (minSalary == null && maxSalary == null) {
                return true;
            }
            Long expectedSalary = (Long) candidate.get("expectedSalary");
            if (expectedSalary == null) {
                return false;
            }
            if (minSalary != null && expectedSalary < minSalary) {
                return false;
            }
            if (maxSalary != null && expectedSalary > maxSalary) {
                return false;
            }
            return true;
        }).filter(candidate -> {
            if (employmentTypes == null || employmentTypes.isEmpty()) {
                return true;
            }
            @SuppressWarnings("unchecked")
            List<String> candidateTypes = (List<String>) candidate.get("preferredJobTypes");
            return candidateTypes.stream().anyMatch(type -> employmentTypes.stream().anyMatch(requested -> requested != null && type.equalsIgnoreCase(requested)));
        }).sorted(Comparator.comparing((Map<String, Object> candidate) -> (LocalDateTime) candidate.get("profileUpdatedAt"), Comparator.nullsLast(Comparator.naturalOrder())).reversed()).toList();
        log.debug("Matching candidates resolved :: caller={} resultCount={}", userId, result.size());
        return result;
    }
}
