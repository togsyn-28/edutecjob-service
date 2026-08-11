package com.togsyn.tech.controller;

import com.togsyn.tech.dto.JobSeekerProfileDTO;
import com.togsyn.tech.dto.NotificationDTO;
import com.togsyn.tech.dto.UserDetailsDTO;
import com.togsyn.tech.dto.UserRoleRequest;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.Skill;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.JobSeekerProfileRepository;
import com.togsyn.tech.service.S3Service;
import com.togsyn.tech.service.UserService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    private final UserService userService;
    private final S3Service s3Service;
    private final JobSeekerProfileRepository jobSeekerProfileRepository;

    private static final Logger logger =
            LoggerFactory.getLogger(UserController.class);

    public UserController(
            UserService userService,
            S3Service s3Service,
            JobSeekerProfileRepository jobSeekerProfileRepository) {

        this.userService = userService;
        this.s3Service = s3Service;
        this.jobSeekerProfileRepository = jobSeekerProfileRepository;
    }

    /**
     * SAVE USER PROFILE
     */
    @PostMapping("/more-info")
    public ResponseEntity<Map<String, Object>> saveUserProfile(
            @RequestBody UserDetailsDTO dto) {

        userService.saveUserProfile(dto);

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
                userService.getUserByUserId(userId)
        );
    }

    /**
     * GET ALL SKILLS
     */
    @GetMapping("/skills")
    public ResponseEntity<List<Skill>> getAllSkills() {

        return ResponseEntity.ok(
                userService.getAllSkills()
        );
    }

    /**
     * GET ALL ROLES
     */
    @GetMapping("/roles")
    public ResponseEntity<List<Role>> getAllRoles() {

        return ResponseEntity.ok(
                userService.getAllRoles()
        );
    }

    /**
     * ASSIGN ROLES
     */
    @PostMapping("/assign-roles")
    public ResponseEntity<?> assignRoles(
            @RequestBody UserRoleRequest request) {

        userService.updateUserRoles(
                request.getUserId(),
                request.getRoles()
        );

        return ResponseEntity.ok(
                "Roles updated successfully"
        );
    }



    /**
     * VIEW PROFILE
     */
    @GetMapping("/{viewerUserId}/view/{targetUserId}")
    public ResponseEntity<UserDetailsDTO> viewUserProfile(
            @PathVariable String viewerUserId,
            @PathVariable String targetUserId) {

        return ResponseEntity.ok(
                userService.viewUserProfile(
                        viewerUserId,
                        targetUserId
                )
        );
    }

    /**
     * VIEWS MADE
     */
    @GetMapping("/{viewerUserId}/views-made")
    public ResponseEntity<Map<String, Long>> getViewsMade(
            @PathVariable String viewerUserId) {

        return ResponseEntity.ok(
                Map.of(
                        "viewsMade",
                        userService.getViewsMade(viewerUserId)
                )
        );
    }

    /**
     * NOTIFICATIONS
     */
    @GetMapping("/notifications/{receiverUserId}")
    public ResponseEntity<List<NotificationDTO>> getNotifications(
            @PathVariable String receiverUserId) {

        return ResponseEntity.ok(
                userService.getNotifications(receiverUserId)
        );
    }

    /**
     * CONSUME NOTIFICATION
     */
    @PutMapping("/notifications/{notificationId}/consume")
    public ResponseEntity<Map<String, Object>> consumeNotification(
            @PathVariable Long notificationId) {

        userService.consumeNotification(notificationId);

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message",
                        "Notification consumed successfully"
                )
        );
    }

    /**
     * CREATED DATE FILTER VALUES
     */
    @GetMapping("/created-on-filters")
    public ResponseEntity<List<Map<String, String>>> getCreatedOnFilters() {

        return ResponseEntity.ok(
                List.of(
                        Map.of("code", "TODAY", "name", "Today"),
                        Map.of("code", "YESTERDAY", "name", "Yesterday"),
                        Map.of("code", "LAST_7_DAYS", "name", "Past Week"),
                        Map.of("code", "LAST_30_DAYS", "name", "Past Month"),
                        Map.of("code", "LAST_3_MONTHS", "name", "Past 3 Months"),
                        Map.of("code", "LAST_6_MONTHS", "name", "Past 6 Months"),
                        Map.of("code", "LAST_1_YEAR", "name", "Past Year"),
                        Map.of("code", "CUSTOM", "name", "Custom Range")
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
            Pageable pageable) {

        return ResponseEntity.ok(
                userService.getOppositeUsers(
                        role,
                        pageable,
                        filters
                )
        );

    }

    /**
     * SAVE JOB SEEKER PROFILE
     */
    @PostMapping(
            value = "/job-seeker-profile"
    )
    public ResponseEntity<?> saveJobSeekerProfile(
            @RequestPart("profile") JobSeekerProfileDTO dto)
             {

        try {

            logger.info(
                    "Saving Job Seeker Profile for User : {}",
                    dto.getUserId()
            );



            userService.saveJobSeekerProfile(dto);

            return ResponseEntity.ok(
                    Map.of(
                            "success", true,
                            "message", "Profile Saved Successfully",
                            "resumeS3Key", "resumeKey"
                    )
            );

        } catch (Exception e) {

            logger.error(
                    "Error saving profile for user {}",
                    dto.getUserId(),
                    e
            );

            return ResponseEntity.internalServerError()
                    .body(
                            Map.of(
                                    "success", false,
                                    "message", e.getMessage()
                            )
                    );
        }
    }

    /**
     * GET JOB SEEKER PROFILE
     */
    @GetMapping("/job-seeker-profile/{userId}")
    public ResponseEntity<?> getJobSeekerProfile(
            @PathVariable String userId) {

        return ResponseEntity.ok(
                userService.getJobSeekerProfile(userId)
        );
    }

    /**
     * UPLOAD RESUME ONLY
     */

    @PostMapping("/upload-resume")
    public ResponseEntity<String> uploadResume(
            @RequestParam("file") MultipartFile file,
            @RequestParam("userId") String userId) throws IOException {

        String s3Key = s3Service.uploadResume(file, userId);

        return ResponseEntity.ok(s3Key);
    }

    @GetMapping("/resume/{userId}")
    public ResponseEntity<String> getResume(
            @PathVariable String userId) {

        JobSeekerProfile profile =
                jobSeekerProfileRepository
                        .findByUserDetailsUserId(userId)
                        .orElseThrow();

        String url = s3Service.generatePresignedUrl(
                profile.getResumeS3Key());

        return ResponseEntity.ok(url);
    }
    @GetMapping("/cities/search")
    public ResponseEntity<?> searchCities(
            @RequestParam String keyword) {

        return ResponseEntity.ok(
                userService.searchCities(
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

        userService.deleteAccount(userId);

        logger.info("Account deleted successfully :: userId={}", userId);

        return ResponseEntity.ok(Map.of("message", "Account Deleted Successfully"));
    }

}