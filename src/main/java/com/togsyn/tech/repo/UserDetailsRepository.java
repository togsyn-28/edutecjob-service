package com.togsyn.tech.repo;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.togsyn.tech.entity.UserDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    // Admin dashboard counts. Soft-deleted accounts are excluded.
    @Query(value = "SELECT COUNT(*) FROM user_details u WHERE u.deleted IS NULL OR u.deleted = false",
            nativeQuery = true)
    long countActiveUsers();

    @Query(value = "SELECT COUNT(DISTINCT ur.user_id) FROM user_role ur "
            + "JOIN roles r ON r.role_id = ur.role_id "
            + "JOIN user_details u ON u.id = ur.user_id "
            + "WHERE r.role_code = :roleCode AND (u.deleted IS NULL OR u.deleted = false)", nativeQuery = true)
    long countActiveUsersByRoleCode(@Param("roleCode") String roleCode);
}
