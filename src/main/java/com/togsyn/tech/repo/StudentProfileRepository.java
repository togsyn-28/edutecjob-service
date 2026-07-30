package com.togsyn.tech.repo;

import com.togsyn.tech.entity.StudentProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface StudentProfileRepository extends JpaRepository<StudentProfile, Long> {

    Optional<StudentProfile> findByUserDetails_Id(Long userId);

    Optional<StudentProfile>
    findByUserDetails_UserId(String userId);
}