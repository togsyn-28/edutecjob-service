package com.togsyn.tech.Listener;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserNotification;
import com.togsyn.tech.event.ProfileSkillsUpdatedEvent;
import com.togsyn.tech.repo.NotificationRepository;
import com.togsyn.tech.repo.StudentProfileInterestRepository;
import com.togsyn.tech.repo.TeacherProfileSkillRepository;
import com.togsyn.tech.repo.UserDetailsRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * NOTE ON ASSUMPTION: ProfileSkillsUpdatedEvent's constructor signature was
 * reverse-engineered from the javac error output (required: Object,String,String,List<Long>),
 * which strongly implies it extends ApplicationEvent (hence the leading Object source
 * parameter). Order used below: (source, userId, role, subSkillIds). If the actual
 * order of userId/role differs, only the SOURCE constant helper and the event-building
 * calls need adjusting — nothing else in this file depends on the order.
 */
@ExtendWith(MockitoExtension.class)
class SkillMatchNotificationListenerTest {

    @Mock private UserDetailsRepository userDetailsRepository;
    @Mock private TeacherProfileSkillRepository teacherProfileSkillRepository;
    @Mock private StudentProfileInterestRepository studentProfileInterestRepository;
    @Mock private NotificationRepository userNotificationRepository;

    private SkillMatchNotificationListener listener;

    private static final Object SOURCE = new Object();

    @BeforeEach
    void setUp() {
        listener = new SkillMatchNotificationListener(
                userDetailsRepository, teacherProfileSkillRepository,
                studentProfileInterestRepository, userNotificationRepository);
    }

    private UserDetails userWithId(Long id, String userId) {
        UserDetails u = new UserDetails();
        u.setId(id);
        u.setUserId(userId);
        return u;
    }

    private ProfileSkillsUpdatedEvent event(String userId, String role, List<Long> subSkillIds) {
        return new ProfileSkillsUpdatedEvent(SOURCE, userId, role, subSkillIds);
    }

    // ---------- guard clauses ----------

    @Test
    void onProfileSkillsUpdated_ShouldDoNothing_WhenSubSkillIdsNull() {
        ProfileSkillsUpdatedEvent evt = event("u1", "TEACHER", null);

        listener.onProfileSkillsUpdated(evt);

        verifyNoInteractions(userDetailsRepository, teacherProfileSkillRepository,
                studentProfileInterestRepository, userNotificationRepository);
    }

    @Test
    void onProfileSkillsUpdated_ShouldDoNothing_WhenSubSkillIdsEmpty() {
        ProfileSkillsUpdatedEvent evt = event("u1", "TEACHER", List.of());

        listener.onProfileSkillsUpdated(evt);

        verifyNoInteractions(userDetailsRepository, teacherProfileSkillRepository,
                studentProfileInterestRepository, userNotificationRepository);
    }

    @Test
    void onProfileSkillsUpdated_ShouldReturn_WhenSavedUserNotFound() {
        ProfileSkillsUpdatedEvent evt = event("u1", "TEACHER", List.of(1L, 2L));

        when(userDetailsRepository.findByUserId("u1")).thenReturn(null);

        listener.onProfileSkillsUpdated(evt);

        verifyNoInteractions(teacherProfileSkillRepository, studentProfileInterestRepository, userNotificationRepository);
    }

    @Test
    void onProfileSkillsUpdated_ShouldReturn_WhenRoleUnrecognized() {
        UserDetails savedUser = userWithId(1L, "u1");
        ProfileSkillsUpdatedEvent evt = event("u1", "RECRUITER", List.of(1L, 2L));

        when(userDetailsRepository.findByUserId("u1")).thenReturn(savedUser);

        listener.onProfileSkillsUpdated(evt);

        verifyNoInteractions(teacherProfileSkillRepository, studentProfileInterestRepository, userNotificationRepository);
    }

    // ---------- role branching ----------

    @Test
    void onProfileSkillsUpdated_ShouldQueryStudentInterests_WhenRoleIsTeacher() {
        UserDetails savedUser = userWithId(1L, "teacher-1");
        ProfileSkillsUpdatedEvent evt = event("teacher-1", "TEACHER", List.of(5L));

        when(userDetailsRepository.findByUserId("teacher-1")).thenReturn(savedUser);
        when(studentProfileInterestRepository.findDistinctUsersBySubSkillIdIn(List.of(5L))).thenReturn(List.of());

        listener.onProfileSkillsUpdated(evt);

        verify(studentProfileInterestRepository).findDistinctUsersBySubSkillIdIn(List.of(5L));
        verifyNoInteractions(teacherProfileSkillRepository);
    }

    @Test
    void onProfileSkillsUpdated_ShouldQueryTeacherSkills_WhenRoleIsStudent() {
        UserDetails savedUser = userWithId(1L, "student-1");
        ProfileSkillsUpdatedEvent evt = event("student-1", "STUDENT", List.of(5L));

        when(userDetailsRepository.findByUserId("student-1")).thenReturn(savedUser);
        when(teacherProfileSkillRepository.findDistinctUsersBySubSkillIdIn(List.of(5L))).thenReturn(List.of());

        listener.onProfileSkillsUpdated(evt);

        verify(teacherProfileSkillRepository).findDistinctUsersBySubSkillIdIn(List.of(5L));
        verifyNoInteractions(studentProfileInterestRepository);
    }

    @Test
    void onProfileSkillsUpdated_ShouldBeCaseInsensitive_ForRole() {
        UserDetails savedUser = userWithId(1L, "teacher-1");
        ProfileSkillsUpdatedEvent evt = event("teacher-1", "teacher", List.of(5L));

        when(userDetailsRepository.findByUserId("teacher-1")).thenReturn(savedUser);
        when(studentProfileInterestRepository.findDistinctUsersBySubSkillIdIn(List.of(5L))).thenReturn(List.of());

        listener.onProfileSkillsUpdated(evt);

        verify(studentProfileInterestRepository).findDistinctUsersBySubSkillIdIn(List.of(5L));
    }

    // ---------- self-skip / dedup / notification creation ----------

    @Test
    void onProfileSkillsUpdated_ShouldSkip_WhenMatchingUserIsSelf() {
        UserDetails savedUser = userWithId(1L, "teacher-1");
        ProfileSkillsUpdatedEvent evt = event("teacher-1", "TEACHER", List.of(5L));

        when(userDetailsRepository.findByUserId("teacher-1")).thenReturn(savedUser);
        when(studentProfileInterestRepository.findDistinctUsersBySubSkillIdIn(List.of(5L)))
                .thenReturn(List.of(savedUser)); // matches self

        listener.onProfileSkillsUpdated(evt);

        verifyNoInteractions(userNotificationRepository);
    }

    @Test
    void onProfileSkillsUpdated_ShouldSkip_WhenAlreadyNotified() {
        UserDetails savedUser = userWithId(1L, "teacher-1");
        UserDetails otherUser = userWithId(2L, "student-1");
        ProfileSkillsUpdatedEvent evt = event("teacher-1", "TEACHER", List.of(5L));

        when(userDetailsRepository.findByUserId("teacher-1")).thenReturn(savedUser);
        when(studentProfileInterestRepository.findDistinctUsersBySubSkillIdIn(List.of(5L)))
                .thenReturn(List.of(otherUser));
        when(userNotificationRepository.existsByReceiverAndTargetUserAndFlag(otherUser, savedUser, "N"))
                .thenReturn(true);

        listener.onProfileSkillsUpdated(evt);

        verify(userNotificationRepository, never()).save(any());
    }

    @Test
    void onProfileSkillsUpdated_ShouldCreateNotification_ForNewMatch() {
        UserDetails savedUser = userWithId(1L, "teacher-1");
        UserDetails otherUser = userWithId(2L, "student-1");
        ProfileSkillsUpdatedEvent evt = event("teacher-1", "TEACHER", List.of(5L));

        when(userDetailsRepository.findByUserId("teacher-1")).thenReturn(savedUser);
        when(studentProfileInterestRepository.findDistinctUsersBySubSkillIdIn(List.of(5L)))
                .thenReturn(List.of(otherUser));
        when(userNotificationRepository.existsByReceiverAndTargetUserAndFlag(otherUser, savedUser, "N"))
                .thenReturn(false);

        listener.onProfileSkillsUpdated(evt);

        ArgumentCaptor<UserNotification> captor = ArgumentCaptor.forClass(UserNotification.class);
        verify(userNotificationRepository).save(captor.capture());

        UserNotification saved = captor.getValue();
        assertThat(saved.getReceiver()).isEqualTo(otherUser);
        assertThat(saved.getTargetUser()).isEqualTo(savedUser);
        assertThat(saved.getFlag()).isEqualTo("N");
    }

    @Test
    void onProfileSkillsUpdated_ShouldCreateOneNotificationPerMatch_SkippingSelfAndDuplicates() {
        UserDetails savedUser = userWithId(1L, "teacher-1");
        UserDetails matchA = userWithId(2L, "student-a");
        UserDetails matchB = userWithId(3L, "student-b");
        ProfileSkillsUpdatedEvent evt = event("teacher-1", "TEACHER", List.of(5L));

        when(userDetailsRepository.findByUserId("teacher-1")).thenReturn(savedUser);
        when(studentProfileInterestRepository.findDistinctUsersBySubSkillIdIn(List.of(5L)))
                .thenReturn(List.of(savedUser, matchA, matchB)); // savedUser included to verify self-skip
        when(userNotificationRepository.existsByReceiverAndTargetUserAndFlag(matchA, savedUser, "N")).thenReturn(false);
        when(userNotificationRepository.existsByReceiverAndTargetUserAndFlag(matchB, savedUser, "N")).thenReturn(true);

        listener.onProfileSkillsUpdated(evt);

        verify(userNotificationRepository, times(1)).save(any(UserNotification.class));
    }
}