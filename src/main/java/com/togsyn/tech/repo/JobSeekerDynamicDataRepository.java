package com.togsyn.tech.repo;

import com.togsyn.tech.entity.JobSeekerDynamicData;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobSeekerDynamicDataRepository extends JpaRepository<JobSeekerDynamicData, Long> {

    List<JobSeekerDynamicData> findByUserIdAndSkillId(String userId, Long skillId);

    void deleteByUserIdAndSkillId(String userId, Long skillId);

    List<JobSeekerDynamicData> findByUserId(String userId);
}
