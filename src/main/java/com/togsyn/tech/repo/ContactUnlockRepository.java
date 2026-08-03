package com.togsyn.tech.repo;

import com.togsyn.tech.entity.ContactUnlock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactUnlockRepository extends JpaRepository<ContactUnlock, Long> {
    boolean existsByUnlockedBy_UserIdAndTargetUser_UserId(
            String recruiterUserId,
            String candidateUserId
    );
}
