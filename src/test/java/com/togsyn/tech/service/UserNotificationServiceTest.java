package com.togsyn.tech.service;

import com.togsyn.tech.dto.NotificationDTO;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserNotification;
import com.togsyn.tech.entity.UserRole;
import com.togsyn.tech.exception.NotificationNotFoundException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.NotificationRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserNotificationServiceTest {

    @Mock
    private UserDetailsRepository userDetailsRepository;
    @Mock
    private NotificationRepository userNotificationRepository;
    private UserNotificationService userNotificationService;

    @BeforeEach
    void setUp() {
        userNotificationService = new UserNotificationService(userDetailsRepository, userNotificationRepository);
        ReflectionTestUtils.setField(userNotificationService, "userDetailsRepository", userDetailsRepository);
        ReflectionTestUtils.setField(userNotificationService, "userNotificationRepository", userNotificationRepository);
    }

    private UserDetails buildUser(Long id, String userId) {
        UserDetails user = new UserDetails();
        user.setId(id);
        user.setUserId(userId);
        user.setEmail(userId + "@example.com");
        return user;
    }
    // ---------- consumeNotification (ownership-checked) ----------

    @Test
    void consumeNotification_ShouldThrow_WhenNotFound() {
        when(userNotificationRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(NotificationNotFoundException.class, () -> userNotificationService.consumeNotification("u1", 1L));
    }

    @Test
    void consumeNotification_ShouldBlockIDOR_WhenCallerDoesNotOwnNotification() {
        UserDetails owner = buildUser(1L, "owner");
        UserNotification notification = new UserNotification();
        notification.setReceiver(owner);
        notification.setFlag("N");
        when(userNotificationRepository.findById(1L)).thenReturn(Optional.of(notification));
        assertThrows(UnauthorizedAccessException.class, () -> userNotificationService.consumeNotification("attacker", 1L));
        verify(userNotificationRepository, never()).save(any());
    }

    @Test
    void consumeNotification_ShouldMarkConsumed_WhenCallerOwnsIt() {
        UserDetails owner = buildUser(1L, "u1");
        UserNotification notification = new UserNotification();
        notification.setReceiver(owner);
        notification.setFlag("N");
        when(userNotificationRepository.findById(1L)).thenReturn(Optional.of(notification));
        userNotificationService.consumeNotification("u1", 1L);
        assertThat(notification.getFlag()).isEqualTo("Y");
        verify(userNotificationRepository).save(notification);
    }
    // ---------- getNotifications ----------

    @Test
    void getNotifications_ShouldReturnEmptyList_WhenNoneFound() {
        when(userNotificationRepository.findByReceiver_UserIdAndFlag("r1", "N")).thenReturn(List.of());
        assertThat(userNotificationService.getNotifications("r1")).isEmpty();
    }

    @Test
    void getNotifications_ShouldReturnEmptyList_WhenNoNotifications() {
        when(userNotificationRepository.findByReceiver_UserIdAndFlag("u1", "N")).thenReturn(List.of());
        List<NotificationDTO> result = userNotificationService.getNotifications("u1");
        assertThat(result).isEmpty();
    }

    @Test
    void getNotifications_ShouldMapTargetUser() {
        UserNotification notification = new UserNotification();
        notification.setId(1L);
        notification.setFlag("N");
        notification.setMessage("Test");
        UserDetails target = new UserDetails();
        target.setUserId("target");
        target.setProfilePhoto("photo.jpg");
        notification.setTargetUser(target);
        when(userNotificationRepository.findByReceiver_UserIdAndFlag("u1", "N")).thenReturn(List.of(notification));
        List<NotificationDTO> result = userNotificationService.getNotifications("u1");
        assertThat(result).hasSize(1);
    }
    // ---------- generateNotifications (private, invoked via reflection) ----------

    @Test
    void generateNotifications_ShouldReturn_WhenUserHasNoRoles() {
        UserDetails newUser = new UserDetails();
        newUser.setId(1L);
        newUser.setUserId("u1");
        newUser.setUserRoles(List.of());
        ReflectionTestUtils.invokeMethod(userNotificationService, "generateNotifications", newUser);
        verify(userNotificationRepository, never()).save(any());
    }

    @Test
    void generateNotifications_ShouldNotifyStudent_WhenNewTeacherCreated() {
        // Fixtures deliberately use realistic roleCode values ("role_teacher",
        // not "TEACHER") -- the previous version of this test used all-caps
        // roleName values that happened to match the (buggy) roleName-based
        // comparison, which is exactly how this bug shipped without a test
        // catching it. See UserNotificationService.generateNotifications.
        Role teacherRole = new Role();
        teacherRole.setRoleName("Trainer");
        teacherRole.setRoleCode("role_teacher");
        UserRole teacherUserRole = new UserRole();
        teacherUserRole.setRole(teacherRole);
        UserDetails newTeacher = new UserDetails();
        newTeacher.setId(1L);
        newTeacher.setUserId("teacher1");
        newTeacher.setUserRoles(List.of(teacherUserRole));
        Role studentRole = new Role();
        studentRole.setRoleName("Trainee");
        studentRole.setRoleCode("role_student");
        UserRole studentUserRole = new UserRole();
        studentUserRole.setRole(studentRole);
        UserDetails student = new UserDetails();
        student.setId(2L);
        student.setUserId("student1");
        student.setUserRoles(List.of(studentUserRole));
        when(userDetailsRepository.findAll()).thenReturn(List.of(newTeacher, student));
        ReflectionTestUtils.invokeMethod(userNotificationService, "generateNotifications", newTeacher);
        verify(userNotificationRepository).save(any(UserNotification.class));
    }

    @Test
    void generateNotifications_ShouldNotifyJobSeekers_WhenRecruiterCreated() {
        Role recruiterRole = new Role();
        recruiterRole.setRoleName("Recruiter");
        recruiterRole.setRoleCode("role_recruiter");
        UserRole recruiterUserRole = new UserRole();
        recruiterUserRole.setRole(recruiterRole);
        UserDetails recruiter = new UserDetails();
        recruiter.setId(1L);
        recruiter.setUserId("recruiter");
        recruiter.setUserRoles(List.of(recruiterUserRole));
        Role seekerRole = new Role();
        seekerRole.setRoleName("Job Seeker");
        seekerRole.setRoleCode("role_job_seeker");
        UserRole seekerUserRole = new UserRole();
        seekerUserRole.setRole(seekerRole);
        UserDetails seeker = new UserDetails();
        seeker.setId(2L);
        seeker.setUserId("seeker");
        seeker.setUserRoles(List.of(seekerUserRole));
        when(userDetailsRepository.findAll()).thenReturn(List.of(recruiter, seeker));
        ReflectionTestUtils.invokeMethod(userNotificationService, "generateNotifications", recruiter);
        verify(userNotificationRepository).save(any(UserNotification.class));
    }
    // ---------- buildNotificationMessage (private) ----------

    @Test
    void buildNotificationMessage_ShouldReturnTeacherMessage() {
        String result = ReflectionTestUtils.invokeMethod(userNotificationService, "buildNotificationMessage", List.of("role_teacher"));
        assertThat(result).contains("trainer");
    }

    @Test
    void buildNotificationMessage_ShouldReturnDefaultMessage() {
        String result = ReflectionTestUtils.invokeMethod(userNotificationService, "buildNotificationMessage", List.of("role_unknown"));
        assertThat(result).isEqualTo("A new profile has been added.");
    }
}
