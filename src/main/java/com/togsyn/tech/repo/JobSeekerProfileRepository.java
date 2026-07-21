package com.togsyn.tech.repo;

import com.togsyn.tech.entity.JobSeekerProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface JobSeekerProfileRepository extends JpaRepository<JobSeekerProfile,Long> {

    Optional<JobSeekerProfile> findByUserDetails_Id(Long userId);

    Optional<JobSeekerProfile> findByUserDetails_UserId(String userId);
}
