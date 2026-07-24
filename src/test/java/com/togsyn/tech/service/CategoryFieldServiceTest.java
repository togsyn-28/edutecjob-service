package com.togsyn.tech.service;

import com.togsyn.tech.dto.JobSeekerDynamicDataDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryFieldServiceTest {

    @Mock private CategoryFieldRepository categoryFieldRepository;
    @Mock private JobSeekerDynamicDataRepository jobSeekerDynamicDataRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private NoticePeriodRepository noticePeriodRepository;
    @Mock private LicenseTypeRepository licenseTypeRepository;
    @Mock private VehicleTypeRepository vehicleTypeRepository;
    @Mock private MedicalQualificationRepository medicalQualificationRepository;
    @Mock private MedicalSpecializationRepository medicalSpecializationRepository;

    private CategoryFieldService categoryFieldService;

    @BeforeEach
    void setUp() {
        categoryFieldService = new CategoryFieldService();
        org.springframework.test.util.ReflectionTestUtils.setField(categoryFieldService, "categoryFieldRepository", categoryFieldRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(categoryFieldService, "jobSeekerDynamicDataRepository", jobSeekerDynamicDataRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(categoryFieldService, "companyRepository", companyRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(categoryFieldService, "noticePeriodRepository", noticePeriodRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(categoryFieldService, "licenseTypeRepository", licenseTypeRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(categoryFieldService, "vehicleTypeRepository", vehicleTypeRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(categoryFieldService, "medicalQualificationRepository", medicalQualificationRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(categoryFieldService, "medicalSpecializationRepository", medicalSpecializationRepository);
    }

    // ---------- getCategoryFields ----------

    @Test
    void getCategoryFields_ShouldReturnFieldsForSkill() {
        when(categoryFieldRepository.findBySkillId(5L)).thenReturn(List.of(new CategoryField()));

        List<CategoryField> result = categoryFieldService.getCategoryFields(5L);

        assertThat(result).hasSize(1);
    }

    // ---------- saveDynamicData ----------

    @Test
    void saveDynamicData_ShouldSaveOnlyDynamicFields_WhenSkillsEmpty() {
        JobSeekerDynamicDataDTO dto = new JobSeekerDynamicDataDTO();
        dto.setUserId("u1");
        dto.setSkillId(10L);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("experience", "5 years");
        dto.setDynamicFields(fields);
        dto.setSkills(null);

        categoryFieldService.saveDynamicData(dto);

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
        dto.setUserId("u1");
        dto.setSkillId(10L);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("experience", "5 years");
        dto.setDynamicFields(fields);
        dto.setSkills(List.of(1L, 2L));

        categoryFieldService.saveDynamicData(dto);

        ArgumentCaptor<JobSeekerDynamicData> captor = ArgumentCaptor.forClass(JobSeekerDynamicData.class);
        verify(jobSeekerDynamicDataRepository, times(2)).save(captor.capture());

        List<JobSeekerDynamicData> savedEntries = captor.getAllValues();
        assertThat(savedEntries).anyMatch(e -> "experience".equals(e.getFieldKey()));
        assertThat(savedEntries).anyMatch(e -> "skills".equals(e.getFieldKey())
                && e.getFieldValue().equals(List.of(1L, 2L).toString()));
    }

    @Test
    void saveDynamicData_ShouldSaveOnlySkills_WhenDynamicFieldsEmpty() {
        JobSeekerDynamicDataDTO dto = new JobSeekerDynamicDataDTO();
        dto.setUserId("u1");
        dto.setSkillId(10L);
        dto.setDynamicFields(new LinkedHashMap<>());
        dto.setSkills(List.of(3L));

        categoryFieldService.saveDynamicData(dto);

        verify(jobSeekerDynamicDataRepository, times(1)).save(any(JobSeekerDynamicData.class));
    }

    // ---------- getDynamicData ----------

    @Test
    void getDynamicData_ShouldMapFieldKeyValuePairs() {
        JobSeekerDynamicData item1 = new JobSeekerDynamicData();
        item1.setFieldKey("experience");
        item1.setFieldValue("5 years");

        JobSeekerDynamicData item2 = new JobSeekerDynamicData();
        item2.setFieldKey("location");
        item2.setFieldValue("Hyderabad");

        when(jobSeekerDynamicDataRepository.findByUserIdAndSkillId("u1", 10L))
                .thenReturn(List.of(item1, item2));

        Map<String, String> result = categoryFieldService.getDynamicData("u1", 10L);

        assertThat(result).containsEntry("experience", "5 years");
        assertThat(result).containsEntry("location", "Hyderabad");
    }

    @Test
    void getDynamicData_ShouldReturnEmptyMap_WhenNoDataFound() {
        when(jobSeekerDynamicDataRepository.findByUserIdAndSkillId("u1", 10L)).thenReturn(List.of());

        Map<String, String> result = categoryFieldService.getDynamicData("u1", 10L);

        assertThat(result).isEmpty();
    }

    // ---------- getSelectedCategory ----------

    @Test
    void getSelectedCategory_ShouldReturnNull_WhenNoDataExists() {
        when(jobSeekerDynamicDataRepository.findByUserId("u1")).thenReturn(List.of());

        assertThat(categoryFieldService.getSelectedCategory("u1")).isNull();
    }

    @Test
    void getSelectedCategory_ShouldReturnSkillIdOfFirstEntry() {
        JobSeekerDynamicData item = new JobSeekerDynamicData();
        item.setSkillId(42L);
        when(jobSeekerDynamicDataRepository.findByUserId("u1")).thenReturn(List.of(item));

        assertThat(categoryFieldService.getSelectedCategory("u1")).isEqualTo(42L);
    }

    // ---------- simple repository pass-throughs ----------

    @Test
    void getCompanies_ShouldReturnAll() {
        when(companyRepository.findAll()).thenReturn(List.of(new Company()));
        assertThat(categoryFieldService.getCompanies()).hasSize(1);
    }

    @Test
    void getNoticePeriods_ShouldReturnAll() {
        when(noticePeriodRepository.findAll()).thenReturn(List.of(new NoticePeriod()));
        assertThat(categoryFieldService.getNoticePeriods()).hasSize(1);
    }

    @Test
    void getLicenseTypes_ShouldReturnAll() {
        when(licenseTypeRepository.findAll()).thenReturn(List.of(new LicenseType()));
        assertThat(categoryFieldService.getLicenseTypes()).hasSize(1);
    }

    @Test
    void getVehicleTypes_ShouldReturnAll() {
        when(vehicleTypeRepository.findAll()).thenReturn(List.of(new VehicleType()));
        assertThat(categoryFieldService.getVehicleTypes()).hasSize(1);
    }

    @Test
    void getMedicalQualifications_ShouldReturnAll() {
        when(medicalQualificationRepository.findAll()).thenReturn(List.of(new MedicalQualification()));
        assertThat(categoryFieldService.getMedicalQualifications()).hasSize(1);
    }

    @Test
    void getMedicalSecialization_ShouldReturnAll() {
        when(medicalSpecializationRepository.findAll()).thenReturn(List.of(new MedicalSpecialization()));
        assertThat(categoryFieldService.getMedicalSecialization()).hasSize(1);
    }
}