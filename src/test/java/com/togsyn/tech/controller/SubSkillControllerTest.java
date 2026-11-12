package com.togsyn.tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.entity.Skill;
import com.togsyn.tech.entity.SubSkill;
import com.togsyn.tech.exception.InvalidRequestException;
import com.togsyn.tech.repo.SkillRepository;
import com.togsyn.tech.repo.SubSkillRepository;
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
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SubSkillControllerTest {

    @Mock
    private SubSkillRepository repo;
    @Mock
    private SkillRepository skillRepository;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SubSkillController controller = new SubSkillController(repo, skillRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getAllSubSkills_ShouldReturnAll() throws Exception {
        when(repo.findAll()).thenReturn(List.of(new SubSkill()));
        mockMvc.perform(get("/api/subskills")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getBySkill_ShouldReturnFilteredList() throws Exception {
        when(repo.findBySkillId(7L)).thenReturn(List.of(new SubSkill(), new SubSkill()));
        mockMvc.perform(get("/api/subskills/by-skill/7")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void createSubSkill_ShouldCreateAndReturnNew_WhenNameDoesNotExistUnderSkill() throws Exception {
        Skill skill = new Skill();
        skill.setId(5L);
        skill.setSkillName("Aviation");
        when(skillRepository.findById(5L)).thenReturn(Optional.of(skill));
        when(repo.findBySkillIdAndNameIgnoreCase(5L, "Air Traffic Control")).thenReturn(Optional.empty());
        SubSkill saved = new SubSkill();
        saved.setId(200L);
        saved.setName("Air Traffic Control");
        when(repo.save(any(SubSkill.class))).thenReturn(saved);

        mockMvc.perform(post("/api/subskills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new ObjectMapper().writeValueAsString(Map.of("skillId", 5, "name", "Air Traffic Control"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(200))
                .andExpect(jsonPath("$.name").value("Air Traffic Control"));

        ArgumentCaptor<SubSkill> captor = ArgumentCaptor.forClass(SubSkill.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("Air Traffic Control");
        assertThat(captor.getValue().getSkill()).isEqualTo(skill);
    }

    @Test
    void createSubSkill_ShouldReuseExisting_WhenNameAlreadyExistsUnderSkill() throws Exception {
        Skill skill = new Skill();
        skill.setId(5L);
        when(skillRepository.findById(5L)).thenReturn(Optional.of(skill));
        SubSkill existing = new SubSkill();
        existing.setId(201L);
        existing.setName("Air Traffic Control");
        when(repo.findBySkillIdAndNameIgnoreCase(5L, "Air Traffic Control")).thenReturn(Optional.of(existing));

        mockMvc.perform(post("/api/subskills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new ObjectMapper().writeValueAsString(Map.of("skillId", 5, "name", "Air Traffic Control"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(201));

        verify(repo, never()).save(any());
    }

    @Test
    void createSubSkill_ShouldReject_WhenSkillIdNotFound() {
        when(skillRepository.findById(999L)).thenReturn(Optional.empty());

        Exception ex = assertThrows(Exception.class, () -> mockMvc.perform(post("/api/subskills")
                .contentType(MediaType.APPLICATION_JSON)
                .content(new ObjectMapper().writeValueAsString(Map.of("skillId", 999, "name", "Something")))));

        assertThat(ex.getCause()).isInstanceOf(InvalidRequestException.class);
        verify(repo, never()).save(any());
    }
}
