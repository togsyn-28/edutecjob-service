package com.togsyn.tech.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import com.togsyn.tech.entity.UserRole;
import java.util.Optional;

public interface UserRoleRepository extends JpaRepository<UserRole, Long> {
    Optional<UserRole> findByUserDetails_Id(Long userId);
}
