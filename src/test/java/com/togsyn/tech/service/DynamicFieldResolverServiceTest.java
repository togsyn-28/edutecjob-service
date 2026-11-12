package com.togsyn.tech.service;

import com.togsyn.tech.entity.SubSkill;
import com.togsyn.tech.repo.SubSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DynamicFieldResolverServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private SubSkillRepository subSkillRepository;
    private DynamicFieldResolverService service;

    @BeforeEach
    void setUp() {
        service = new DynamicFieldResolverService(jdbcTemplate, subSkillRepository);
        ReflectionTestUtils.setField(service, "jdbcTemplate", jdbcTemplate);
        ReflectionTestUtils.setField(service, "subSkillRepository", subSkillRepository);
    }

    private SubSkill buildSubSkill(Long id, String name) {
        SubSkill s = new SubSkill();
        s.setId(id);
        s.setName(name);
        return s;
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolveDynamicFieldsForDisplay_ShouldResolveSkillsViaSubSkillRepository() {
        when(subSkillRepository.findById(1L)).thenReturn(Optional.of(buildSubSkill(1L, "Java")));
        when(subSkillRepository.findById(2L)).thenReturn(Optional.of(buildSubSkill(2L, "Spring")));
        Map<String, Object> result = service.resolveDynamicFieldsForDisplay(Map.of("skills", "[1,2]"));
        assertThat((List<String>) result.get("skills")).containsExactlyInAnyOrder("Java", "Spring");
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolveDynamicFieldsForDisplay_ShouldResolveIdBackedMultiSelectField_ViaJdbc() {
        when(jdbcTemplate.queryForObject(anyString(), eq(String.class), eq(1L))).thenReturn("Immediate");
        when(jdbcTemplate.queryForObject(anyString(), eq(String.class), eq(2L))).thenReturn("15 Days");
        Map<String, Object> result = service.resolveDynamicFieldsForDisplay(Map.of("noticePeriod", "[1, 2]"));
        assertThat((List<String>) result.get("noticePeriod")).containsExactlyInAnyOrder("Immediate", "15 Days");
    }

    @Test
    void resolveDynamicFieldsForDisplay_ShouldResolveIdBackedSingleSelectField_ViaJdbc() {
        when(jdbcTemplate.queryForObject(anyString(), eq(String.class), eq(7L))).thenReturn("Acme Corp");
        Map<String, Object> result = service.resolveDynamicFieldsForDisplay(Map.of("currentCompany", "7"));
        assertThat(result.get("currentCompany")).isEqualTo("Acme Corp");
    }

    @Test
    void resolveDynamicFieldsForDisplay_ShouldFallBackToRawId_WhenLookupFails() {
        when(jdbcTemplate.queryForObject(anyString(), eq(String.class), eq(999L))).thenThrow(new RuntimeException("not found"));
        Map<String, Object> result = service.resolveDynamicFieldsForDisplay(Map.of("currentCompany", "999"));
        assertThat(result.get("currentCompany")).isEqualTo("999");
    }

    @Test
    void resolveDynamicFieldsForDisplay_ShouldPassThroughNonIdBackedField_Unchanged() {
        Map<String, Object> result = service.resolveDynamicFieldsForDisplay(Map.of("drivingExperience", "5 years"));
        assertThat(result.get("drivingExperience")).isEqualTo("5 years");
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolveDynamicFieldsForDisplay_ShouldReturnEmptyList_ForBlankSkillsValue() {
        Map<String, Object> result = service.resolveDynamicFieldsForDisplay(Map.of("skills", ""));
        assertThat((List<String>) result.get("skills")).isEmpty();
    }
}
