package com.togsyn.tech.repo;

import com.togsyn.tech.entity.Job;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobRepository extends JpaRepository<Job, Long> {

    List<Job> findAllByOrderByCreatedAtDesc();

    Job findTopByCreatedByUserIdOrderByCreatedAtDesc(String userId);

    long countByCreatedByUserId(String userId);

    List<Job> findByCreatedByUserIdOrderByCreatedAtDesc(String userId);

    // Used by SitemapController -- only active jobs should be indexable/listed.
    List<Job> findByActiveTrueOrderByCreatedAtDesc();
}
