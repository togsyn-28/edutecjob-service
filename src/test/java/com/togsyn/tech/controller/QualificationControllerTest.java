package com.togsyn.tech.controller;

import com.togsyn.tech.entity.Qualification;
import com.togsyn.tech.repo.QualificationRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class QualificationControllerTest {

    @Mock
    private QualificationRepository qualificationRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        QualificationController controller = new QualificationController();
        ReflectionTestUtils.setField(controller, "qualificationRepository", qualificationRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getAllQualifications_ShouldReturnAll() throws Exception {
        when(qualificationRepository.findAll()).thenReturn(List.of(new Qualification()));

        mockMvc.perform(get("/api/qualifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}