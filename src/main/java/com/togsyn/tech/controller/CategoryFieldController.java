package com.togsyn.tech.controller;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.CandidateShortlist;
import com.togsyn.tech.entity.CategoryField;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.service.CategoryFieldService;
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

    private final CategoryFieldService categoryFieldService;
    private final TeachingLevelRepository teachingLevelRepository;

    public CategoryFieldController(
            CategoryFieldService categoryFieldService,
            TeachingLevelRepository teachingLevelRepository) {

        this.categoryFieldService = categoryFieldService;
        this.teachingLevelRepository = teachingLevelRepository;
    }

    @GetMapping("/skill/{skillId}")
    public ResponseEntity<List<CategoryField>> getCategoryFields(
            @PathVariable Long skillId) {

        log.debug("Fetching category fields :: skillId={}", skillId);

        List<CategoryField> fields = categoryFieldService.getCategoryFields(skillId);

        log.debug("Category fields fetched :: skillId={} count={}", skillId, fields.size());

        return ResponseEntity.ok(fields);
    }

    @PostMapping("/dynamic-data")
    public ResponseEntity<?> saveDynamicData(
            @RequestBody JobSeekerDynamicDataDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        log.info("Save dynamic data requested :: caller={} skillId={}", callerUserId, dto.getSkillId());

        categoryFieldService.saveDynamicData(dto, callerUserId);

        log.info("Dynamic data saved successfully :: caller={} skillId={}", callerUserId, dto.getSkillId());

        return ResponseEntity.ok(
                Map.of("success", true, "message", "Dynamic data saved successfully")
        );
    }

    @GetMapping("/dynamic-data/{userId}/{skillId}")
    public ResponseEntity<?> getDynamicData(
            @PathVariable String userId,
            @PathVariable Long skillId) {

        log.debug("Fetching dynamic data :: userId={} skillId={}", userId, skillId);

        return ResponseEntity.ok(
                categoryFieldService.getDynamicData(
                        userId,
                        skillId
                )
        );
    }

    @GetMapping("/recruiter/{skillId}")
    public ResponseEntity<?> getRecruiterCategoryFields(
            @PathVariable Long skillId) {

        log.debug("Fetching recruiter category fields :: skillId={}", skillId);

        return ResponseEntity.ok(
                categoryFieldService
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

        String callerUserId = jwt.getSubject();
        log.info("Job save requested :: caller={} jobId={}", callerUserId, dto.getId());

        Long jobId = categoryFieldService.saveJob(dto, callerUserId);

        log.info("Job saved successfully :: caller={} jobId={}", callerUserId, jobId);

        return ResponseEntity.ok(Map.of("jobId", jobId));
    }


    @PostMapping("/job-dynamic-data")
    public ResponseEntity<?> saveJobDynamicData(
            @RequestBody
            JobDynamicRequirementDTO dto) {

        log.info("Save job dynamic requirements requested :: jobId={}", dto.getJobId());

        categoryFieldService.saveJobDynamicRequirements(dto);

        log.info("Job dynamic requirements saved successfully :: jobId={}", dto.getJobId());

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
                categoryFieldService
                        .getJobDynamicRequirementsDisplay(jobId)
        );

    }

    @GetMapping("/job-dynamic-data/{jobId}")
    public ResponseEntity<?> getJobDynamicData(
            @PathVariable Long jobId) {

        log.debug("Fetching job dynamic requirements :: jobId={}", jobId);

        return ResponseEntity.ok(
                categoryFieldService
                        .getJobDynamicRequirements(
                                jobId
                        )
        );
    }

    @GetMapping("/recruiter-jobs")
    public ResponseEntity<?> getJobs(@AuthenticationPrincipal Jwt jwt) {
        log.debug("Fetching recruiter jobs :: caller={}", jwt.getSubject());
        return ResponseEntity.ok(categoryFieldService.getJobs(jwt.getSubject()));
    }

    @GetMapping("/job/{jobId}")
    public ResponseEntity<?> getJob(
            @PathVariable Long jobId) {

        log.debug("Fetching job details :: jobId={}", jobId);

        return ResponseEntity.ok(
                categoryFieldService.getJob(jobId)
        );
    }

    @GetMapping("/job-count")
    public ResponseEntity<?> getJobCount(@AuthenticationPrincipal Jwt jwt) {
        log.debug("Fetching job count :: caller={}", jwt.getSubject());
        return ResponseEntity.ok(Map.of("count", categoryFieldService.getJobCount(jwt.getSubject())));
    }

    @GetMapping("/applicants-count")
    public ResponseEntity<?> getApplicantsCount(@AuthenticationPrincipal Jwt jwt) {
        log.debug("Fetching applicants count :: caller={}", jwt.getSubject());
        return ResponseEntity.ok(Map.of("count", categoryFieldService.getApplicantsCount(jwt.getSubject())));
    }

    @GetMapping("/matching-candidates")
    public ResponseEntity<?> getMatchingCandidates(

            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) List<String> skills,
            @RequestParam(required = false) List<String> locations,
            @RequestParam(required = false) String experienceRange,
            @RequestParam(required = false) String profileUpdated,
            @RequestParam(required = false) Long noticePeriodId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        log.info("Matching-candidates requested :: caller={} jobId={} page={} size={}",
                callerUserId, jobId, page, size);

        List<Map<String, Object>> result = categoryFieldService.getMatchingCandidates(
                callerUserId, jobId, skills, locations, experienceRange,
                profileUpdated, noticePeriodId, page, size);

        log.debug("Matching-candidates resolved :: caller={} resultCount={}", callerUserId, result.size());

        return ResponseEntity.ok(result);
    }

    @GetMapping("/applied-jobs")
    public ResponseEntity<?> getAppliedJobs(@AuthenticationPrincipal Jwt jwt) {
        log.debug("Fetching applied jobs :: caller={}", jwt.getSubject());
        return ResponseEntity.ok(categoryFieldService.getAppliedJobs(jwt.getSubject()));
    }

    @GetMapping("/job-applicants/{jobId}")
    public ResponseEntity<?> getApplicants(
            @PathVariable Long jobId,
            @AuthenticationPrincipal Jwt jwt) {

        log.debug("Fetching applicants :: caller={} jobId={}", jwt.getSubject(), jobId);

        return ResponseEntity.ok(categoryFieldService.getApplicants(jobId, jwt.getSubject()));
    }

    @PutMapping("/job/activate/{jobId}")
    public ResponseEntity<?> activateJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        log.info("Job activation requested :: caller={} jobId={}", callerUserId, jobId);

        categoryFieldService.activateJob(jobId, callerUserId);

        log.info("Job activated successfully :: caller={} jobId={}", callerUserId, jobId);

        return ResponseEntity.ok(Map.of("message", "Job Activated Successfully"));
    }

    @PutMapping("/job/deactivate/{jobId}")
    public ResponseEntity<?> deactivateJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        log.info("Job deactivation requested :: caller={} jobId={}", callerUserId, jobId);

        categoryFieldService.deactivateJob(jobId, callerUserId);

        log.info("Job deactivated successfully :: caller={} jobId={}", callerUserId, jobId);

        return ResponseEntity.ok(Map.of("message", "Job Deactivated Successfully"));
    }

    @PutMapping("/profile/status")
    public ResponseEntity<?> updateProfileStatus(
            @Valid @RequestBody ProfileStatusDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        log.info("Received profile status update request :: caller={}, role={}, active={}",
                callerUserId, dto.getRole(), dto.getActive());

//        verifyCallerHasRole(jwt, dto.getRole());

        categoryFieldService.updateProfileStatus(callerUserId, dto);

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

        Map<String, Object> profile = categoryFieldService.getCandidateProfile(profileId, recruiterUserId);

        log.debug("Candidate profile resolved :: recruiter={} profileId={}", recruiterUserId, profileId);

        return ResponseEntity.ok(profile);
    }

    @GetMapping("/selected-category/{userId}")
    public ResponseEntity<?> getSelectedCategory(
            @PathVariable String userId) {

        log.debug("Fetching selected category :: userId={}", userId);

        return ResponseEntity.ok(
                categoryFieldService.getSelectedCategory(userId)
        );
    }

    @PostMapping("/apply-job")
    public ResponseEntity<?> applyJob(
            @Valid
            @RequestBody ApplyJobDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        log.info("Apply-job requested :: caller={} jobId={}", callerUserId, dto.getJobId());

        String result = categoryFieldService.applyJob(dto.getJobId(), callerUserId);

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
    public ResponseEntity<?> getCompanies() {

        log.debug("Fetching companies");

        return ResponseEntity.ok(
                categoryFieldService.getCompanies()
        );
    }

    @GetMapping("/notice-periods")
    public ResponseEntity<?> getNoticePeriods() {

        log.debug("Fetching notice periods");

        return ResponseEntity.ok(
                categoryFieldService.getNoticePeriods()
        );
    }

    @GetMapping("/license-types")
    public ResponseEntity<?> getLicenseTypes() {

        log.debug("Fetching license types");

        return ResponseEntity.ok(
                categoryFieldService.getLicenseTypes()
        );
    }

    @GetMapping("/vehicle-types")
    public ResponseEntity<?> getVehicleTypes() {

        log.debug("Fetching vehicle types");

        return ResponseEntity.ok(
                categoryFieldService.getVehicleTypes()
        );
    }

    @GetMapping("/medical-qualifications")
    public ResponseEntity<?> getMedicalQualifications() {

        log.debug("Fetching medical qualifications");

        return ResponseEntity.ok(
                categoryFieldService.getMedicalQualifications()

        );
    }

    @GetMapping("/medical-specializations")
    public ResponseEntity<?> getMedicalSpecializations() {

        log.debug("Fetching medical specializations");

        return ResponseEntity.ok(
                categoryFieldService.getMedicalSecialization()

        );
    }

    @GetMapping("/all-jobs")
    public ResponseEntity<?> getAllJobs(

            @RequestParam(required = false)
            String searchText,

            @RequestParam(required = false)
            List<String> locations,

            @RequestParam(required = false)
            String employmentType,

            @RequestParam(required = false)
            List<String> skills,

            @RequestParam(required = false)
            String experienceRange,

            @RequestParam(required = false)
            String postedDate,

            @RequestParam(required = false)
            String salaryRange,

            @RequestParam(required = false)
            String workMode,

            @RequestParam(required = false)
            Long categoryId,

            @RequestParam(required = false)
            String userId,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size) {

        log.info("All-jobs search requested :: searchText={} categoryId={} userId={} page={} size={}",
                searchText, categoryId, userId, page, size);

        List<JobSearchResponseDTO> result = categoryFieldService.getAllJobs(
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

        log.info("Save-job (bookmark) requested :: userId={} jobId={}", dto.getUserId(), dto.getJobId());

        String result = categoryFieldService.saveJob(dto);

        log.info("Save-job (bookmark) result :: userId={} jobId={} result={}",
                dto.getUserId(), dto.getJobId(), result);

        return ResponseEntity.ok(result);

    }

    @GetMapping("/saved-jobs")
    public ResponseEntity<?> getSavedJobs(@AuthenticationPrincipal Jwt jwt) {
        log.debug("Fetching saved jobs :: caller={}", jwt.getSubject());
        return ResponseEntity.ok(categoryFieldService.getSavedJobs(jwt.getSubject()));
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
        response.put("message", categoryFieldService.unlockContact(callerUserId, dto.getCandidateUserId()));

        log.info("UnlockContact completed :: caller={} candidate={} result={}",
                callerUserId, dto.getCandidateUserId(), response.get("message"));

        return ResponseEntity.ok(response);
    }

    @GetMapping("/contact-unlocked")
    public ResponseEntity<?> isContactUnlocked(
            @RequestParam String candidateUserId,
            @AuthenticationPrincipal Jwt jwt) {

        log.debug("Checking contact-unlocked status :: caller={} candidate={}", jwt.getSubject(), candidateUserId);

        return ResponseEntity.ok(
                categoryFieldService.isContactUnlocked(jwt.getSubject(), candidateUserId)
        );
    }

    @GetMapping("/machine-expertise")
    public ResponseEntity<?> getMachineExpertise() {

        log.debug("Fetching machine expertise list");

        return ResponseEntity.ok(
                categoryFieldService.getMachineExpertise()
        );
    }

    @GetMapping("/quality-standards")
    public ResponseEntity<?> getQualityStandards() {

        log.debug("Fetching quality standards list");

        return ResponseEntity.ok(
                categoryFieldService.getQualityStandards()
        );
    }

    @GetMapping("/safety-certifications")
    public ResponseEntity<?> getSafetyCertifications() {

        log.debug("Fetching safety certifications list");

        return ResponseEntity.ok(
                categoryFieldService.getSafetyCertifications()
        );
    }


    @GetMapping("/production-line-types")
    public ResponseEntity<?> getProductionLineTypes() {

        log.debug("Fetching production line types");

        return ResponseEntity.ok(
                categoryFieldService.getProductionLineTypes()
        );
    }

    @GetMapping("/sales-domain-expertise")
    public ResponseEntity<?> getSalesDomainExpertise() {

        log.debug("Fetching sales domain expertise");

        return ResponseEntity.ok(
                categoryFieldService
                        .getSalesDomainExpertise()
        );
    }

    @GetMapping("/marketing-tools")
    public ResponseEntity<?> getMarketingTools() {

        log.debug("Fetching marketing tools");

        return ResponseEntity.ok(
                categoryFieldService
                        .getMarketingTools()
        );
    }

    @GetMapping("/preferred-sales-types")
    public ResponseEntity<?> getPreferredSalesTypes() {

        log.debug("Fetching preferred sales types");

        return ResponseEntity.ok(
                categoryFieldService
                        .getPreferredSalesTypes()
        );
    }

    @GetMapping("/finance-domain-expertise")
    public ResponseEntity<?> getFinanceDomainExpertise() {
        log.debug("Fetching finance domain expertise");
        return ResponseEntity.ok(categoryFieldService.getFinanceDomainExpertise());
    }


    @GetMapping("/finance-certifications")
    public ResponseEntity<?> getFinanceCertifications() {
        log.debug("Fetching finance certifications");
        return ResponseEntity.ok(categoryFieldService.getFinanceCertifications());
    }


    @GetMapping("/finance-software")
    public ResponseEntity<?> getFinanceSoftware() {
        log.debug("Fetching finance software list");
        return ResponseEntity.ok(categoryFieldService.getFinanceSoftware());
    }

    @GetMapping("/competitive-exams")
    public ResponseEntity<?> getCompetitiveExams() {
        log.debug("Fetching competitive exams");
        return ResponseEntity.ok(categoryFieldService.getCompetitiveExams());
    }

    @GetMapping("/government-job-categories")
    public ResponseEntity<?> getGovernmentJobCategories() {
        log.debug("Fetching government job categories");
        return ResponseEntity.ok(categoryFieldService.getGovernmentJobCategories());
    }

    @GetMapping("/hospitality-domains")
    public ResponseEntity<?> getHospitalityDomains() {
        log.debug("Fetching hospitality domains");
        return ResponseEntity.ok(categoryFieldService.getHospitalityDomain());
    }

    @GetMapping("/hospitality-certifications")
    public ResponseEntity<?> getHospitalityCertifications() {
        log.debug("Fetching hospitality certifications");
        return ResponseEntity.ok(categoryFieldService.getHospitalityCertifications());
    }

    @PostMapping("/master-value")
    public ResponseEntity<?> createMasterValue(
            @RequestBody MasterValueRequest request
    ) {

        log.info("Master value request received :: type={} value={}", request.getType(), request.getValue());

        Map<String, Object> result = categoryFieldService
                .createMasterValue(
                        request
                );

        log.info("Master value resolved :: type={} value={} id={}",
                request.getType(), request.getValue(), result.get("id"));

        return ResponseEntity.ok(result);

    }

    @PostMapping("/shortlist")
    public ResponseEntity<String> shortlistCandidate(
            @RequestBody ShortListRequest request) {

        log.info("Shortlist request received :: recruiter={} candidate={}",
                request.getRecruiterUserId(), request.getCandidateUserId());

        String response = categoryFieldService.shortlistCandidate(
                request.getRecruiterUserId(),
                request.getCandidateUserId()
        );

        log.info("Shortlist request result :: recruiter={} candidate={} result={}",
                request.getRecruiterUserId(), request.getCandidateUserId(), response);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/shortlisted-count")
    public ResponseEntity<Map<String, Long>>
    getShortlistedCount(
            @RequestParam String recruiterUserId) {

        log.debug("Fetching shortlisted count :: recruiter={}", recruiterUserId);

        Long count =
                categoryFieldService
                        .getShortlistedCount(
                                recruiterUserId);

        return ResponseEntity.ok(
                Map.of("count", count)
        );
    }

    @GetMapping("/shortlisted")
    public ResponseEntity<List<ShortlistedCandidateDTO>>
    getShortlistedCandidates(
            @RequestParam String recruiterUserId) {

        log.debug("Fetching shortlisted candidates :: recruiter={}", recruiterUserId);

        return ResponseEntity.ok(
                categoryFieldService
                        .getShortlistedCandidates(
                                recruiterUserId)
        );
    }

    @DeleteMapping("/remove-shortlist")
    public ResponseEntity<String>
    removeShortlist(
            @RequestBody ShortListRequest request) {

        log.info("Remove-shortlist requested :: recruiter={} candidate={}",
                request.getRecruiterUserId(), request.getCandidateUserId());

        String response = categoryFieldService.removeShortlist(
                request.getRecruiterUserId(),
                request.getCandidateUserId()
        );

        log.info("Remove-shortlist completed :: recruiter={} candidate={}",
                request.getRecruiterUserId(), request.getCandidateUserId());

        return ResponseEntity.ok(response);
    }

}