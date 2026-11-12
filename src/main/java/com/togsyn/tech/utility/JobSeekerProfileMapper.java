package com.togsyn.tech.utility;


import com.togsyn.tech.dto.JobSeekerProfileDTO;
import com.togsyn.tech.dto.JobSeekerSkillDTO;
import com.togsyn.tech.dto.QualificationDTO;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.JobSeekerSkill;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class JobSeekerProfileMapper {

    @Autowired
    private ModelMapper modelMapper;

    /**
     * Converts JobSeekerProfile -> JobSeekerProfileDTO.
     * Bulk of the flat fields (headLine, currentLocation, aboutMe, resumeUrl,
     * resumeS3Key, profileViews, active, yearsOfExperience, collegeNameOrSchool,
     * yearOfPassing) are handled automatically by ModelMapper since field names match.
     */
    public JobSeekerProfileDTO toDto(JobSeekerProfile profile, String userId) {
        if (profile == null) {
            return null;
        }

        // Skip jobSeekerSkill (handled manually below, needs nested subSkill logic)
        // and qualification (mapped explicitly, kept out of automatic pass to avoid
        // surprises if QualificationDTO/Qualification field names ever diverge).
        modelMapper.typeMap(JobSeekerProfile.class, JobSeekerProfileDTO.class)
                .addMappings(m -> {
                    m.skip(JobSeekerProfileDTO::setJobSeekerSkill);
                    m.skip(JobSeekerProfileDTO::setQualification);
                    m.skip(JobSeekerProfileDTO::setUserId);
                });

        JobSeekerProfileDTO dto = modelMapper.map(profile, JobSeekerProfileDTO.class);

        // userId comes from the auth/path param you already resolved the profile with
        dto.setUserId(userId);

        // Qualification - safe map, only if present
        if (profile.getQualification() != null) {
            dto.setQualification(modelMapper.map(profile.getQualification(), QualificationDTO.class));
        }

        // Confirmed: entity's `skillId` and the DTO's `categoryId` represent the
        // same thing, just renamed across this boundary (see the identical fix
        // applied to the live GET /users/{userId} path in UserQueryService).
        dto.setCategoryId(profile.getSkillId());

        // Skills - custom mapping needed because subSkill.id/name -> skillId/skillName
        // is a nested rename ModelMapper can't infer safely (and subSkill can be null).
        List<JobSeekerSkillDTO> skillDtos = profile.getJobSeekerSkill()
                .stream()
                .map(this::toSkillDto)
                .toList();

        dto.setJobSeekerSkill(skillDtos);

        return dto;
    }

    private JobSeekerSkillDTO toSkillDto(JobSeekerSkill skill) {
        // id + specialization map 1:1 by name, let ModelMapper handle those
        JobSeekerSkillDTO skillDto = modelMapper.map(skill, JobSeekerSkillDTO.class);

        if (skill.getSubSkill() != null) {
            skillDto.setSkillId(skill.getSubSkill().getId());
            skillDto.setSkillName(skill.getSubSkill().getName());
        }

        return skillDto;
    }
}
