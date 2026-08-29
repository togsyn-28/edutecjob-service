package com.togsyn.tech.service;

import com.togsyn.tech.dto.JobSeekerDynamicDataDTO;
import com.togsyn.tech.entity.JobSeekerDynamicData;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.ContactUnlockRepository;
import com.togsyn.tech.repo.JobSeekerDynamicDataRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobSeekerDynamicDataServiceTest {

    @Mock
    private JobSeekerDynamicDataRepository jobSeekerDynamicDataRepository;
    @Mock
    private ContactUnlockRepository contactUnlockRepository;
    private JobSeekerDynamicDataService service;
    private static final String RECRUITER_ID = "recruiter-1";
    private static final String CANDIDATE_ID = "candidate-1";

    @BeforeEach
    void setUp() {
        service = new JobSeekerDynamicDataService(jobSeekerDynamicDataRepository, contactUnlockRepository);
        ReflectionTestUtils.setField(service, "jobSeekerDynamicDataRepository", jobSeekerDynamicDataRepository);
        ReflectionTestUtils.setField(service, "contactUnlockRepository", contactUnlockRepository);
    }

    @Test
    void saveDynamicData_ShouldSaveOnlyDynamicFields_WhenSkillsEmpty() {
        JobSeekerDynamicDataDTO dto = new JobSeekerDynamicDataDTO();
        dto.setSkillId(10L);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("experience", "5 years");
        dto.setDynamicFields(fields);
        dto.setSkills(null);
        service.saveDynamicData(dto, "u1");
        verify(jobSeekerDynamicDataRepository).deleteByUserIdAndSkillId("u1", 10L);
        ArgumentCaptor<JobSeekerDynamicData> captor = ArgumentCaptor.forClass(JobSeekerDynamicData.class);
        verify(jobSeekerDynamicDataRepository, times(1)).save(captor.capture());
        JobSeekerDynamicData saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo("u1");
        assertThat(saved.getSkillId()).isEqualTo(10L);
        assertThat(saved.getFieldKey()).isEqualTo("experience");
        assertThat(saved.getFieldValue()).isEqualTo("5 years");
    }

    @Test
    void saveDynamicData_ShouldAlsoSaveSkills_WhenSkillsNonEmpty() {
        JobSeekerDynamicDataDTO dto = new JobSeekerDynamicDataDTO();
        dto.setSkillId(10L);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("experience", "5 years");
        dto.setDynamicFields(fields);
        dto.setSkills(List.of(1L, 2L));
        service.saveDynamicData(dto, "u1");
        ArgumentCaptor<JobSeekerDynamicData> captor = ArgumentCaptor.forClass(JobSeekerDynamicData.class);
        verify(jobSeekerDynamicDataRepository, times(2)).save(captor.capture());
        List<JobSeekerDynamicData> savedEntries = captor.getAllValues();
        assertThat(savedEntries).anyMatch(e -> "experience".equals(e.getFieldKey()));
        assertThat(savedEntries).anyMatch(e -> "skills".equals(e.getFieldKey()) && e.getFieldValue().equals(List.of(1L, 2L).toString()));
    }

    @Test
    void getDynamicData_ShouldMapFieldKeyValuePairs_WhenCallerIsOwner() {
        JobSeekerDynamicData item1 = new JobSeekerDynamicData();
        item1.setFieldKey("experience");
        item1.setFieldValue("5 years");
        when(jobSeekerDynamicDataRepository.findByUserIdAndSkillId("u1", 10L)).thenReturn(List.of(item1));
        Map<String, String> result = service.getDynamicData("u1", 10L, "u1");
        assertThat(result).containsEntry("experience", "5 years");
    }

    @Test
    void getDynamicData_ShouldReturnData_WhenCallerHasUnlockedTarget() {
        JobSeekerDynamicData item1 = new JobSeekerDynamicData();
        item1.setFieldKey("experience");
        item1.setFieldValue("5 years");
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(true);
        when(jobSeekerDynamicDataRepository.findByUserIdAndSkillId(CANDIDATE_ID, 10L)).thenReturn(List.of(item1));
        Map<String, String> result = service.getDynamicData(CANDIDATE_ID, 10L, RECRUITER_ID);
        assertThat(result).containsEntry("experience", "5 years");
    }

    @Test
    void getDynamicData_ShouldThrowUnauthorizedAccessException_WhenCallerNotOwnerAndNotUnlocked() {
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        assertThrows(UnauthorizedAccessException.class, () -> service.getDynamicData(CANDIDATE_ID, 10L, RECRUITER_ID));
    }

    @Test
    void getSelectedCategory_ShouldReturnNull_WhenNoDataExists() {
        when(jobSeekerDynamicDataRepository.findByUserId("u1")).thenReturn(List.of());
        assertThat(service.getSelectedCategory("u1", "u1")).isNull();
    }

    @Test
    void getSelectedCategory_ShouldReturnSkillIdOfFirstEntry() {
        JobSeekerDynamicData item = new JobSeekerDynamicData();
        item.setSkillId(42L);
        when(jobSeekerDynamicDataRepository.findByUserId("u1")).thenReturn(List.of(item));
        assertThat(service.getSelectedCategory("u1", "u1")).isEqualTo(42L);
    }

    @Test
    void getSelectedCategory_ShouldThrowUnauthorizedAccessException_WhenCallerNotOwnerAndNotUnlocked() {
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        assertThrows(UnauthorizedAccessException.class, () -> service.getSelectedCategory(CANDIDATE_ID, RECRUITER_ID));
    }
}
