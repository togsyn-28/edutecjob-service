package com.togsyn.tech.service;

import com.togsyn.tech.dto.NotificationDTO;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserNotification;
import com.togsyn.tech.exception.NotificationNotFoundException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.NotificationRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.utility.Constants;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(UserNotificationService.class);
    private final UserDetailsRepository userDetailsRepository;
    private final NotificationRepository userNotificationRepository;

    public List<NotificationDTO> getNotifications(String receiverUserId) {
        logger.info("Fetching notifications for receiver:{}", receiverUserId);
        List<UserNotification> notifications = userNotificationRepository.findByReceiver_UserIdAndFlag(receiverUserId, Constants.NOTIFICATION_FLAG_UNREAD);
        if (notifications.isEmpty()) {
            logger.info("No notifications found for receiver:{}", receiverUserId);
            return List.of();
        }
        List<NotificationDTO> result = new ArrayList<>();
        for (UserNotification notification : notifications) {
            NotificationDTO dto = new NotificationDTO();
            dto.setNotificationId(notification.getId());
            dto.setMessage(notification.getMessage());
            dto.setFlag(notification.getFlag());
            if (notification.getTargetUser() != null) {
                UserDetails targetUser = notification.getTargetUser();
                dto.setTargetUserId(targetUser.getUserId());
                dto.setProfilePhoto(targetUser.getProfilePhoto());
                dto.setRole(targetUser.getUserRoles().stream().map(userRole -> userRole.getRole().getRoleName()).toList());
            }
            result.add(dto);
        }
        logger.info("Notifications fetched successfully. Count:{} receiver:{}", result.size(), receiverUserId);
        return result;
    }

    @Transactional
    public void consumeNotification(String callerUserId, Long notificationId) {
        UserNotification notification = userNotificationRepository.findById(notificationId).orElseThrow(() -> {
            logger.warn("Notification not found. notificationId:{}", notificationId);
            return new NotificationNotFoundException("Notification not found");
        });
        String ownerUserId = notification.getReceiver() != null ? notification.getReceiver().getUserId() : null;
        if (ownerUserId == null || !ownerUserId.equals(callerUserId)) {
            logger.warn("Blocked IDOR attempt on notification consume :: caller={} tried to consume " + "notificationId={} owned by={}", callerUserId, notificationId, ownerUserId);
            throw new UnauthorizedAccessException("Caller does not match requested resource owner");
        }
        notification.setFlag(Constants.NOTIFICATION_FLAG_READ);
        userNotificationRepository.save(notification);
        logger.info("Notification consumed :: notificationId={}, userId={}", notificationId, callerUserId);
    }

    private void generateNotifications(UserDetails newUser) {
        logger.info("Generating notifications for userId:{}", newUser.getUserId());

        if (newUser.getUserRoles() == null || newUser.getUserRoles().isEmpty()) {
            logger.info("No roles found for userId:{}", newUser.getUserId());
            return;
        }

        // Compare by role.roleCode (stable, e.g. "role_teacher"), not
        // role.roleName (a display label like "Trainer"/"Trainee" that's
        // free to change and is case-sensitive-compared elsewhere) -- see
        // UserQueryService.getOppositeUsers for the identical bug this
        // already caused in the live matchmaking search.
        List<String> newUserRoles = newUser.getUserRoles().stream()
                .map(userRole -> userRole.getRole().getRoleCode()).toList();

        List<UserDetails> allUsers = userDetailsRepository.findAll();

        for (UserDetails existingUser : allUsers) {
            if (existingUser.getId().equals(newUser.getId())) {
                continue;
            }
            if (existingUser.getUserRoles() == null || existingUser.getUserRoles().isEmpty()) {
                continue;
            }

            List<String> existingRoles = existingUser.getUserRoles().stream()
                    .map(userRole -> userRole.getRole().getRoleCode()).toList();

            boolean shouldNotify = false;

            if (newUserRoles.contains(Constants.ROLE_CODE_TEACHER) && existingRoles.contains(Constants.ROLE_CODE_STUDENT)) {
                shouldNotify = true;
            }
            if (newUserRoles.contains(Constants.ROLE_CODE_STUDENT) && existingRoles.contains(Constants.ROLE_CODE_TEACHER)) {
                shouldNotify = true;
            }
            if (newUserRoles.contains(Constants.ROLE_CODE_JOB_SEEKER) && existingRoles.contains(Constants.ROLE_CODE_RECRUITER)) {
                shouldNotify = true;
            }
            if (newUserRoles.contains(Constants.ROLE_CODE_RECRUITER) && existingRoles.contains(Constants.ROLE_CODE_JOB_SEEKER)) {
                shouldNotify = true;
            }

            if (!shouldNotify) {
                continue;
            }

            UserNotification notification = new UserNotification();
            notification.setReceiver(existingUser);
            notification.setTargetUser(newUser);
            notification.setFlag(Constants.NOTIFICATION_FLAG_UNREAD);
            notification.setMessage(buildNotificationMessage(newUserRoles));

            userNotificationRepository.save(notification);
            logger.info("Notification generated for receiver:{}", existingUser.getUserId());
        }
    }

    private String buildNotificationMessage(List<String> roleCodes) {
        if (roleCodes.contains(Constants.ROLE_CODE_TEACHER)) {
            return "A new trainer profile matching your interests has been created.";
        }
        if (roleCodes.contains(Constants.ROLE_CODE_STUDENT)) {
            return "A new trainee profile matching your expertise has been created.";
        }
        if (roleCodes.contains(Constants.ROLE_CODE_JOB_SEEKER)) {
            return "A new job seeker profile has been added.";
        }
        if (roleCodes.contains(Constants.ROLE_CODE_RECRUITER)) {
            return "A new recruiter profile has been added.";
        }
        return "A new profile has been added.";
    }
}
