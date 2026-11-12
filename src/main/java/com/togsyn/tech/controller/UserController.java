package com.togsyn.tech.controller;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.Skill;
import com.togsyn.tech.exception.InvalidRequestException;
import com.togsyn.tech.exception.ProfileNotFoundException;
import com.togsyn.tech.exception.RateLimitExceededException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.ContactUnlockRepository;
import com.togsyn.tech.repo.JobSeekerProfileRepository;
import com.togsyn.tech.service.ProfileViewService;
import com.togsyn.tech.service.RateLimitService;
import com.togsyn.tech.service.S3Service;
import com.togsyn.tech.service.UserNotificationService;
import com.togsyn.tech.service.UserProfileService;
import com.togsyn.tech.service.UserQueryService;
import com.togsyn.tech.service.UserRoleService;
import com.togsyn.tech.utility.Constants;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserProfileService userProfileService;
    private final UserQueryService userQueryService;
    private final ProfileViewService profileViewService;
    private final UserNotificationService userNotificationService;
    private final UserRoleService userRoleService;
    private final S3Service s3Service;
    private final JobSeekerProfileRepository jobSeekerProfileRepository;
    private final RateLimitService rateLimitService;
    private final ContactUnlockRepository contactUnlockRepository;

    private static final Logger logger =
            LoggerFactory.getLogger(UserController.class);

    public UserController(
            UserProfileService userProfileService,
            UserQueryService userQueryService,
            ProfileViewService profileViewService,
            UserNotificationService userNotificationService,
            UserRoleService userRoleService,
            S3Service s3Service,
            JobSeekerProfileRepository jobSeekerProfileRepository,
            RateLimitService rateLimitService,
            ContactUnlockRepository contactUnlockRepository) {

        this.userProfileService = userProfileService;
        this.userQueryService = userQueryService;
        this.profileViewService = profileViewService;
        this.userNotificationService = userNotificationService;
        this.userRoleService = userRoleService;
        this.s3Service = s3Service;
        this.jobSeekerProfileRepository = jobSeekerProfileRepository;
        this.rateLimitService = rateLimitService;
        this.contactUnlockRepository = contactUnlockRepository;
    }

    /**
     * SAVE USER PROFILE
     */
    /**
     * SAVE USER PROFILE
     */
    @PostMapping("/more-info")
    public ResponseEntity<Map<String, Object>> saveUserProfile(
            @Valid @RequestBody UserDetailsDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        // Fixes VULN-STU-001/003: backend previously trusted the client-supplied
        // userId in the body instead of the authenticated principal, allowing
        // any user to overwrite any other user's profile.
        if (callerUserId == null || !callerUserId.equals(dto.getUserId())) {
            logger.warn("Blocked IDOR attempt on profile save :: caller={} tried to save target={}",
                    callerUserId, dto.getUserId());
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }

        logger.info("SaveUserProfile :: caller={} saving own profile", callerUserId);

        userProfileService.saveUserProfile(dto);

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "Profile saved successfully"
                )
        );
    }

    /**
     * GET USER PROFILE
     */
    @GetMapping("/{userId}")
    public ResponseEntity<UserDetailsDTO> getUserByUserId(
            @PathVariable String userId,
            @AuthenticationPrincipal Jwt jwt) {
        String callerUserId = jwt.getSubject();
        if (!callerUserId.equals(userId)){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not Authorized to view this profile");
        }

        return ResponseEntity.ok(
                userQueryService.getUserByUserId(userId)
        );
    }

    /**
     * GET ALL SKILLS
     */
    @GetMapping("/skills")
    public ResponseEntity<List<Skill>> getAllSkills() {

        return ResponseEntity.ok(
                userQueryService.getAllSkills()
        );
    }

    /**
     * GET ALL ROLES
     */
    @GetMapping("/roles")
    public ResponseEntity<List<Role>> getAllRoles() {

        return ResponseEntity.ok(
                userQueryService.getAllRoles()
        );
    }

    /**
     * ASSIGN ROLES
     */
    @PostMapping("/assign-roles")
    public ResponseEntity<?> assignRoles(
            @Valid @RequestBody UserRoleRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        // Fixes VULN-ROLE-001/002/003: same ownership-check pattern already
        // used above for notifications and account deletion in this file.
        if (!callerUserId.equals(request.getUserId())) {
            logger.warn("Blocked IDOR attempt on role assignment :: caller={} tried to change roles for target={}",
                    callerUserId, request.getUserId());
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }

        // Fixes VULN-ROLE-006
        if (!rateLimitService.tryConsumeRoleAssignment(callerUserId)) {
            throw new RateLimitExceededException(
                    "Too many role-assignment attempts. Please wait a few minutes and try again.");
        }

        logger.info("AssignRoles :: caller={} rolesRequested={}", callerUserId, request.getRoles());

        userRoleService.updateUserRoles(
                request.getUserId(),
                request.getRoles()
        );

        return ResponseEntity.ok(
                Map.of("message", "Roles updated successfully")
        );
    }



    /**
     * VIEW PROFILE
     */
    @GetMapping("/{viewerUserId}/view/{targetUserId}")
    public ResponseEntity<ProfileViewResponseDTO> viewUserProfile(
            @PathVariable String viewerUserId,
            @PathVariable String targetUserId,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        if (callerUserId == null || !callerUserId.equals(viewerUserId)) {
            logger.warn("Blocked IDOR attempt on profile view/wallet charge :: caller={} tried to view as viewer={} target={}",
                    callerUserId, viewerUserId, targetUserId);
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }

        logger.info("ViewUserProfile :: caller={} viewing target={}", callerUserId, targetUserId);

        return ResponseEntity.ok(
                profileViewService.viewUserProfile(viewerUserId, targetUserId)
        );
    }
    @GetMapping("/{viewerUserId}/view-cost/{targetUserId}")
    public ResponseEntity<ViewCostResponseDTO> getViewCost(
            @PathVariable String viewerUserId,
            @PathVariable String targetUserId,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        if (callerUserId == null || !callerUserId.equals(viewerUserId)) {
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }
        return ResponseEntity.ok(profileViewService.getViewCost(viewerUserId, targetUserId));
    }

    /**
     * VIEWS MADE
     */
    @GetMapping("/{viewerUserId}/views-made")
    public ResponseEntity<Map<String, Long>> getViewsMade(
            @PathVariable String viewerUserId,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        if (callerUserId == null || !callerUserId.equals(viewerUserId)) {
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }

        return ResponseEntity.ok(
                Map.of(
                        "viewsMade",
                        profileViewService.getViewsMade(viewerUserId)
                )
        );
    }

    /**
     * NOTIFICATIONS
     */
    @GetMapping("/notifications/{receiverUserId}")
    public ResponseEntity<List<NotificationDTO>> getNotifications(
            @PathVariable String receiverUserId,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        logger.info("Received notifications request :: caller={}, target={}", callerUserId, receiverUserId);

        if (!callerUserId.equals(receiverUserId)) {
            logger.warn("Blocked IDOR attempt on notifications :: caller={} tried to read notifications for target={}",
                    callerUserId, receiverUserId);
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }

        return ResponseEntity.ok(userNotificationService.getNotifications(receiverUserId));
    }

    /**
     * CONSUME NOTIFICATION
     */
    @PutMapping("/notifications/{notificationId}/consume")
    public ResponseEntity<?> consumeNotification(
            @PathVariable Long notificationId,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        logger.info("Received notification consume request :: caller={}, notificationId={}",
                callerUserId, notificationId);

        userNotificationService.consumeNotification(callerUserId, notificationId);

        return ResponseEntity.ok(Map.of("message", "Notification marked as read"));
    }

    /**
     * CREATED DATE FILTER VALUES
     */
    @GetMapping("/created-on-filters")
    public ResponseEntity<List<Map<String, String>>> getCreatedOnFilters() {

        return ResponseEntity.ok(
                List.of(
                        Map.of("code", "TODAY", "name", "Today"),
                        Map.of("code", "LAST_7_DAYS", "name", "Last 7 days"),
                        Map.of("code", "LAST_30_DAYS", "name", "Last 30 days")
                )
        );
    }

    /**
     * DASHBOARD
     */
    @GetMapping("/dashboard")
    public ResponseEntity<Page<UserDetailsDTO>> getOppositeUsers(
            @RequestParam String role,
            @RequestParam Map<String, String> filters,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {
        String callerUserId = jwt.getSubject();

        Pageable pageable = PageRequest.of(page, Math.min(size, Constants.MAX_PAGE_SIZE), Sort.by(
                        Sort.Direction.DESC,
                        "updatedDate"
                )
        );

        return ResponseEntity.ok(
                userQueryService.getOppositeUsers(callerUserId, role, pageable, filters
                )
        );
    }

    /**
     * SAVE JOB SEEKER PROFILE
     */
    @PostMapping(value = "/job-seeker-profile")
    public ResponseEntity<?> saveJobSeekerProfile(
            @Valid @RequestPart("profile") JobSeekerProfileDTO dto,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        logger.info("Saving Job Seeker Profile for User : {}", callerUserId);

        userProfileService.saveJobSeekerProfile(dto, callerUserId);

        return ResponseEntity.ok(
                Map.of("success", true, "message", "Profile Saved Successfully")
        );
    }

    /**
     * GET JOB SEEKER PROFILE
     */
    @GetMapping("/job-seeker-profile/{userId}")
    public ResponseEntity<?> getJobSeekerProfile(
            @PathVariable String userId) {

        return ResponseEntity.ok(
                userQueryService.getJobSeekerProfile(userId)
        );
    }

    /**
     * UPLOAD RESUME ONLY
     */

    @PostMapping("/upload-resume")
    public ResponseEntity<String> uploadResume(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) throws IOException {

        String s3Key = s3Service.uploadResume(file, jwt.getSubject());
        return ResponseEntity.ok(s3Key);
    }

    @GetMapping("/resume/{userId}")
    public ResponseEntity<String> getResume(
            @PathVariable String userId,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        if (!callerUserId.equals(userId)) {
            boolean unlocked = contactUnlockRepository
                    .existsByUnlockedBy_UserIdAndTargetUser_UserId(callerUserId, userId);

            if (!unlocked) {
                logger.warn("Blocked resume access :: caller={} target={} — not owner and not unlocked",
                        callerUserId, userId);
                throw new UnauthorizedAccessException("Contact not unlocked for this candidate");
            }
        }

        JobSeekerProfile profile = jobSeekerProfileRepository
                .findByUserDetailsUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("Profile not found for userId: " + userId));

        String url = s3Service.generatePresignedUrl(profile.getResumeS3Key());

        return ResponseEntity.ok(url);
    }
    @DeleteMapping("/resume")
    public ResponseEntity<?> deleteResume(@AuthenticationPrincipal Jwt jwt) {
        userProfileService.deleteResume(jwt.getSubject());
        return ResponseEntity.ok(Map.of("success", true, "message", "Resume deleted successfully"));
    }
    @GetMapping("/cities/search")
    public ResponseEntity<?> searchCities(
            @RequestParam String keyword) {

        return ResponseEntity.ok(
                userQueryService.searchCities(
                        keyword
                )
        );
    }

    @PutMapping("/delete-account/{userId}")
    public ResponseEntity<?> deleteAccount(
            @PathVariable String userId,
            @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();

        logger.info("Received account deletion request :: caller={}, target={}", callerUserId, userId);

        if (!callerUserId.equals(userId)) {
            logger.warn("Blocked IDOR attempt on account deletion :: caller={} tried to delete target={}",
                    callerUserId, userId);
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }

        userProfileService.deleteAccount(userId);

        logger.info("Account deleted successfully :: userId={}", userId);

        return ResponseEntity.ok(Map.of("message", "Account Deleted Successfully"));
    }
    @PostMapping("/upload-photo")
    public ResponseEntity<String> uploadProfilePhoto(
            @RequestParam("file") MultipartFile file,
            @RequestParam("userId") String userId,
            @AuthenticationPrincipal Jwt jwt) throws IOException {

        String callerUserId = jwt.getSubject();
        if (!callerUserId.equals(userId)) {
            logger.warn("Blocked IDOR attempt on photo upload :: caller={} tried to upload for target={}",
                    callerUserId, userId);
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }

        if (file.getSize() > 20 * 1024) {
            throw new InvalidRequestException("Profile photo must be less than 20 KB.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !(contentType.equals("image/jpeg") || contentType.equals("image/png"))) {
            throw new InvalidRequestException("Only JPG and PNG images are allowed.");
        }

        String s3Key = s3Service.uploadProfilePhoto(file, userId);

        logger.info("Profile photo uploaded :: userId={}", userId);

        return ResponseEntity.ok(s3Key);
    }

    @GetMapping("/profile-viewers/{userId}")
    public ResponseEntity<List<ProfileViewerDTO>>
    getProfileViewers(@PathVariable String userId, @AuthenticationPrincipal Jwt jwt) {

        String callerUserId = jwt.getSubject();
        if (callerUserId == null || !callerUserId.equals(userId)) {
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }

        return ResponseEntity.ok(userQueryService
                .getProfileViewers(userId)
        );
    }

}