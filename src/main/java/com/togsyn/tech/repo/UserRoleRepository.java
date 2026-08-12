package com.togsyn.tech.repo;

import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRoleRepository extends JpaRepository<UserRole, Long> {

    // Retained for backward compatibility with any existing callers.
    // NOTE: a user can legitimately have multiple roles, so this
    // single-result method should not be relied on for role checks —
    // use findAllByUserDetails below instead.
    Optional<UserRole> findByUserDetails_Id(Long userId);

    List<UserRole> findAllByUserDetails(UserDetails userDetails);

    Optional<UserRole> findByUserDetailsAndRole(UserDetails userDetails, Role role);

    void deleteAllByUserDetailsAndRoleIn(UserDetails userDetails, List<Role> roles);
}