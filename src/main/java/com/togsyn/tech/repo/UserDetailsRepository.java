package com.togsyn.tech.repo;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.togsyn.tech.entity.UserDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface UserDetailsRepository extends JpaRepository<UserDetails, Long>, JpaSpecificationExecutor<UserDetails> {

    UserDetails findByEmail(String email);

    UserDetails findByUserId(String userId);

    // Grace-period email verification sweep: LOCAL signups that haven't yet
    // been resolved (verified or enforced) and are past the grace cutoff.
    List<UserDetails> findByAuthProviderAndEmailVerificationEnforcedFalseAndCreatedDateBefore(String authProvider, LocalDateTime cutoff);

    // Same role_code lookup pattern as ai-service's UserDetailsRepository.isAspirantRole()/isAdmin()
    // (identical roles/user_role tables, same shared DB) -- gates GD practice attempts in QuizService.
    @Query(value = "SELECT EXISTS (SELECT 1 FROM user_role ur JOIN roles r ON r.role_id = ur.role_id "
            + "WHERE ur.user_id = :userDetailsId AND r.role_code = 'role_aspirant')", nativeQuery = true)
    boolean isAspirantRole(@Param("userDetailsId") Long userDetailsId);

    // Mirrors ai-service's UserDetailsRepository.isAdmin() exactly. Per explicit founder
    // instruction, admin accounts can access and start GD practice the same as aspirants --
    // see QuizService.requireAspirantForGdPractice().
    @Query(value = "SELECT EXISTS (SELECT 1 FROM user_role ur JOIN roles r ON r.role_id = ur.role_id "
            + "WHERE ur.user_id = :userDetailsId AND r.role_code = 'role_admin')", nativeQuery = true)
    boolean isAdmin(@Param("userDetailsId") Long userDetailsId);

    // Admin dashboard stats. Equivalent to github/main's countActiveUsers()
    // (same "exclude soft-deleted" semantics, derived-query instead of native).
    long countByDeletedFalse();

    long countByUpdatedDateAfter(LocalDateTime cutoff);

    // Role-code count for every admin stats card (Trainers/Trainees/Job
    // Seekers/Recruiters/Aspirants/Students K-12) -- matches the same
    // role_code filter the click-through user list uses, so the card's
    // number and what you see after clicking it are always the same
    // population. Excludes soft-deleted accounts, same as countByDeletedFalse()
    // above, so a deactivated-and-deleted user doesn't still count here.
    @Query(value = "SELECT COUNT(DISTINCT ur.user_id) FROM user_role ur "
            + "JOIN roles r ON r.role_id = ur.role_id "
            + "JOIN user_details u ON u.id = ur.user_id "
            + "WHERE r.role_code = :roleCode AND (u.deleted IS NULL OR u.deleted = false)", nativeQuery = true)
    long countByRoleCode(@Param("roleCode") String roleCode);

    // Real activity signal -- see UserDetails.lastSeenAt. Called with two
    // different cutoffs from AdminController.getStats(): start-of-day for
    // "Active Today", now-minus-5-minutes for "Currently Online".
    long countByLastSeenAtAfter(LocalDateTime cutoff);

    // Direct UPDATE (no entity load+save) since LastSeenTrackingFilter calls
    // this on a large fraction of authenticated requests -- keep it cheap.
    @Modifying
    @Transactional
    @Query("UPDATE UserDetails u SET u.lastSeenAt = :at WHERE u.id = :id")
    void updateLastSeenAt(@Param("id") Long id, @Param("at") LocalDateTime at);
}
