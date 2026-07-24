package com.togsyn.tech.controller;

import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;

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
class SkillControllerTest {

    @Mock private SkillRepository skillRepository;
    @Mock private CityRepository cityRepository;
    @Mock private SubSkillRepository subSkillRepository;
    @Mock private CountryRepository countryRepository;
    @Mock private StateRepository stateRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SkillController controller = new SkillController(
                skillRepository, cityRepository, subSkillRepository, countryRepository, stateRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getSkills_ShouldReturnAll() throws Exception {
        when(skillRepository.findAll()).thenReturn(List.of(new Skill()));

        mockMvc.perform(get("/api/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getSubSkills_ShouldReturnBySkillId() throws Exception {
        when(subSkillRepository.findBySkillId(5L)).thenReturn(List.of(new SubSkill()));

        mockMvc.perform(get("/api/skills/5/subskills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getCountries_ShouldReturnAll() throws Exception {
        when(countryRepository.findAll()).thenReturn(List.of(new Country()));

        mockMvc.perform(get("/api/countries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getStates_ShouldReturnByCountryId() throws Exception {
        when(stateRepository.findByCountryId(1L)).thenReturn(List.of(new State()));

        mockMvc.perform(get("/api/states/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getCities_ShouldReturnByStateId() throws Exception {
        when(cityRepository.findByStateId(2L)).thenReturn(List.of(new City()));

        mockMvc.perform(get("/api/cities/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}