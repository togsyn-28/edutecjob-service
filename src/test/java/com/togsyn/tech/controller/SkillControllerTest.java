package com.togsyn.tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.InvalidRequestException;
import com.togsyn.tech.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SkillControllerTest {

    @Mock
    private SkillRepository skillRepository;
    @Mock
    private CityRepository cityRepository;
    @Mock
    private SubSkillRepository subSkillRepository;
    @Mock
    private CountryRepository countryRepository;
    @Mock
    private StateRepository stateRepository;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SkillController controller = new SkillController(skillRepository, cityRepository, subSkillRepository, countryRepository, stateRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getSkills_ShouldReturnAll() throws Exception {
        when(skillRepository.findAllByOrderBySkillNameAsc()).thenReturn(List.of(new Skill()));
        mockMvc.perform(get("/api/skills")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getSubSkills_ShouldReturnBySkillId() throws Exception {
        when(subSkillRepository.findBySkillId(5L)).thenReturn(List.of(new SubSkill()));
        mockMvc.perform(get("/api/skills/5/subskills")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getCountries_ShouldReturnAll() throws Exception {
        when(countryRepository.findAll()).thenReturn(List.of(new Country()));
        mockMvc.perform(get("/api/countries")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getStates_ShouldReturnByCountryId() throws Exception {
        when(stateRepository.findByCountryId(1L)).thenReturn(List.of(new State()));
        mockMvc.perform(get("/api/states/1")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getCities_ShouldReturnByStateId() throws Exception {
        when(cityRepository.findByStateId(2L)).thenReturn(List.of(new City()));
        mockMvc.perform(get("/api/cities/2")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void createSkill_ShouldCreateAndReturnNewSkill_WhenNameIsUnique() throws Exception {
        when(skillRepository.findBySkillNameIgnoreCase("Aviation")).thenReturn(Optional.empty());
        Skill saved = new Skill();
        saved.setId(99L);
        saved.setSkillName("Aviation");
        when(skillRepository.save(any(Skill.class))).thenReturn(saved);

        mockMvc.perform(post("/api/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new ObjectMapper().writeValueAsString(java.util.Map.of("skillName", "Aviation"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(99))
                .andExpect(jsonPath("$.skillName").value("Aviation"));

        ArgumentCaptor<Skill> captor = ArgumentCaptor.forClass(Skill.class);
        verify(skillRepository).save(captor.capture());
        assertThat(captor.getValue().getSkillName()).isEqualTo("Aviation");
    }

    @Test
    void createSkill_ShouldReject_WhenNameAlreadyExists_CaseInsensitive() {
        when(skillRepository.findBySkillNameIgnoreCase("it & software")).thenReturn(Optional.of(new Skill()));

        Exception ex = assertThrows(Exception.class, () -> mockMvc.perform(post("/api/skills")
                .contentType(MediaType.APPLICATION_JSON)
                .content(new ObjectMapper().writeValueAsString(java.util.Map.of("skillName", "it & software")))));

        assertThat(ex.getCause()).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void createSkill_ShouldTrimWhitespace_BeforeCheckingAndSaving() throws Exception {
        when(skillRepository.findBySkillNameIgnoreCase("Aviation")).thenReturn(Optional.empty());
        when(skillRepository.save(any(Skill.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/api/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new ObjectMapper().writeValueAsString(java.util.Map.of("skillName", "  Aviation  "))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.skillName").value("Aviation"));
    }
}