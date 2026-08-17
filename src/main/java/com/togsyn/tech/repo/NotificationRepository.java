package com.togsyn.tech.repo;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<UserNotification, Long> {

    List<UserNotification> findByReceiver_UserIdAndFlag(String receiverId, String flag);

    // repo/UserNotificationRepository.java — add for contact-unlock fix
    boolean existsByReceiverAndFlagAndMessageContaining(UserDetails receiver, String flag, String messageFragment);
    boolean existsByReceiverAndTargetUserAndFlag(UserDetails receiver, UserDetails targetUser, String flag);


}