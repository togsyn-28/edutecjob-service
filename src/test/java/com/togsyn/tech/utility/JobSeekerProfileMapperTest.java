package com.togsyn.tech.utility;

import com.togsyn.tech.dto.JobSeekerProfileDTO;
import com.togsyn.tech.dto.JobSeekerSkillDTO;
import com.togsyn.tech.dto.QualificationDTO;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.JobSeekerSkill;
import com.togsyn.tech.entity.Qualification;
import com.togsyn.tech.entity.SubSkill;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.modelmapper.TypeMap;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobSeekerProfileMapperTest {

    @Mock private ModelMapper modelMapper;

    private JobSeekerProfileMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new JobSeekerProfileMapper();
        org.springframework.test.util.ReflectionTestUtils.setField(mapper, "modelMapper", modelMapper);
    }

    @SuppressWarnings("unchecked")
    private void stubTypeMap() {
        TypeMap<JobSeekerProfile, JobSeekerProfileDTO> typeMapMock = mock(TypeMap.class);
        when(modelMapper.typeMap(eq(JobSeekerProfile.class), eq(JobSeekerProfileDTO.class)))
                .thenReturn(typeMapMock);
    }

    @Test
    void toDto_ShouldReturnNull_WhenProfileIsNull() {
        assertThat(mapper.toDto(null, "u1")).isNull();
    }

    @Test
    void toDto_ShouldMapUserIdQualificationAndSkill_WhenSubSkillPresent() {
        stubTypeMap();
        JobSeekerProfile profile = new JobSeekerProfile();

        Qualification qualification = new Qualification();
        qualification.setId(3);
        profile.setQualification(qualification);

        SubSkill subSkill = new SubSkill();
        subSkill.setId(10L);
        subSkill.setName("Spring Boot");

        JobSeekerSkill skill = new JobSeekerSkill();
        skill.setSubSkill(subSkill);
        profile.setJobSeekerSkill(List.of(skill));

        JobSeekerProfileDTO baseDto = new JobSeekerProfileDTO();
        when(modelMapper.map(eq(profile), eq(JobSeekerProfileDTO.class))).thenReturn(baseDto);

        QualificationDTO qualificationDto = new QualificationDTO();
        qualificationDto.setId(3);
        when(modelMapper.map(eq(qualification), eq(QualificationDTO.class))).thenReturn(qualificationDto);

        JobSeekerSkillDTO baseSkillDto = new JobSeekerSkillDTO();
        when(modelMapper.map(eq(skill), eq(JobSeekerSkillDTO.class))).thenReturn(baseSkillDto);

        JobSeekerProfileDTO result = mapper.toDto(profile, "u1");

        assertThat(result.getUserId()).isEqualTo("u1");
        assertThat(result.getQualification().getId()).isEqualTo(3);
        assertThat(result.getJobSeekerSkill()).hasSize(1);
        assertThat(result.getJobSeekerSkill().get(0).getSkillId()).isEqualTo(10L);
        assertThat(result.getJobSeekerSkill().get(0).getSkillName()).isEqualTo("Spring Boot");
    }

    @Test
    void toDto_ShouldSkipSkillIdAndName_WhenSubSkillIsNull() {
        stubTypeMap();
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setQualification(null);

        JobSeekerSkill skill = new JobSeekerSkill();
        skill.setSubSkill(null);
        profile.setJobSeekerSkill(List.of(skill));

        JobSeekerProfileDTO baseDto = new JobSeekerProfileDTO();
        when(modelMapper.map(eq(profile), eq(JobSeekerProfileDTO.class))).thenReturn(baseDto);

        JobSeekerSkillDTO baseSkillDto = new JobSeekerSkillDTO();
        when(modelMapper.map(eq(skill), eq(JobSeekerSkillDTO.class))).thenReturn(baseSkillDto);

        JobSeekerProfileDTO result = mapper.toDto(profile, "u2");

        assertThat(result.getQualification()).isNull();
        assertThat(result.getJobSeekerSkill()).hasSize(1);
        assertThat(result.getJobSeekerSkill().get(0).getSkillId()).isNull();
        assertThat(result.getJobSeekerSkill().get(0).getSkillName()).isNull();
    }
}