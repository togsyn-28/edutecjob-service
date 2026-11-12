package com.togsyn.tech.controller;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.CategoryField;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.service.CandidateMatchingService;
import com.togsyn.tech.service.ContactUnlockService;
import com.togsyn.tech.service.JobApplicationService;
import com.togsyn.tech.service.JobSeekerDynamicDataService;
import com.togsyn.tech.service.JobService;
import com.togsyn.tech.service.ProfileStatusService;
import com.togsyn.tech.service.ReferenceDataService;
import com.togsyn.tech.service.ShortlistService;
import com.togsyn.tech.utility.Constants;
import com.togsyn.tech.utility.KeycloakRoleMapper;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import com.togsyn.tech.repo.TeachingLevelRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;


@RestController
@RequestMapping("/category-fields")
public class CategoryFieldController {

    private static final Logger log = LoggerFactory.getLogger(CategoryFieldController.class);

    // Job creation/management was previously gated only by ownership
    // (see JobService's "Caller does not own this job" checks) -- correct
    // for preventing one recruiter tampering with another's job, but it
    // never verified the caller held the Recruiter role in the first
    // place, so any authenticated user of any role could call
    // POST /category-fields/job and become the "owner" of a brand-new
    // job. KeycloakRoleMapper is the existing, proven DB-role-code ->
    // Keycloak-realm-role-name normalizer (already used at signup-time
    // role assignment) -- reused here rather than hardcoding "recruiter"
    // a second time.
    private static final String RECRUITER_KEYCLOAK_ROLE =
            KeycloakRoleMapper.toKeycloakRoleName(Constants.ROLE_CODE_RECRUITER);

    private final ReferenceDataService referenceDataService;
    private final JobService jobService;
    private final JobApplicationService jobApplicationService;
    private final CandidateMatchingService candidateMatchingService;
    private final ShortlistService shortlistService;
    private final ContactUnlockService contactUnlockService;
    private final JobSeekerDynamicDataService jobSeekerDynamicDataService;
    private final ProfileStatusService profileStatusService;
    private final TeachingLevelRepository teachingLevelRepository;

    public CategoryFieldController(
            ReferenceDataService referenceDataService,
            JobService jobService,
            JobApplicationService jobApplicationService,
            CandidateMatchingService candidateMatchingService,
            ShortlistService shortlistService,
            ContactUnlockService contactUnlockService,
            JobSeekerDynamicDataService jobSeekerDynamicDataService,
            ProfileStatusService profileStatusService,
            TeachingLevelRepository teachingLevelRepository) {

        this.referenceDataService = referenceDataService;
        this.jobService = jobService;
        this.jobApplicationService = jobApplicationService;
        this.candidateMatchingService = candidateMatchingService;
        this.shortlistService = shortlistService;
        this.contactUnlockService = contactUnlockService;
        this.jobSeekerDynamicDataService = jobSeekerDynamicDataService;
        this.profileStatusService = profileStatusService;
        this.teachingLevelRepository = teachingLevelRepository;
    }

    @GetMapping("/skill/{skillId}")
    public ResponseEntity<List<CategoryField>> getCategoryFields(
            @PathVariable Long skillId) {

        log.debug("Fetching category fields :: skillId={}", skillId);

        List<CategoryField> fields = referenceDataService.getCategoryFields(skillId);

        log.debug("Category fields fetched :: skillId={} count={}", skillId, fields.size());

        return ResponseEntity.ok(fields);
    }

    @PostMapping("/dynamic-data")
    public ResponseEntity<?> saveDynamicData(
            @RequestBody JobSeekerDynamicDataDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        log.info("Save dynamic data requested :: caller={} skillId={}", callerUserId, dto.getSkillId());

        jobSeekerDynamicDataService.saveDynamicData(dto, callerUserId);

        log.info("Dynamic data saved successfully :: caller={} skillId={}", callerUserId, dto.getSkillId());

        return ResponseEntity.ok(
                Map.of("success", true, "message", "Dynamic data saved successfully")
        );
    }

    @GetMapping("/dynamic-data/{userId}/{skillId}")
    public ResponseEntity<?> getDynamicData(
            @PathVariable String userId,
            @PathVariable Long skillId,
            @AuthenticationPrincipal Jwt jwt) {

        log.debug("Fetching dynamic data :: caller={} userId={} skillId={}", jwt.getSubject(), userId, skillId);

        return ResponseEntity.ok(
                jobSeekerDynamicDataService.getDynamicData(
                        userId,
                        skillId,
                        jwt.getSubject()
                )
        );
    }

    @GetMapping("/recruiter/{skillId}")
    public ResponseEntity<?> getRecruiterCategoryFields(
            @PathVariable Long skillId) {

        log.debug("Fetching recruiter category fields :: skillId={}", skillId);

        return ResponseEntity.ok(
                referenceDataService
                        .getRecruiterCategoryFields(
                                skillId
                        )
        );
    }

    @PostMapping("/job")
    public ResponseEntity<?> saveJob(
            @Valid
            @RequestBody JobDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        verifyCallerHasRole(jwt, RECRUITER_KEYCLOAK_ROLE);

        String callerUserId = jwt.getSubject();
        log.info("Job save requested :: caller={} jobId={}", callerUserId, dto.getId());

        Long jobId = jobService.saveJob(dto, callerUserId);

        log.info("Job saved successfully :: caller={} jobId={}", callerUserId, jobId);

        return ResponseEntity.ok(Map.of("jobId", jobId));
    }


    @PostMapping("/job-dynamic-data")
    public ResponseEntity<?> saveJobDynamicData(
            @Valid
            @RequestBody
            JobDynamicRequirementDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        log.info("Save job dynamic requirements requested :: caller={} jobId={}", callerUserId, dto.getJobId());

        jobService.saveJobDynamicRequirements(dto, callerUserId);

        log.info("Job dynamic requirements saved successfully :: caller={} jobId={}", callerUserId, dto.getJobId());

        return ResponseEntity.ok(
                Map.of(
                        "success",
                        true
                )
        );
    }

    @GetMapping("/job-dynamic-data-display/{jobId}")
    public ResponseEntity<?> getJobDynamicDataDisplay(
            @PathVariable Long jobId) {

        log.debug("Fetching job dynamic requirements for display :: jobId={}", jobId);

        return ResponseEntity.ok(
                jobService
                        .getJobDynamicRequirementsDisplay(jobId)
        );

    }

    @GetMapping("/job-dynamic-data/{jobId}")
    public ResponseEntity<?> getJobDynamicData(
            @PathVariable Long jobId) {

        log.debug("Fetching job dynamic requirements :: jobId={}", jobId);

        return ResponseEntity.ok(
                jobService
                        .getJobDynamicRequirements(
                                jobId
                        )
        );
    }

    @GetMapping("/recruiter-jobs")
    public ResponseEntity<?> getJobs(@AuthenticationPrincipal Jwt jwt) {
        log.debug("Fetching recruiter jobs :: caller={}", jwt.getSubject());
        return ResponseEntity.ok(jobService.getJobs(jwt.getSubject()));
    }

    @GetMapping("/job/{jobId}")
    public ResponseEntity<?> getJob(
            @PathVariable Long jobId) {

        log.debug("Fetching job details :: jobId={}", jobId);

        return ResponseEntity.ok(
                jobService.getJob(jobId)
        );
    }

    @GetMapping("/job-count")
    public ResponseEntity<?> getJobCount(@AuthenticationPrincipal Jwt jwt) {
        log.debug("Fetching job count :: caller={}", jwt.getSubject());
        return ResponseEntity.ok(Map.of("count", jobService.getJobCount(jwt.getSubject())));
    }

    @GetMapping("/applicants-count")
    public ResponseEntity<?> getApplicantsCount(@AuthenticationPrincipal Jwt jwt) {
        log.debug("Fetching applicants count :: caller={}", jwt.getSubject());
        return ResponseEntity.ok(Map.of("count", jobApplicationService.getApplicantsCount(jwt.getSubject())));
    }

    @GetMapping("/matching-candidates")
    public ResponseEntity<?> getMatchingCandidates(

            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) List<String> skills,
            @RequestParam(required = false) List<String> locations,
            @RequestParam(required = false) String experienceRange,
            @RequestParam(required = false) String profileUpdated,
            @RequestParam(required = false) Long noticePeriodId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long minSalary,
            @RequestParam(required = false) Long maxSalary,
            @RequestParam(required = false) List<String> employmentType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        size = Math.min(size, Constants.MAX_PAGE_SIZE);

        log.info("Matching-candidates requested :: caller={} jobId={} categoryId={} page={} size={}",
                callerUserId, jobId, categoryId, page, size);

        List<Map<String, Object>> result = candidateMatchingService.getMatchingCandidates(
                callerUserId, jobId, skills, locations, experienceRange,
                profileUpdated, noticePeriodId, categoryId, minSalary, maxSalary, employmentType, page, size);

        log.debug("Matching-candidates resolved :: caller={} resultCount={}", callerUserId, result.size());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/applied-jobs")
    public ResponseEntity<?> getAppliedJobs(@AuthenticationPrincipal Jwt jwt) {
        log.debug("Fetching applied jobs :: caller={}", jwt.getSubject());
        return ResponseEntity.ok(jobApplicationService.getAppliedJobs(jwt.getSubject()));
    }

    @GetMapping("/job-applicants/{jobId}")
    public ResponseEntity<?> getApplicants(
            @PathVariable Long jobId,
            @AuthenticationPrincipal Jwt jwt) {

        log.debug("Fetching applicants :: caller={} jobId={}", jwt.getSubject(), jobId);

        return ResponseEntity.ok(jobApplicationService.getApplicants(jobId, jwt.getSubject()));
    }

    @PutMapping("/job/activate/{jobId}")
    public ResponseEntity<?> activateJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal Jwt jwt) {

        verifyCallerHasRole(jwt, RECRUITER_KEYCLOAK_ROLE);

        String callerUserId = jwt.getSubject();
        log.info("Job activation requested :: caller={} jobId={}", callerUserId, jobId);

        jobService.activateJob(jobId, callerUserId);

        log.info("Job activated successfully :: caller={} jobId={}", callerUserId, jobId);

        return ResponseEntity.ok(Map.of("message", "Job Activated Successfully"));
    }

    @PutMapping("/job/deactivate/{jobId}")
    public ResponseEntity<?> deactivateJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal Jwt jwt) {

        verifyCallerHasRole(jwt, RECRUITER_KEYCLOAK_ROLE);

        String callerUserId = jwt.getSubject();
        log.info("Job deactivation requested :: caller={} jobId={}", callerUserId, jobId);

        jobService.deactivateJob(jobId, callerUserId);

        log.info("Job deactivated successfully :: caller={} jobId={}", callerUserId, jobId);

        return ResponseEntity.ok(Map.of("message", "Job Deactivated Successfully"));
    }

    @DeleteMapping("/job/{jobId}")
    public ResponseEntity<?> deleteJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal Jwt jwt) {

        verifyCallerHasRole(jwt, RECRUITER_KEYCLOAK_ROLE);

        String callerUserId = jwt.getSubject();
        log.info("Job deletion requested :: caller={} jobId={}", callerUserId, jobId);

        jobService.deleteJob(jobId, callerUserId);

        log.info("Job deleted successfully :: caller={} jobId={}", callerUserId, jobId);

        return ResponseEntity.ok(Map.of("message", "Job Deleted Successfully"));
    }

    @PutMapping("/profile/status")
    public ResponseEntity<?> updateProfileStatus(
            @Valid @RequestBody ProfileStatusDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        log.info("Received profile status update request :: caller={}, role={}, active={}",
                callerUserId, dto.getRole(), dto.getActive());

//        verifyCallerHasRole(jwt, dto.getRole());

        profileStatusService.updateProfileStatus(callerUserId, dto);

        log.info("Profile status updated successfully :: userId={}", callerUserId);

        return ResponseEntity.ok(Map.of("message", "Profile Status Updated Successfully"));
    }

    @SuppressWarnings("unchecked")
    private void verifyCallerHasRole(Jwt jwt, String claimedRole) {
        Map<String, Object> realmAccess = jwt.getClaim("realm_access");
        List<String> roles = realmAccess != null
                ? (List<String>) realmAccess.getOrDefault("roles", List.of())
                : List.of();
        log.info("JWT realm_access = {}", realmAccess);
        log.info("JWT roles = {}", roles);
        log.info("Claimed role = {}", claimedRole);
        boolean hasRole = roles.stream().anyMatch(r -> r.equalsIgnoreCase(claimedRole));

        if (!hasRole) {
            log.warn("Blocked role-mismatch attempt :: caller={} claimed role={} but does not hold it",
                    jwt.getSubject(), claimedRole);
            throw new UnauthorizedAccessException("Caller does not hold claimed role: " + claimedRole);
        }
    }


    @GetMapping("/candidate-profile/{profileId}")
    public ResponseEntity<?> getCandidateProfile(
            @PathVariable Long profileId,
            @AuthenticationPrincipal Jwt jwt) {

        String recruiterUserId = jwt.getSubject();

        log.info("Candidate profile view requested :: recruiter={} profileId={}", recruiterUserId, profileId);

        Map<String, Object> profile = candidateMatchingService.getCandidateProfile(profileId, recruiterUserId);

        log.debug("Candidate profile resolved :: recruiter={} profileId={}", recruiterUserId, profileId);

        return ResponseEntity.ok(profile);
    }

    @GetMapping("/selected-category/{userId}")
    public ResponseEntity<?> getSelectedCategory(
            @PathVariable String userId,
            @AuthenticationPrincipal Jwt jwt) {

        log.debug("Fetching selected category :: caller={} userId={}", jwt.getSubject(), userId);

        return ResponseEntity.ok(
                jobSeekerDynamicDataService.getSelectedCategory(userId, jwt.getSubject())
        );
    }

    @PostMapping("/apply-job")
    public ResponseEntity<?> applyJob(
            @Valid
            @RequestBody ApplyJobDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        log.info("Apply-job requested :: caller={} jobId={}", callerUserId, dto.getJobId());

        String result = jobApplicationService.applyJob(dto.getJobId(), callerUserId);

        log.info("Apply-job result :: caller={} jobId={} result={}", callerUserId, dto.getJobId(), result);

        return ResponseEntity.ok(result);
    }

    @GetMapping("/teaching-levels")
    public ResponseEntity<?> getTeachingLevels() {

        log.debug("Fetching teaching levels");

        return ResponseEntity.ok(
                teachingLevelRepository.findAll()
        );
    }

    @GetMapping("/companies")
    public ResponseEntity<?> getCompanies(
            @RequestParam(required = false) Long skillId) {

        log.debug("Fetching companies :: skillId={}", skillId);

        return ResponseEntity.ok(
                referenceDataService.getCompanies(skillId)
        );
    }

    @PostMapping("/companies")
    public ResponseEntity<?> createCompany(
            @Valid
            @RequestBody CreateCompanyRequestDTO dto) {

        log.info("CreateCompany :: name={} skillId={}", dto.getCompanyName(), dto.getSkillId());

        return ResponseEntity.ok(
                referenceDataService.createCompany(dto.getCompanyName(), dto.getSkillId())
        );
    }

    @GetMapping("/notice-periods")
    public ResponseEntity<?> getNoticePeriods() {

        log.debug("Fetching notice periods");

        return ResponseEntity.ok(
                referenceDataService.getNoticePeriods()
        );
    }

    @GetMapping("/license-types")
    public ResponseEntity<?> getLicenseTypes() {

        log.debug("Fetching license types");

        return ResponseEntity.ok(
                referenceDataService.getLicenseTypes()
        );
    }

    @GetMapping("/vehicle-types")
    public ResponseEntity<?> getVehicleTypes() {

        log.debug("Fetching vehicle types");

        return ResponseEntity.ok(
                referenceDataService.getVehicleTypes()
        );
    }

    @GetMapping("/medical-qualifications")
    public ResponseEntity<?> getMedicalQualifications() {

        log.debug("Fetching medical qualifications");

        return ResponseEntity.ok(
                referenceDataService.getMedicalQualifications()

        );
    }

    @GetMapping("/medical-specializations")
    public ResponseEntity<?> getMedicalSpecializations() {

        log.debug("Fetching medical specializations");

        return ResponseEntity.ok(
                referenceDataService.getMedicalSecialization()

        );
    }

    @GetMapping("/all-jobs")
    public ResponseEntity<?> getAllJobs(

            @RequestParam(required = false)
            String searchText,

            @RequestParam(required = false)
            List<String> locations,

            @RequestParam(required = false)
            List<String> employmentType,

            @RequestParam(required = false)
            List<String> skills,

            @RequestParam(required = false)
            String experienceRange,

            @RequestParam(required = false)
            String postedDate,

            @RequestParam(required = false)
            String salaryRange,

            @RequestParam(required = false)
            List<String> workMode,

            @RequestParam(required = false)
            Long categoryId,

            @RequestParam(required = false)
            String userId,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size) {

        size = Math.min(size, Constants.MAX_PAGE_SIZE);

        log.info("All-jobs search requested :: searchText={} categoryId={} userId={} page={} size={}",
                searchText, categoryId, userId, page, size);

        List<JobSearchResponseDTO> result = jobService.getAllJobs(
                searchText,
                locations,
                employmentType,
                skills,
                experienceRange,
                postedDate,
                salaryRange,
                workMode,
                categoryId,
                userId,
                page,
                size
        );

        log.debug("All-jobs search resolved :: resultCount={}", result.size());

        return ResponseEntity.ok(result);
    }

    @PostMapping("/save-job")
    public ResponseEntity<?> saveJob(
            @Valid
            @RequestBody SaveJobDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        log.info("Save-job (bookmark) requested :: userId={} jobId={}", callerUserId, dto.getJobId());

        String result = jobService.saveJob(dto, callerUserId);

        log.info("Save-job (bookmark) result :: userId={} jobId={} result={}",
                callerUserId, dto.getJobId(), result);

        return ResponseEntity.ok(result);

    }

    @GetMapping("/saved-jobs")
    public ResponseEntity<?> getSavedJobs(@AuthenticationPrincipal Jwt jwt) {
        log.debug("Fetching saved jobs :: caller={}", jwt.getSubject());
        return ResponseEntity.ok(jobService.getSavedJobs(jwt.getSubject()));
    }

    @DeleteMapping("/saved-jobs/{jobId}")
    public ResponseEntity<?> unsaveJob(
            @PathVariable String jobId,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        log.info("Unsave-job requested :: userId={} jobId={}", callerUserId, jobId);

        String result = jobService.unsaveJob(jobId, callerUserId);

        log.info("Unsave-job result :: userId={} jobId={} result={}", callerUserId, jobId, result);

        return ResponseEntity.ok(result);
    }


    @PostMapping("/unlock-contact")
    public ResponseEntity<?> unlockContact(
            @Valid
            @RequestBody UnlockContactDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        // Same ownership-check pattern as viewUserProfile/WalletController:
        // the caller must be the recruiter being charged, not whoever they name in the body.
        if (callerUserId == null || !callerUserId.equals(dto.getRecruiterUserId())) {
            log.warn("Blocked IDOR attempt on contact unlock :: caller={} tried to charge recruiter={}",
                    callerUserId, dto.getRecruiterUserId());
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }

        log.info("UnlockContact :: caller={} unlocking candidate={}", callerUserId, dto.getCandidateUserId());

        Map<String, Object> response = new HashMap<>();
        response.put("message", contactUnlockService.unlockContact(callerUserId, dto.getCandidateUserId()));

        log.info("UnlockContact completed :: caller={} candidate={} result={}",
                callerUserId, dto.getCandidateUserId(), response.get("message"));

        return ResponseEntity.ok(response);
    }

    @GetMapping("/unlock-cost")
    public ResponseEntity<ViewCostResponseDTO> getUnlockCost(
            @RequestParam String candidateUserId,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        return ResponseEntity.ok(contactUnlockService.getUnlockCost(callerUserId, candidateUserId));
    }

    @GetMapping("/contact-unlocked")
    public ResponseEntity<?> isContactUnlocked(
            @RequestParam String candidateUserId,
            @AuthenticationPrincipal Jwt jwt) {

        log.debug("Checking contact-unlocked status :: caller={} candidate={}", jwt.getSubject(), candidateUserId);

        return ResponseEntity.ok(
                contactUnlockService.isContactUnlocked(jwt.getSubject(), candidateUserId)
        );
    }

    @GetMapping("/machine-expertise")
    public ResponseEntity<?> getMachineExpertise() {

        log.debug("Fetching machine expertise list");

        return ResponseEntity.ok(
                referenceDataService.getMachineExpertise()
        );
    }

    @GetMapping("/quality-standards")
    public ResponseEntity<?> getQualityStandards() {

        log.debug("Fetching quality standards list");

        return ResponseEntity.ok(
                referenceDataService.getQualityStandards()
        );
    }

    @GetMapping("/safety-certifications")
    public ResponseEntity<?> getSafetyCertifications() {

        log.debug("Fetching safety certifications list");

        return ResponseEntity.ok(
                referenceDataService.getSafetyCertifications()
        );
    }


    @GetMapping("/production-line-types")
    public ResponseEntity<?> getProductionLineTypes() {

        log.debug("Fetching production line types");

        return ResponseEntity.ok(
                referenceDataService.getProductionLineTypes()
        );
    }

    @GetMapping("/sales-domain-expertise")
    public ResponseEntity<?> getSalesDomainExpertise() {

        log.debug("Fetching sales domain expertise");

        return ResponseEntity.ok(
                referenceDataService
                        .getSalesDomainExpertise()
        );
    }

    @GetMapping("/marketing-tools")
    public ResponseEntity<?> getMarketingTools() {

        log.debug("Fetching marketing tools");

        return ResponseEntity.ok(
                referenceDataService
                        .getMarketingTools()
        );
    }

    @GetMapping("/preferred-sales-types")
    public ResponseEntity<?> getPreferredSalesTypes() {

        log.debug("Fetching preferred sales types");

        return ResponseEntity.ok(
                referenceDataService
                        .getPreferredSalesTypes()
        );
    }

    @GetMapping("/finance-domain-expertise")
    public ResponseEntity<?> getFinanceDomainExpertise() {
        log.debug("Fetching finance domain expertise");
        return ResponseEntity.ok(referenceDataService.getFinanceDomainExpertise());
    }


    @GetMapping("/finance-certifications")
    public ResponseEntity<?> getFinanceCertifications() {
        log.debug("Fetching finance certifications");
        return ResponseEntity.ok(referenceDataService.getFinanceCertifications());
    }


    @GetMapping("/finance-software")
    public ResponseEntity<?> getFinanceSoftware() {
        log.debug("Fetching finance software list");
        return ResponseEntity.ok(referenceDataService.getFinanceSoftware());
    }

    @GetMapping("/competitive-exams")
    public ResponseEntity<?> getCompetitiveExams() {
        log.debug("Fetching competitive exams");
        return ResponseEntity.ok(referenceDataService.getCompetitiveExams());
    }

    @GetMapping("/government-job-categories")
    public ResponseEntity<?> getGovernmentJobCategories() {
        log.debug("Fetching government job categories");
        return ResponseEntity.ok(referenceDataService.getGovernmentJobCategories());
    }

    @GetMapping("/hospitality-domains")
    public ResponseEntity<?> getHospitalityDomains() {
        log.debug("Fetching hospitality domains");
        return ResponseEntity.ok(referenceDataService.getHospitalityDomain());
    }

    @GetMapping("/hospitality-certifications")
    public ResponseEntity<?> getHospitalityCertifications() {
        log.debug("Fetching hospitality certifications");
        return ResponseEntity.ok(referenceDataService.getHospitalityCertifications());
    }

    @PostMapping("/master-value")
    public ResponseEntity<?> createMasterValue(
            @Valid @RequestBody MasterValueRequest request
    ) {

        log.info("Master value request received :: type={} value={}", request.getType(), request.getValue());

        Map<String, Object> result = referenceDataService
                .createMasterValue(
                        request
                );

        log.info("Master value resolved :: type={} value={} id={}",
                request.getType(), request.getValue(), result.get("id"));

        return ResponseEntity.ok(result);

    }

    @PostMapping("/shortlist")
    public ResponseEntity<String> shortlistCandidate(
            @Valid @RequestBody ShortListRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        String recruiterUserId = jwt.getSubject();

        log.info("Shortlist request received :: recruiter={} candidate={}",
                recruiterUserId, request.getCandidateUserId());

        String response = shortlistService.shortlistCandidate(
                recruiterUserId,
                request.getCandidateUserId()
        );

        log.info("Shortlist request result :: recruiter={} candidate={} result={}",
                recruiterUserId, request.getCandidateUserId(), response);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/shortlisted-count")
    public ResponseEntity<Map<String, Long>>
    getShortlistedCount(
            @AuthenticationPrincipal Jwt jwt) {

        String recruiterUserId = jwt.getSubject();
        log.debug("Fetching shortlisted count :: recruiter={}", recruiterUserId);

        Long count =
                shortlistService
                        .getShortlistedCount(
                                recruiterUserId);

        return ResponseEntity.ok(
                Map.of("count", count)
        );
    }

    @GetMapping("/shortlisted")
    public ResponseEntity<List<ShortlistedCandidateDTO>>
    getShortlistedCandidates(
            @AuthenticationPrincipal Jwt jwt) {

        String recruiterUserId = jwt.getSubject();
        log.debug("Fetching shortlisted candidates :: recruiter={}", recruiterUserId);

        return ResponseEntity.ok(
                shortlistService
                        .getShortlistedCandidates(
                                recruiterUserId)
        );
    }

    @DeleteMapping("/remove-shortlist")
    public ResponseEntity<String>
    removeShortlist(
            @Valid @RequestBody ShortListRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        String recruiterUserId = jwt.getSubject();

        log.info("Remove-shortlist requested :: recruiter={} candidate={}",
                recruiterUserId, request.getCandidateUserId());

        String response = shortlistService.removeShortlist(
                recruiterUserId,
                request.getCandidateUserId()
        );

        log.info("Remove-shortlist completed :: recruiter={} candidate={}",
                recruiterUserId, request.getCandidateUserId());

        return ResponseEntity.ok(response);
    }

}
