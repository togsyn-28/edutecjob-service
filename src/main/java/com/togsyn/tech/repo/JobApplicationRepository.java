package com.togsyn.tech.repo;

import com.togsyn.tech.entity.JobApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface  JobApplicationRepository extends JpaRepository<JobApplication, Long> {
    List<JobApplication>
    findByJobSeekerProfile_UserDetails_UserId(
            String userId
    );
}
