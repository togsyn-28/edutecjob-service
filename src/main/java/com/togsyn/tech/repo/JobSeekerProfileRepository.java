package com.togsyn.tech.repo;

import com.togsyn.tech.entity.JobSeekerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobSeekerProfileRepository extends JpaRepository<JobSeekerProfile,Long> {

    Optional<JobSeekerProfile> findByUserDetails_Id(Long userId);

    List<JobSeekerProfile> findByActiveTrue();


    Optional<JobSeekerProfile> findByUserDetailsUserId(String userId);

    List<JobSeekerProfile> findBySkillId(Long skillId);

    List<JobSeekerProfile> findBySkillIdAndActiveTrue(Long skillId);


}
