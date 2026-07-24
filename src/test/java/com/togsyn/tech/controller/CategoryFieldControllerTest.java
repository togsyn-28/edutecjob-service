package com.togsyn.tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.dto.JobSeekerDynamicDataDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.TeachingLevelRepository;
import com.togsyn.tech.service.CategoryFieldService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CategoryFieldControllerTest {

    @Mock
    private CategoryFieldService categoryFieldService;

    @Mock
    private TeachingLevelRepository teachingLevelRepository;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        CategoryFieldController controller =
                new CategoryFieldController(categoryFieldService, teachingLevelRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getCategoryFields_ShouldReturnList() throws Exception {
        when(categoryFieldService.getCategoryFields(5L)).thenReturn(List.of(new CategoryField()));

        mockMvc.perform(get("/category-fields/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void saveDynamicData_ShouldReturnOk() throws Exception {
        JobSeekerDynamicDataDTO dto = new JobSeekerDynamicDataDTO();
        dto.setUserId("u1");
        dto.setSkillId(10L);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("experience", "5 years");
        dto.setDynamicFields(fields);

        doNothing().when(categoryFieldService).saveDynamicData(any(JobSeekerDynamicDataDTO.class));

        mockMvc.perform(post("/category-fields/dynamic-data")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Dynamic data saved successfully"));
    }

    @Test
    void getDynamicData_ShouldReturnMap() throws Exception {
        when(categoryFieldService.getDynamicData("u1", 10L))
                .thenReturn(Map.of("experience", "5 years"));

        mockMvc.perform(get("/category-fields/dynamic-data/u1/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.experience").value("5 years"));
    }

    @Test
    void testPost_ShouldReturnOk() throws Exception {
        mockMvc.perform(post("/category-fields/test-post"))
                .andExpect(status().isOk())
                .andExpect(content().string("OK"));
    }

    @Test
    void getSelectedCategory_ShouldReturnSkillId() throws Exception {
        when(categoryFieldService.getSelectedCategory("u1")).thenReturn(7L);

        mockMvc.perform(get("/category-fields/selected-category/u1"))
                .andExpect(status().isOk())
                .andExpect(content().string("7"));
    }

    @Test
    void getSelectedCategory_ShouldReturnEmptyBody_WhenNull() throws Exception {
        when(categoryFieldService.getSelectedCategory("u1")).thenReturn(null);

        mockMvc.perform(get("/category-fields/selected-category/u1"))
                .andExpect(status().isOk());
    }

    @Test
    void getTeachingLevels_ShouldReturnAll() throws Exception {
        when(teachingLevelRepository.findAll()).thenReturn(List.of(new TeachingLevel()));

        mockMvc.perform(get("/category-fields/teaching-levels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getCompanies_ShouldReturnAll() throws Exception {
        when(categoryFieldService.getCompanies()).thenReturn(List.of(new Company()));

        mockMvc.perform(get("/category-fields/companies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getNoticePeriods_ShouldReturnAll() throws Exception {
        when(categoryFieldService.getNoticePeriods()).thenReturn(List.of(new NoticePeriod()));

        mockMvc.perform(get("/category-fields/notice-periods"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getLicenseTypes_ShouldReturnAll() throws Exception {
        when(categoryFieldService.getLicenseTypes()).thenReturn(List.of(new LicenseType()));

        mockMvc.perform(get("/category-fields/license-types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getVehicleTypes_ShouldReturnAll() throws Exception {
        when(categoryFieldService.getVehicleTypes()).thenReturn(List.of(new VehicleType()));

        mockMvc.perform(get("/category-fields/vehicle-types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getMedicalQualifications_ShouldReturnAll() throws Exception {
        when(categoryFieldService.getMedicalQualifications()).thenReturn(List.of(new MedicalQualification()));

        mockMvc.perform(get("/category-fields/medical-qualifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getMedicalSpecializations_ShouldReturnAll() throws Exception {
        when(categoryFieldService.getMedicalSecialization()).thenReturn(List.of(new MedicalSpecialization()));

        mockMvc.perform(get("/category-fields/medical-specializations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}