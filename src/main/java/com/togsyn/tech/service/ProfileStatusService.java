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
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProfileStatusService {

    private final JobSeekerProfileRepository jobSeekerProfileRepository;
    private final TeacherProfileRepository teacherProfileRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final UserDetailsRepository userDetailsRepository;
    private static final List<String> ALLOWED_ROLES = List.of("role_job_seeker", "role_teacher", "role_student", "role_recruiter");

    @Transactional
    public void updateProfileStatus(String userId, ProfileStatusDTO dto) {
        log.info("Updating profile status :: userId={}, role={}, active={}", userId, dto.getRole(), dto.getActive());
        if (!ALLOWED_ROLES.contains(dto.getRole())) {
            log.warn("Rejected profile status update :: unrecognized role={} for userId={}", dto.getRole(), userId);
            throw new InvalidRequestException("Unsupported role: " + dto.getRole());
        }
        switch (dto.getRole()) {
            case "role_job_seeker" -> {
                JobSeekerProfile profile = jobSeekerProfileRepository.findByUserDetailsUserId(userId).orElseThrow(() -> {
                    log.warn("Job seeker profile not found for status update :: userId={}", userId);
                    return new ProfileNotFoundException("Job seeker profile not found for userId: " + userId);
                });
                profile.setActive(dto.getActive());
                jobSeekerProfileRepository.save(profile);
            }
            case "role_teacher" -> {
                TeacherProfile profile = teacherProfileRepository.findByUserDetails_UserId(userId).orElseThrow(() -> {
                    log.warn("Teacher profile not found for status update :: userId={}", userId);
                    return new ProfileNotFoundException("Teacher profile not found for userId: " + userId);
                });
                profile.setActive(dto.getActive());
                teacherProfileRepository.save(profile);
            }
            case "role_student" -> {
                StudentProfile profile = studentProfileRepository.findByUserDetails_UserId(userId).orElseThrow(() -> {
                    log.warn("Student profile not found for status update :: userId={}", userId);
                    return new ProfileNotFoundException("Student profile not found for userId: " + userId);
                });
                profile.setActive(dto.getActive());
                studentProfileRepository.save(profile);
            }
            case "role_recruiter" -> {
                UserDetails user = userDetailsRepository.findByUserId(userId);
                if (user == null) {
                    log.warn("Profile status update failed — user not found, userId={}", userId);
                    throw new UserNotFoundException("User not found for userId: " + userId);
                }
                user.setActive(dto.getActive());
                userDetailsRepository.save(user);
            }
            default -> throw new InvalidRequestException("Unsupported role: " + dto.getRole());
        }
        log.info("Profile status updated successfully :: userId={}, role={}, active={}", userId, dto.getRole(), dto.getActive());
    }
}
