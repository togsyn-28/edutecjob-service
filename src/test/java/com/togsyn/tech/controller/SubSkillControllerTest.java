package com.togsyn.tech.controller;

import com.togsyn.tech.entity.SubSkill;
import com.togsyn.tech.repo.SubSkillRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SubSkillControllerTest {

    @Mock
    private SubSkillRepository repo;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SubSkillController controller = new SubSkillController(repo);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getAllSubSkills_ShouldReturnAll() throws Exception {
        when(repo.findAll()).thenReturn(List.of(new SubSkill()));

        mockMvc.perform(get("/api/subskills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getBySkill_ShouldReturnFilteredList() throws Exception {
        when(repo.findBySkillId(7L)).thenReturn(List.of(new SubSkill(), new SubSkill()));

        mockMvc.perform(get("/api/subskills/by-skill/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }
}