package com.togsyn.tech.service;

import com.togsyn.tech.entity.Job;
import com.togsyn.tech.entity.JobApplication;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.exception.JobNotFoundException;
import com.togsyn.tech.exception.ProfileNotFoundException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.JobApplicationRepository;
import com.togsyn.tech.repo.JobRepository;
import com.togsyn.tech.repo.JobSeekerProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobApplicationServiceTest {

    @Mock
    private JobSeekerProfileRepository jobSeekerProfileRepository;
    @Mock
    private JobRepository jobRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    private JobApplicationService service;
    private static final String RECRUITER_ID = "recruiter-1";

    @BeforeEach
    void setUp() {
        service = new JobApplicationService(jobSeekerProfileRepository, jobRepository, jobApplicationRepository);
        ReflectionTestUtils.setField(service, "jobSeekerProfileRepository", jobSeekerProfileRepository);
        ReflectionTestUtils.setField(service, "jobRepository", jobRepository);
        ReflectionTestUtils.setField(service, "jobApplicationRepository", jobApplicationRepository);
    }

    @Test
    void applyJob_ShouldSubmitApplication_WhenNotAlreadyApplied() {
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(10L);
        Job job = new Job();
        job.setId(5L);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobApplicationRepository.existsByJobIdAndJobSeekerProfile_Id(5L, 10L)).thenReturn(false);
        String result = service.applyJob(5L, "u1");
        assertThat(result).isEqualTo("Application Submitted Successfully");
        verify(jobApplicationRepository).save(any(JobApplication.class));
    }

    @Test
    void applyJob_ShouldReturnAlreadyApplied_WhenDuplicate() {
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(10L);
        Job job = new Job();
        job.setId(5L);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobApplicationRepository.existsByJobIdAndJobSeekerProfile_Id(5L, 10L)).thenReturn(true);
        String result = service.applyJob(5L, "u1");
        assertThat(result).isEqualTo("Already Applied");
        verify(jobApplicationRepository, never()).save(any());
    }

    @Test
    void applyJob_ShouldThrowProfileNotFoundException_WhenProfileMissing() {
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        assertThrows(ProfileNotFoundException.class, () -> service.applyJob(5L, "u1"));
    }

    @Test
    void applyJob_ShouldThrowJobNotFoundException_WhenJobMissing() {
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(new JobSeekerProfile()));
        when(jobRepository.findById(5L)).thenReturn(Optional.empty());
        assertThrows(JobNotFoundException.class, () -> service.applyJob(5L, "u1"));
    }

    @Test
    void getApplicants_ShouldReturnApplications_WhenCallerOwnsJob() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId(RECRUITER_ID);
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        when(jobApplicationRepository.findByJob_Id(5L)).thenReturn(List.of(new JobApplication()));
        assertThat(service.getApplicants(5L, RECRUITER_ID)).hasSize(1);
    }

    @Test
    void getApplicants_ShouldThrowUnauthorizedAccessException_WhenCallerDoesNotOwnJob() {
        Job job = new Job();
        job.setId(5L);
        job.setCreatedByUserId("someone-else");
        when(jobRepository.findById(5L)).thenReturn(Optional.of(job));
        assertThrows(UnauthorizedAccessException.class, () -> service.getApplicants(5L, RECRUITER_ID));
    }

    @Test
    void getApplicants_ShouldThrowJobNotFoundException_WhenJobMissing() {
        when(jobRepository.findById(5L)).thenReturn(Optional.empty());
        assertThrows(JobNotFoundException.class, () -> service.getApplicants(5L, RECRUITER_ID));
    }

    @Test
    void getApplicantsCount_ShouldReturnCount() {
        when(jobApplicationRepository.countByJob_CreatedByUserId(RECRUITER_ID)).thenReturn(7L);
        assertThat(service.getApplicantsCount(RECRUITER_ID)).isEqualTo(7L);
    }

    @Test
    void getAppliedJobs_ShouldReturnList() {
        when(jobApplicationRepository.findByJobSeekerProfile_UserDetails_UserId("u1")).thenReturn(List.of(new JobApplication()));
        assertThat(service.getAppliedJobs("u1")).hasSize(1);
    }

    @Test
    void getAppliedJobCount_ShouldReturnSize() {
        when(jobApplicationRepository.findByJobSeekerProfile_UserDetails_UserId("u1")).thenReturn(List.of(new JobApplication(), new JobApplication()));
        assertThat(service.getAppliedJobCount("u1")).isEqualTo(2L);
    }

    @Test
    void hasApplied_ShouldReturnTrue_WhenApplicationExists() {
        when(jobApplicationRepository.existsByJob_IdAndJobSeekerProfile_UserDetails_UserId(5L, "u1")).thenReturn(true);
        assertThat(service.hasApplied(5L, "u1")).isTrue();
    }

    @Test
    void hasApplied_ShouldReturnFalse_WhenNoApplicationExists() {
        when(jobApplicationRepository.existsByJob_IdAndJobSeekerProfile_UserDetails_UserId(5L, "u1")).thenReturn(false);
        assertThat(service.hasApplied(5L, "u1")).isFalse();
    }
}
