package com.togsyn.tech.repo;

import com.togsyn.tech.entity.JobDynamicRequirement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobDynamicRequirementRepository extends JpaRepository<JobDynamicRequirement, Long> {

    void deleteByJobId(Long jobId);

    List<JobDynamicRequirement> findByJobId(Long jobId);
}
