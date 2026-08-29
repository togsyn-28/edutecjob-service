package com.togsyn.tech.service;

import com.togsyn.tech.dto.ProfileStatusDTO;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.StudentProfile;
import com.togsyn.tech.entity.TeacherProfile;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.InvalidRequestException;
import com.togsyn.tech.exception.ProfileNotFoundException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.repo.JobSeekerProfileRepository;
import com.togsyn.tech.repo.StudentProfileRepository;
import com.togsyn.tech.repo.TeacherProfileRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileStatusServiceTest {

    @Mock
    private JobSeekerProfileRepository jobSeekerProfileRepository;
    @Mock
    private TeacherProfileRepository teacherProfileRepository;
    @Mock
    private StudentProfileRepository studentProfileRepository;
    @Mock
    private UserDetailsRepository userDetailsRepository;
    private ProfileStatusService service;

    @BeforeEach
    void setUp() {
        service = new ProfileStatusService(jobSeekerProfileRepository, teacherProfileRepository, studentProfileRepository, userDetailsRepository);
        ReflectionTestUtils.setField(service, "jobSeekerProfileRepository", jobSeekerProfileRepository);
        ReflectionTestUtils.setField(service, "teacherProfileRepository", teacherProfileRepository);
        ReflectionTestUtils.setField(service, "studentProfileRepository", studentProfileRepository);
        ReflectionTestUtils.setField(service, "userDetailsRepository", userDetailsRepository);
    }

    @Test
    void updateProfileStatus_ShouldUpdateJobSeekerProfile() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_job_seeker");
        dto.setActive(false);
        JobSeekerProfile profile = new JobSeekerProfile();
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.of(profile));
        service.updateProfileStatus("u1", dto);
        assertThat(profile.getActive()).isFalse();
        verify(jobSeekerProfileRepository).save(profile);
    }

    @Test
    void updateProfileStatus_ShouldUpdateTeacherProfile() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_teacher");
        dto.setActive(true);
        TeacherProfile profile = new TeacherProfile();
        when(teacherProfileRepository.findByUserDetails_UserId("u1")).thenReturn(Optional.of(profile));
        service.updateProfileStatus("u1", dto);
        assertThat(profile.getActive()).isTrue();
        verify(teacherProfileRepository).save(profile);
    }

    @Test
    void updateProfileStatus_ShouldUpdateStudentProfile() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_student");
        dto.setActive(true);
        StudentProfile profile = new StudentProfile();
        when(studentProfileRepository.findByUserDetails_UserId("u1")).thenReturn(Optional.of(profile));
        service.updateProfileStatus("u1", dto);
        assertThat(profile.getActive()).isTrue();
        verify(studentProfileRepository).save(profile);
    }

    @Test
    void updateProfileStatus_ShouldUpdateRecruiterUser() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_recruiter");
        dto.setActive(false);
        UserDetails user = new UserDetails();
        when(userDetailsRepository.findByUserId("u1")).thenReturn(user);
        service.updateProfileStatus("u1", dto);
        assertThat(user.getActive()).isFalse();
        verify(userDetailsRepository).save(user);
    }

    @Test
    void updateProfileStatus_ShouldThrowUserNotFoundException_WhenRecruiterUserMissing() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_recruiter");
        dto.setActive(false);
        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> service.updateProfileStatus("u1", dto));
    }

    @Test
    void updateProfileStatus_ShouldThrowInvalidRequestException_WhenRoleUnsupported() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_unknown");
        dto.setActive(true);
        assertThrows(InvalidRequestException.class, () -> service.updateProfileStatus("u1", dto));
    }

    @Test
    void updateProfileStatus_ShouldThrowProfileNotFoundException_WhenJobSeekerProfileMissing() {
        ProfileStatusDTO dto = new ProfileStatusDTO();
        dto.setRole("role_job_seeker");
        dto.setActive(true);
        when(jobSeekerProfileRepository.findByUserDetailsUserId("u1")).thenReturn(Optional.empty());
        assertThrows(ProfileNotFoundException.class, () -> service.updateProfileStatus("u1", dto));
    }
}
