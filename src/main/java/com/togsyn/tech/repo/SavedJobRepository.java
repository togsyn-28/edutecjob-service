package com.togsyn.tech.repo;

import com.togsyn.tech.entity.SavedJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SavedJobRepository extends JpaRepository<SavedJob, Long> {

    List<SavedJob> findByUserId(String userId);

    boolean existsByUserIdAndJobId(String userId, String jobId);

    void deleteByUserIdAndJobId(String userId, String jobId);
}
