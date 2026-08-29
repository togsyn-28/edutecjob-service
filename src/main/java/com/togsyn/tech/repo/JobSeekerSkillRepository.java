package com.togsyn.tech.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import com.togsyn.tech.entity.JobSeekerSkill;

import java.util.Optional;

public interface JobSeekerSkillRepository extends JpaRepository<JobSeekerSkill, Long> {

    Optional<JobSeekerSkill> findByJobSeekerProfile_Id(Long jobSeekerProfileId);
}
