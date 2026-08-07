package com.togsyn.tech.repo;

import com.togsyn.tech.entity.JobApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface  JobApplicationRepository extends JpaRepository<JobApplication, Long> {
    List<JobApplication> findByJobSeekerProfile_UserDetails_UserId(
            String userId
    );
    boolean existsByJobIdAndJobSeekerProfile_Id(
            Long jobId,
            Long jobSeekerProfileId
    );
    boolean existsByJob_IdAndJobSeekerProfile_UserDetails_UserId(
            Long jobId,
            String userId
    );

    boolean existsByJobSeekerProfile_UserDetails_UserIdAndJob_CreatedByUserId(
            String candidateUserId,
            String recruiterUserId
    );

    List<JobApplication> findByJob_Id(
            Long jobId
    );

    long countByJob_CreatedByUserId(
            String userId
    );
}
