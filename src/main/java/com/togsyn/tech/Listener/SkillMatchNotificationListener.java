package com.togsyn.tech.Listener;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserNotification;
import com.togsyn.tech.event.ProfileSkillsUpdatedEvent;
import com.togsyn.tech.repo.NotificationRepository;
import com.togsyn.tech.repo.StudentProfileInterestRepository;
import com.togsyn.tech.repo.TeacherProfileSkillRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.utility.Constants;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SkillMatchNotificationListener {
    private static final Logger logger = LoggerFactory.getLogger(SkillMatchNotificationListener.class);
    private final UserDetailsRepository userDetailsRepository;
    private final TeacherProfileSkillRepository teacherProfileSkillRepository;
    private final StudentProfileInterestRepository studentProfileInterestRepository;
    private final NotificationRepository userNotificationRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)

    public void onProfileSkillsUpdated(ProfileSkillsUpdatedEvent event) {

        if (event.getSubSkillIds() == null || event.getSubSkillIds().isEmpty()) {
            logger.info("No skills to match for userId:{}, skipping notification generation", event.getUserId());
            return;
        }

        UserDetails savedUser = userDetailsRepository.findByUserId(event.getUserId());
        if (savedUser == null) {
            logger.warn("Saved user not found post-commit :: userId={}", event.getUserId());
            return;
        }

        List<UserDetails> matchingUsers;

        if (Constants.ROLE_TEACHER.equalsIgnoreCase(event.getRole())) {
            matchingUsers = studentProfileInterestRepository.findDistinctUsersBySubSkillIdIn(event.getSubSkillIds());
        } else if (Constants.ROLE_STUDENT.equalsIgnoreCase(event.getRole())) {
            matchingUsers = teacherProfileSkillRepository.findDistinctUsersBySubSkillIdIn(event.getSubSkillIds());
        } else {
            return;
        }

        for (UserDetails existingUser : matchingUsers) {

            if (existingUser.getId().equals(savedUser.getId())) {
                continue;
            }

            boolean alreadyNotified = userNotificationRepository
                    .existsByReceiverAndTargetUserAndFlag(existingUser, savedUser, Constants.NOTIFICATION_FLAG_UNREAD);

            if (alreadyNotified) {
                continue;
            }

            UserNotification notification = new UserNotification();
            notification.setReceiver(existingUser);
            notification.setTargetUser(savedUser);
            notification.setFlag(Constants.NOTIFICATION_FLAG_UNREAD);
            // message stays null on purpose — frontend's !notification.message
            // branch renders the "matching your skill" text using targetUser's role
            userNotificationRepository.save(notification);

            logger.info("Skill-match notification created :: receiver={} targetUser={}",
                    existingUser.getUserId(), savedUser.getUserId());
        }
    }
}
