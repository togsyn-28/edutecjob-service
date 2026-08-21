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

    private static final Logger log= LoggerFactory.getLogger(CategoryFieldController.class);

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

        return ResponseEntity.ok(
                categoryFieldService.getCategoryFields(skillId)
        );
    }

    @PostMapping("/dynamic-data")
    public ResponseEntity<?> saveDynamicData(
            @RequestBody JobSeekerDynamicDataDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        categoryFieldService.saveDynamicData(dto, jwt.getSubject());

        return ResponseEntity.ok(
                Map.of("success", true, "message", "Dynamic data saved successfully")
        );
    }
    @GetMapping("/dynamic-data/{userId}/{skillId}")
    public ResponseEntity<?> getDynamicData(
            @PathVariable String userId,
            @PathVariable Long skillId) {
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

        Long jobId = categoryFieldService.saveJob(dto, jwt.getSubject());

        return ResponseEntity.ok(Map.of("jobId", jobId));
    }


    @PostMapping("/job-dynamic-data")
    public ResponseEntity<?> saveJobDynamicData(
            @RequestBody
            JobDynamicRequirementDTO dto) {

        categoryFieldService.saveJobDynamicRequirements(dto);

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

        return ResponseEntity.ok(
                categoryFieldService
                        .getJobDynamicRequirementsDisplay(jobId)
        );

    }

    @GetMapping("/job-dynamic-data/{jobId}")
    public ResponseEntity<?> getJobDynamicData(
            @PathVariable Long jobId) {

        return ResponseEntity.ok(
                categoryFieldService
                        .getJobDynamicRequirements(
                                jobId
                        )
        );
    }

    @GetMapping("/recruiter-jobs")
    public ResponseEntity<?> getJobs(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(categoryFieldService.getJobs(jwt.getSubject()));
    }

    @GetMapping("/job/{jobId}")
    public ResponseEntity<?> getJob(
            @PathVariable Long jobId) {

        return ResponseEntity.ok(
                categoryFieldService.getJob(jobId)
        );
    }

    @GetMapping("/job-count")
    public ResponseEntity<?> getJobCount(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(Map.of("count", categoryFieldService.getJobCount(jwt.getSubject())));
    }
    @GetMapping("/applicants-count")
    public ResponseEntity<?> getApplicantsCount(@AuthenticationPrincipal Jwt jwt) {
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

        return ResponseEntity.ok(
                categoryFieldService.getMatchingCandidates(
                        callerUserId, jobId, skills, locations, experienceRange,
                        profileUpdated, noticePeriodId, page, size)
        );
    }

    @GetMapping("/applied-jobs")
    public ResponseEntity<?> getAppliedJobs(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(categoryFieldService.getAppliedJobs(jwt.getSubject()));
    }
    @GetMapping("/job-applicants/{jobId}")
    public ResponseEntity<?> getApplicants(
            @PathVariable Long jobId,
            @AuthenticationPrincipal Jwt jwt) {

        return ResponseEntity.ok(categoryFieldService.getApplicants(jobId, jwt.getSubject()));
    }

    @PutMapping("/job/activate/{jobId}")
    public ResponseEntity<?> activateJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal Jwt jwt) {

        categoryFieldService.activateJob(jobId, jwt.getSubject());
        return ResponseEntity.ok(Map.of("message", "Job Activated Successfully"));
    }

    @PutMapping("/job/deactivate/{jobId}")
    public ResponseEntity<?> deactivateJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal Jwt jwt) {

        categoryFieldService.deactivateJob(jobId, jwt.getSubject());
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

        return ResponseEntity.ok(
                categoryFieldService.getCandidateProfile(profileId, recruiterUserId)
        );
    }

    @GetMapping("/selected-category/{userId}")
    public ResponseEntity<?> getSelectedCategory(
            @PathVariable String userId) {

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

        String result = categoryFieldService.applyJob(dto.getJobId(), callerUserId);

        return ResponseEntity.ok(result);
    }

    @GetMapping("/teaching-levels")
    public ResponseEntity<?> getTeachingLevels() {

        return ResponseEntity.ok(
                teachingLevelRepository.findAll()
        );
    }

    @GetMapping("/companies")
    public ResponseEntity<?> getCompanies() {

        return ResponseEntity.ok(
                categoryFieldService.getCompanies()
        );
    }

    @GetMapping("/notice-periods")
    public ResponseEntity<?> getNoticePeriods() {

        return ResponseEntity.ok(
                categoryFieldService.getNoticePeriods()
        );
    }

    @GetMapping("/license-types")
    public ResponseEntity<?> getLicenseTypes() {

        return ResponseEntity.ok(
                categoryFieldService.getLicenseTypes()
        );
    }

    @GetMapping("/vehicle-types")
    public ResponseEntity<?> getVehicleTypes() {

        return ResponseEntity.ok(
                categoryFieldService.getVehicleTypes()
        );
    }

    @GetMapping("/medical-qualifications")
    public ResponseEntity<?> getMedicalQualifications(){
        return ResponseEntity.ok(
                categoryFieldService.getMedicalQualifications()

        );
    }

    @GetMapping("/medical-specializations")
    public ResponseEntity<?> getMedicalSpecializations(){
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

        return ResponseEntity.ok(
                categoryFieldService.getAllJobs(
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
                )
        );
    }

    @PostMapping("/save-job")
    public ResponseEntity<?> saveJob(
            @Valid
            @RequestBody SaveJobDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        return ResponseEntity.ok(
                categoryFieldService.saveJob(dto)
        );

    }

    @GetMapping("/saved-jobs")
    public ResponseEntity<?> getSavedJobs(@AuthenticationPrincipal Jwt jwt) {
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
        return ResponseEntity.ok(response);
    }

    @GetMapping("/contact-unlocked")
    public ResponseEntity<?> isContactUnlocked(
            @RequestParam String candidateUserId,
            @AuthenticationPrincipal Jwt jwt) {

        return ResponseEntity.ok(
                categoryFieldService.isContactUnlocked(jwt.getSubject(), candidateUserId)
        );
    }

    @GetMapping("/machine-expertise")
    public ResponseEntity<?> getMachineExpertise() {

        return ResponseEntity.ok(
                categoryFieldService.getMachineExpertise()
        );
    }

    @GetMapping("/quality-standards")
    public ResponseEntity<?> getQualityStandards() {

        return ResponseEntity.ok(
                categoryFieldService.getQualityStandards()
        );
    }

    @GetMapping("/safety-certifications")
    public ResponseEntity<?> getSafetyCertifications() {

        return ResponseEntity.ok(
                categoryFieldService.getSafetyCertifications()
        );
    }


    @GetMapping("/production-line-types")
    public ResponseEntity<?> getProductionLineTypes() {

        return ResponseEntity.ok(
                categoryFieldService.getProductionLineTypes()
        );
    }

    @GetMapping("/sales-domain-expertise")
    public ResponseEntity<?> getSalesDomainExpertise() {

        return ResponseEntity.ok(
                categoryFieldService
                        .getSalesDomainExpertise()
        );
    }

    @GetMapping("/marketing-tools")
    public ResponseEntity<?> getMarketingTools() {

        return ResponseEntity.ok(
                categoryFieldService
                        .getMarketingTools()
        );
    }

    @GetMapping("/preferred-sales-types")
    public ResponseEntity<?> getPreferredSalesTypes() {

        return ResponseEntity.ok(
                categoryFieldService
                        .getPreferredSalesTypes()
        );
    }

    @GetMapping("/finance-domain-expertise")
    public ResponseEntity<?> getFinanceDomainExpertise() {
        return ResponseEntity.ok(categoryFieldService.getFinanceDomainExpertise());
    }


    @GetMapping("/finance-certifications")
    public ResponseEntity<?> getFinanceCertifications() {
        return ResponseEntity.ok(categoryFieldService.getFinanceCertifications());
    }


    @GetMapping("/finance-software")
    public ResponseEntity<?> getFinanceSoftware() {
        return ResponseEntity.ok(categoryFieldService.getFinanceSoftware());
    }

    @GetMapping("/competitive-exams")
    public ResponseEntity<?> getCompetitiveExams() {
        return ResponseEntity.ok(categoryFieldService.getCompetitiveExams());
    }

    @GetMapping("/government-job-categories")
    public ResponseEntity<?> getGovernmentJobCategories() {
       return ResponseEntity.ok(categoryFieldService.getGovernmentJobCategories());
    }

    @GetMapping("/hospitality-domains")
    public ResponseEntity<?> getHospitalityDomains() {
        return ResponseEntity.ok(categoryFieldService.getHospitalityDomain());
    }
    @GetMapping("/hospitality-certifications")
    public ResponseEntity<?> getHospitalityCertifications() {
        return ResponseEntity.ok(categoryFieldService.getHospitalityCertifications());
    }

    @PostMapping("/master-value")
    public ResponseEntity<?> createMasterValue(
            @RequestBody MasterValueRequest request
    ) {

        return ResponseEntity.ok(
                categoryFieldService
                        .createMasterValue(
                                request
                        )
        );

    }
    @PostMapping("/shortlist")
    public ResponseEntity<String> shortlistCandidate(
            @RequestBody ShortListRequest request) {

        String response = categoryFieldService.shortlistCandidate(
                request.getRecruiterUserId(),
                request.getCandidateUserId()
        );

        return ResponseEntity.ok(response);
    }
    @GetMapping("/shortlisted-count")
    public ResponseEntity<Map<String, Long>>
    getShortlistedCount(
            @RequestParam String recruiterUserId) {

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

        return ResponseEntity.ok(
                categoryFieldService.removeShortlist(
                        request.getRecruiterUserId(),
                        request.getCandidateUserId()
                )
        );
    }






}