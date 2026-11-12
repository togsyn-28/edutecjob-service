package com.togsyn.tech.service;

import com.togsyn.tech.entity.Job;
import com.togsyn.tech.entity.JobSeekerDynamicData;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.SkillGroupMember;
import com.togsyn.tech.entity.SubSkill;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.ContactUnlockRepository;
import com.togsyn.tech.repo.JobApplicationRepository;
import com.togsyn.tech.repo.JobRepository;
import com.togsyn.tech.repo.JobSeekerDynamicDataRepository;
import com.togsyn.tech.repo.JobSeekerProfileRepository;
import com.togsyn.tech.repo.SkillGroupMemberRepository;
import com.togsyn.tech.repo.SubSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CandidateMatchingServiceTest {

    @Mock
    private JobSeekerProfileRepository jobSeekerProfileRepository;
    @Mock
    private ContactUnlockRepository contactUnlockRepository;
    @Mock
    private S3Service s3Service;
    @Mock
    private JobSeekerDynamicDataRepository jobSeekerDynamicDataRepository;
    @Mock
    private SubSkillRepository subSkillRepository;
    @Mock
    private SkillGroupMemberRepository skillGroupMemberRepository;
    @Mock
    private JobRepository jobRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private DynamicFieldResolverService dynamicFieldResolverService;
    private CandidateMatchingService service;
    private static final String RECRUITER_ID = "recruiter-1";
    private static final String CANDIDATE_ID = "candidate-1";

    @BeforeEach
    void setUp() {
        service = new CandidateMatchingService(jobSeekerProfileRepository, contactUnlockRepository, s3Service, jobSeekerDynamicDataRepository, subSkillRepository, skillGroupMemberRepository, jobRepository, jobApplicationRepository, dynamicFieldResolverService);
        ReflectionTestUtils.setField(service, "jobSeekerProfileRepository", jobSeekerProfileRepository);
        ReflectionTestUtils.setField(service, "contactUnlockRepository", contactUnlockRepository);
        ReflectionTestUtils.setField(service, "s3Service", s3Service);
        ReflectionTestUtils.setField(service, "jobSeekerDynamicDataRepository", jobSeekerDynamicDataRepository);
        ReflectionTestUtils.setField(service, "subSkillRepository", subSkillRepository);
        ReflectionTestUtils.setField(service, "skillGroupMemberRepository", skillGroupMemberRepository);
        ReflectionTestUtils.setField(service, "jobRepository", jobRepository);
        ReflectionTestUtils.setField(service, "jobApplicationRepository", jobApplicationRepository);
        ReflectionTestUtils.setField(service, "dynamicFieldResolverService", dynamicFieldResolverService);
    }

    private SubSkill buildSubSkill(Long id, String name) {
        SubSkill s = new SubSkill();
        s.setId(id);
        s.setName(name);
        return s;
    }
    // ---------- getCandidateProfile ----------

    @Test
    void getCandidateProfile_ShouldMaskContact_WhenNotUnlocked() {
        UserDetails userDetails = new UserDetails();
        userDetails.setUserId(CANDIDATE_ID);
        userDetails.setFirstName("Jane");
        userDetails.setLastName("Doe");
        userDetails.setPhone("9999999999");
        userDetails.setEmail("jane@example.com");
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(1L);
        profile.setUserDetails(userDetails);
        when(jobSeekerProfileRepository.findById(1L)).thenReturn(Optional.of(profile));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        when(jobSeekerDynamicDataRepository.findByUserId(CANDIDATE_ID)).thenReturn(List.of());
        Map<String, Object> result = service.getCandidateProfile(1L, RECRUITER_ID);
        assertThat(result.get("phone")).isEqualTo("**********");
        assertThat(result.get("email")).isEqualTo("**************");
        assertThat(result.get("contactUnlocked")).isEqualTo(false);
    }

    @Test
    void getCandidateProfile_ShouldRevealContact_WhenUnlocked() {
        UserDetails userDetails = new UserDetails();
        userDetails.setUserId(CANDIDATE_ID);
        userDetails.setPhone("9999999999");
        userDetails.setEmail("jane@example.com");
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(1L);
        profile.setUserDetails(userDetails);
        when(jobSeekerProfileRepository.findById(1L)).thenReturn(Optional.of(profile));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(true);
        when(jobSeekerDynamicDataRepository.findByUserId(CANDIDATE_ID)).thenReturn(List.of());
        Map<String, Object> result = service.getCandidateProfile(1L, RECRUITER_ID);
        assertThat(result.get("phone")).isEqualTo("9999999999");
        assertThat(result.get("email")).isEqualTo("jane@example.com");
    }

    @Test
    void getCandidateProfile_ShouldThrowNoSuchElementException_WhenProfileMissing() {
        when(jobSeekerProfileRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class, () -> service.getCandidateProfile(1L, RECRUITER_ID));
    }

    @Test
    void getCandidateProfile_ShouldGeneratePresignedResumeUrl_WhenUnlockedAndKeyPresent() {
        UserDetails userDetails = new UserDetails();
        userDetails.setUserId(CANDIDATE_ID);
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(1L);
        profile.setUserDetails(userDetails);
        profile.setResumeS3Key("resumes/candidate-1.pdf");
        when(jobSeekerProfileRepository.findById(1L)).thenReturn(Optional.of(profile));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(true);
        when(jobSeekerDynamicDataRepository.findByUserId(CANDIDATE_ID)).thenReturn(List.of());
        when(s3Service.generatePresignedUrl("resumes/candidate-1.pdf")).thenReturn("https://s3.example.com/presigned-url");
        Map<String, Object> result = service.getCandidateProfile(1L, RECRUITER_ID);
        assertThat(result.get("resumeUrl")).isEqualTo("https://s3.example.com/presigned-url");
    }

    @Test
    void getCandidateProfile_ShouldReturnNullResumeUrl_WhenNotUnlocked() {
        UserDetails userDetails = new UserDetails();
        userDetails.setUserId(CANDIDATE_ID);
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(1L);
        profile.setUserDetails(userDetails);
        profile.setResumeS3Key("resumes/candidate-1.pdf");
        when(jobSeekerProfileRepository.findById(1L)).thenReturn(Optional.of(profile));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        when(jobSeekerDynamicDataRepository.findByUserId(CANDIDATE_ID)).thenReturn(List.of());
        Map<String, Object> result = service.getCandidateProfile(1L, RECRUITER_ID);
        assertThat(result.get("resumeUrl")).isNull();
        verifyNoInteractions(s3Service);
    }
    // ---------- getMatchingCandidates ----------

    @Test
    void getMatchingCandidates_ShouldReturnEmptyList_WhenNoTargetJob() {
        when(jobRepository.findTopByCreatedByUserIdOrderByCreatedAtDesc(RECRUITER_ID)).thenReturn(null);
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, null, null, null, null, null, null, null, null, null, null, 0, 10);
        assertThat(result).isEmpty();
    }

    @Test
    void getMatchingCandidates_ShouldThrowUnauthorizedAccessException_WhenJobNotOwned() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId("someone-else");
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        assertThrows(UnauthorizedAccessException.class, () -> service.getMatchingCandidates(RECRUITER_ID, 5L, null, null, null, null, null, null, null, null, null, 0, 10));
    }

    @Test
    void getMatchingCandidates_ShouldReturnCandidates_WhenNoFiltersApplied() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails userDetails = new UserDetails();
        userDetails.setUserId(CANDIDATE_ID);
        userDetails.setFirstName("Jane");
        userDetails.setLastName("Doe");
        userDetails.setDeleted(false);
        JobSeekerProfile candidateProfile = new JobSeekerProfile();
        candidateProfile.setId(1L);
        candidateProfile.setUserDetails(userDetails);
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(candidateProfile));
        when(jobSeekerDynamicDataRepository.findByUserId(CANDIDATE_ID)).thenReturn(List.of());
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(CANDIDATE_ID, RECRUITER_ID)).thenReturn(false);
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, null, null, null, null, null, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("firstName")).isEqualTo("Jane");
    }

    @Test
    void getMatchingCandidates_ShouldFilterOutDeletedUsers() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails deletedUser = new UserDetails();
        deletedUser.setUserId(CANDIDATE_ID);
        deletedUser.setDeleted(true);
        JobSeekerProfile deletedProfile = new JobSeekerProfile();
        deletedProfile.setUserDetails(deletedUser);
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(deletedProfile));
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, null, null, null, null, null, null, null, null, null, 0, 10);
        assertThat(result).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void getMatchingCandidates_ShouldFilterBySkillName() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails candidate1 = new UserDetails();
        candidate1.setUserId("cand-1");
        candidate1.setDeleted(false);
        JobSeekerProfile profile1 = new JobSeekerProfile();
        profile1.setUserDetails(candidate1);
        UserDetails candidate2 = new UserDetails();
        candidate2.setUserId("cand-2");
        candidate2.setDeleted(false);
        JobSeekerProfile profile2 = new JobSeekerProfile();
        profile2.setUserDetails(candidate2);
        JobSeekerDynamicData skillsData = new JobSeekerDynamicData();
        skillsData.setFieldKey("skills");
        skillsData.setFieldValue("[1]");
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(profile1, profile2));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-1")).thenReturn(List.of(skillsData));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-2")).thenReturn(List.of());
        when(subSkillRepository.findById(1L)).thenReturn(Optional.of(buildSubSkill(1L, "Java")));
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any())).thenReturn(false);
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, List.of("java"), null, null, null, null, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("firstName")).isNull(); // firstName not set on candidate1 in this test
        assertThat(((List<String>) result.get(0).get("skills"))).containsExactly("Java");
    }

    @Test
    @SuppressWarnings("unchecked")
    void getMatchingCandidates_ShouldExpandUmbrellaSkill_ToMatchItsMembers() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails candidate1 = new UserDetails();
        candidate1.setUserId("cand-1");
        candidate1.setDeleted(false);
        JobSeekerProfile profile1 = new JobSeekerProfile();
        profile1.setUserDetails(candidate1);
        JobSeekerDynamicData skillsData = new JobSeekerDynamicData();
        skillsData.setFieldKey("skills");
        skillsData.setFieldValue("[1]"); // candidate tagged with subskill id 1 -> "Java"

        SubSkill backendDevelopment = buildSubSkill(256L, "Backend Development");
        SubSkill java = buildSubSkill(1L, "Java");
        SkillGroupMember member = new SkillGroupMember();
        member.setGroupSubskillId(256L);
        member.setMemberSubskillId(1L);

        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(profile1));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-1")).thenReturn(List.of(skillsData));
        when(subSkillRepository.findById(1L)).thenReturn(Optional.of(java));
        when(subSkillRepository.findByNameIgnoreCase("Backend Development")).thenReturn(Optional.of(backendDevelopment));
        when(skillGroupMemberRepository.findByGroupSubskillId(256L)).thenReturn(List.of(member));
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any())).thenReturn(false);

        // Recruiter searches the umbrella term; candidate only has the specific "Java" tag.
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, List.of("Backend Development"), null, null, null, null, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
        assertThat(((List<String>) result.get(0).get("skills"))).containsExactly("Java");
    }

    @Test
    void getMatchingCandidates_ShouldFilterByLocation() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails candidate1 = new UserDetails();
        candidate1.setUserId("cand-1");
        candidate1.setDeleted(false);
        JobSeekerProfile profile1 = new JobSeekerProfile();
        profile1.setUserDetails(candidate1);
        profile1.setCurrentLocation("Hyderabad");
        UserDetails candidate2 = new UserDetails();
        candidate2.setUserId("cand-2");
        candidate2.setDeleted(false);
        JobSeekerProfile profile2 = new JobSeekerProfile();
        profile2.setUserDetails(candidate2);
        profile2.setCurrentLocation("Bangalore");
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(profile1, profile2));
        when(jobSeekerDynamicDataRepository.findByUserId(any())).thenReturn(List.of());
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any())).thenReturn(false);
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, null, List.of("Hyderabad"), null, null, null, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("currentLocation")).isEqualTo("Hyderabad");
    }

    @Test
    void getMatchingCandidates_ShouldFilterByProfileUpdatedToday() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails recent = new UserDetails();
        recent.setUserId("cand-recent");
        recent.setDeleted(false);
        JobSeekerProfile recentProfile = new JobSeekerProfile();
        recentProfile.setUserDetails(recent);
        recentProfile.setProfileUpdatedAt(LocalDateTime.now());
        UserDetails stale = new UserDetails();
        stale.setUserId("cand-stale");
        stale.setDeleted(false);
        JobSeekerProfile staleProfile = new JobSeekerProfile();
        staleProfile.setUserDetails(stale);
        staleProfile.setProfileUpdatedAt(LocalDateTime.now().minusDays(30));
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(recentProfile, staleProfile));
        when(jobSeekerDynamicDataRepository.findByUserId(any())).thenReturn(List.of());
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any())).thenReturn(false);
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, null, null, null, "TODAY", null, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
    }

    @Test
    void getMatchingCandidates_ShouldExcludeCandidate_WhenProfileUpdatedAtNullButFilterApplied() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails candidate = new UserDetails();
        candidate.setUserId("cand-1");
        candidate.setDeleted(false);
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setUserDetails(candidate);
        profile.setProfileUpdatedAt(null);
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(profile));
        when(jobSeekerDynamicDataRepository.findByUserId(any())).thenReturn(List.of());
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, null, null, null, "LAST_7_DAYS", null, null, null, null, null, 0, 10);
        assertThat(result).isEmpty();
    }

    @Test
    void getMatchingCandidates_ShouldFilterByNoticePeriod() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails matching = new UserDetails();
        matching.setUserId("cand-match");
        matching.setDeleted(false);
        JobSeekerProfile matchingProfile = new JobSeekerProfile();
        matchingProfile.setUserDetails(matching);
        UserDetails nonMatching = new UserDetails();
        nonMatching.setUserId("cand-nomatch");
        nonMatching.setDeleted(false);
        JobSeekerProfile nonMatchingProfile = new JobSeekerProfile();
        nonMatchingProfile.setUserDetails(nonMatching);
        JobSeekerDynamicData noticeMatch = new JobSeekerDynamicData();
        noticeMatch.setFieldKey("noticePeriod");
        noticeMatch.setFieldValue("2");
        JobSeekerDynamicData noticeNoMatch = new JobSeekerDynamicData();
        noticeNoMatch.setFieldKey("noticePeriod");
        noticeNoMatch.setFieldValue("3");
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(matchingProfile, nonMatchingProfile));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-match")).thenReturn(List.of(noticeMatch));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-nomatch")).thenReturn(List.of(noticeNoMatch));
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any())).thenReturn(false);
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, null, null, null, null, 2L, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("noticePeriodId")).isEqualTo(2L);
    }

    @Test
    void getMatchingCandidates_ShouldFilterByExperienceRange() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails inRange = new UserDetails();
        inRange.setUserId("cand-inrange");
        inRange.setDeleted(false);
        JobSeekerProfile inRangeProfile = new JobSeekerProfile();
        inRangeProfile.setUserDetails(inRange);
        inRangeProfile.setYearsOfExperience(4);
        UserDetails outOfRange = new UserDetails();
        outOfRange.setUserId("cand-outofrange");
        outOfRange.setDeleted(false);
        JobSeekerProfile outOfRangeProfile = new JobSeekerProfile();
        outOfRangeProfile.setUserDetails(outOfRange);
        outOfRangeProfile.setYearsOfExperience(10);
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(inRangeProfile, outOfRangeProfile));
        when(jobSeekerDynamicDataRepository.findByUserId(any())).thenReturn(List.of());
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any())).thenReturn(false);
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, null, null, "2-6", null, null, null, null, null, null, 0, 10);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("yearsOfExperience")).isEqualTo(4);
    }

    @Test
    void getMatchingCandidates_ShouldFilterBySalaryRange() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails inRange = new UserDetails();
        inRange.setUserId("cand-inrange");
        inRange.setDeleted(false);
        JobSeekerProfile inRangeProfile = new JobSeekerProfile();
        inRangeProfile.setUserDetails(inRange);
        UserDetails outOfRange = new UserDetails();
        outOfRange.setUserId("cand-outofrange");
        outOfRange.setDeleted(false);
        JobSeekerProfile outOfRangeProfile = new JobSeekerProfile();
        outOfRangeProfile.setUserDetails(outOfRange);
        JobSeekerDynamicData salaryInRange = new JobSeekerDynamicData();
        salaryInRange.setFieldKey("expectedSalary");
        salaryInRange.setFieldValue("50000");
        JobSeekerDynamicData salaryOutOfRange = new JobSeekerDynamicData();
        salaryOutOfRange.setFieldKey("expectedSalary");
        salaryOutOfRange.setFieldValue("90000");
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(inRangeProfile, outOfRangeProfile));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-inrange")).thenReturn(List.of(salaryInRange));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-outofrange")).thenReturn(List.of(salaryOutOfRange));
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any())).thenReturn(false);
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, null, null, null, null, null, null, 30000L, 60000L, null, 0, 10);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("expectedSalary")).isEqualTo(50000L);
    }

    @Test
    void getMatchingCandidates_ShouldExcludeCandidate_WhenNoExpectedSalary_ButSalaryFilterApplied() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails candidate = new UserDetails();
        candidate.setUserId("cand-1");
        candidate.setDeleted(false);
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setUserDetails(candidate);
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(profile));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-1")).thenReturn(List.of());
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, null, null, null, null, null, null, 30000L, null, null, 0, 10);
        assertThat(result).isEmpty();
    }

    @Test
    void getMatchingCandidates_ShouldFilterByPreferredEmploymentType() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        job.setCategoryId(1L);
        UserDetails fullTimeCandidate = new UserDetails();
        fullTimeCandidate.setUserId("cand-fulltime");
        fullTimeCandidate.setDeleted(false);
        JobSeekerProfile fullTimeProfile = new JobSeekerProfile();
        fullTimeProfile.setUserDetails(fullTimeCandidate);
        UserDetails contractCandidate = new UserDetails();
        contractCandidate.setUserId("cand-contract");
        contractCandidate.setDeleted(false);
        JobSeekerProfile contractProfile = new JobSeekerProfile();
        contractProfile.setUserDetails(contractCandidate);
        JobSeekerDynamicData fullTimePref = new JobSeekerDynamicData();
        fullTimePref.setFieldKey("preferredJobType");
        fullTimePref.setFieldValue("[FULL_TIME, CONTRACT]");
        JobSeekerDynamicData contractPref = new JobSeekerDynamicData();
        contractPref.setFieldKey("preferredJobType");
        contractPref.setFieldValue("[PART_TIME]");
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobSeekerProfileRepository.findBySkillIdAndActiveTrue(1L)).thenReturn(List.of(fullTimeProfile, contractProfile));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-fulltime")).thenReturn(List.of(fullTimePref));
        when(jobSeekerDynamicDataRepository.findByUserId("cand-contract")).thenReturn(List.of(contractPref));
        when(jobApplicationRepository.existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(any(), any())).thenReturn(false);
        List<Map<String, Object>> result = service.getMatchingCandidates(RECRUITER_ID, 5L, null, null, null, null, null, null, null, null, List.of("FULL_TIME"), 0, 10);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("id")).isEqualTo(fullTimeProfile.getId());
    }
}
