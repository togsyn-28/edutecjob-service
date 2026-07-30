package com.togsyn.tech.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import com.togsyn.tech.entity.TeacherProfile;
import java.util.Optional;

public interface TeacherProfileRepository extends JpaRepository<TeacherProfile, Long> {

    Optional<TeacherProfile> findByUserDetails_Id(Long userId);

    Optional<TeacherProfile>
    findByUserDetails_UserId(String userId);
}
