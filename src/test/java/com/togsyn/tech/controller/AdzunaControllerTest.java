package com.togsyn.tech.controller;

import com.togsyn.tech.dto.JobSearchResponseDTO;
import com.togsyn.tech.service.AdzunaService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AdzunaControllerTest {

    @Mock
    private AdzunaService adzunaService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        AdzunaController controller = new AdzunaController(adzunaService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void searchJobs_ShouldReturnJobList_WithCategory() throws Exception {
        JobSearchResponseDTO job = new JobSearchResponseDTO();
        job.setTitle("Java Developer");

        when(adzunaService.getJobs("java", "Hyderabad", "it-jobs")).thenReturn(List.of(job));

        mockMvc.perform(get("/adzuna/search")
                        .param("keyword", "java")
                        .param("location", "Hyderabad")
                        .param("category", "it-jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Java Developer"));
    }

    @Test
    void searchJobs_ShouldReturnJobList_WithoutCategory() throws Exception {
        when(adzunaService.getJobs(eq("java"), eq("Hyderabad"), isNull())).thenReturn(List.of());

        mockMvc.perform(get("/adzuna/search")
                        .param("keyword", "java")
                        .param("location", "Hyderabad"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void searchJobs_ShouldReturnBadRequest_WhenRequiredParamsMissing() throws Exception {
        mockMvc.perform(get("/adzuna/search")
                        .param("keyword", "java"))
                // location is required (no default) -- Spring returns 400 for missing @RequestParam
                .andExpect(status().isBadRequest());
    }
}