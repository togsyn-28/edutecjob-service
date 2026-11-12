package com.togsyn.tech.service;

import com.togsyn.tech.entity.ApplicationStatus;
import com.togsyn.tech.entity.Job;
import com.togsyn.tech.entity.JobApplication;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.exception.JobNotFoundException;
import com.togsyn.tech.exception.ProfileNotFoundException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.JobApplicationRepository;
import com.togsyn.tech.repo.JobRepository;
import com.togsyn.tech.repo.JobSeekerProfileRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobApplicationService {

    private final JobSeekerProfileRepository jobSeekerProfileRepository;

    private final JobRepository jobRepository;

    private final JobApplicationRepository jobApplicationRepository;

    @Transactional
    public String applyJob(Long jobId, String userId) {

        log.info("Job application requested :: userId={} jobId={}", userId, jobId);

        JobSeekerProfile profile =
                jobSeekerProfileRepository
                        .findByUserDetailsUserId(userId)
                        .orElseThrow(() -> {
                            log.warn("Job seeker profile not found :: userId={}", userId);
                            return new ProfileNotFoundException(
                                    "Job seeker profile not found for userId: " + userId);
                        });

        Job job =
                jobRepository
                        .findById(jobId)
                        .orElseThrow(() -> {
                            log.warn("Job not found for application :: userId={} jobId={}", userId, jobId);
                            return new JobNotFoundException("Job not found: " + jobId);
                        });

        boolean alreadyApplied = jobApplicationRepository
                .existsByJobIdAndJobSeekerProfile_Id(job.getId(), profile.getId());

        if (alreadyApplied) {
            log.info("FUNNEL_EVENT event=JOB_APPLICATION_OUTCOME outcome=DUPLICATE userId={} jobId={}", userId, jobId);
            return "Already Applied";
        }

        JobApplication application = new JobApplication();
        application.setJob(job);
        application.setJobSeekerProfile(profile);
        application.setStatus(ApplicationStatus.APPLIED);
        application.setAppliedAt(LocalDateTime.now());
        application.setUpdatedAt(LocalDateTime.now());

        jobApplicationRepository.save(application);

        log.info("FUNNEL_EVENT event=JOB_APPLICATION_OUTCOME outcome=SUBMITTED userId={} jobId={}", userId, jobId);

        return "Application Submitted Successfully";
    }


    public long getAppliedJobCount(String userId) {

        log.debug("Fetching applied job count :: userId={}", userId);

        return jobApplicationRepository.findByJobSeekerProfile_UserDetails_UserId(
                        userId
                )
                .size();

    }

    public List<JobApplication> getApplicants(Long jobId, String callerUserId) {

        log.debug("Fetching applicants :: caller={} jobId={}", callerUserId, jobId);

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> {
                    log.warn("Job not found while fetching applicants :: caller={} jobId={}", callerUserId, jobId);
                    return new JobNotFoundException("Job not found: " + jobId);
                });

        if (!job.getCreatedByUserId().equals(callerUserId)) {
            log.warn("Blocked IDOR attempt on job-applicants :: caller={} job={} owner={}",
                    callerUserId, jobId, job.getCreatedByUserId());
            throw new UnauthorizedAccessException("Caller does not own this job");
        }

        return jobApplicationRepository.findByJob_Id(jobId);
    }

    public long getApplicantsCount(
            String userId) {

        log.debug("Fetching applicants count :: userId={}", userId);

        return jobApplicationRepository
                .countByJob_CreatedByUserId(
                        userId
                );

    }

    public List<JobApplication>
    getAppliedJobs(String userId) {

        log.debug("Fetching applied jobs :: userId={}", userId);

        return jobApplicationRepository
                .findByJobSeekerProfile_UserDetails_UserId(
                        userId
                );
    }

    public boolean hasApplied(
            Long jobId,
            String userId) {

        log.debug("Checking hasApplied :: jobId={} userId={}", jobId, userId);

        return jobApplicationRepository
                .existsByJob_IdAndJobSeekerProfile_UserDetails_UserId(
                        jobId,
                        userId
                );

    }
}
