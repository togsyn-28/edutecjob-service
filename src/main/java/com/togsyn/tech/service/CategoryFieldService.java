package com.togsyn.tech.service;

import com.togsyn.tech.dto.JobSeekerDynamicDataDTO;
import com.togsyn.tech.entity.CategoryField;
import com.togsyn.tech.entity.JobSeekerDynamicData;
import com.togsyn.tech.repo.CategoryFieldRepository;
import com.togsyn.tech.repo.JobSeekerDynamicDataRepository;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class CategoryFieldService {

    @Autowired
    private CategoryFieldRepository categoryFieldRepository;

    @Autowired
    private JobSeekerDynamicDataRepository jobSeekerDynamicDataRepository;

    public List<CategoryField> getCategoryFields(Long skillId) {

        return categoryFieldRepository.findBySkillId(skillId);

    }

    @Transactional
    public void saveDynamicData(JobSeekerDynamicDataDTO dto) {

        jobSeekerDynamicDataRepository
                .deleteByUserIdAndSkillId(
                        dto.getUserId(),
                        dto.getSkillId()
                );

        for (Map.Entry<String, Object> entry :
                dto.getDynamicFields().entrySet()) {

            JobSeekerDynamicData data =
                    new JobSeekerDynamicData();

            data.setUserId(dto.getUserId());

            data.setSkillId(dto.getSkillId());

            data.setFieldKey(entry.getKey());

            data.setFieldValue(
                    String.valueOf(entry.getValue())
            );

            jobSeekerDynamicDataRepository.save(data);
        }
    }

    public Map<String, String> getDynamicData(
            String userId,
            Long skillId) {

        List<JobSeekerDynamicData> data =
                jobSeekerDynamicDataRepository
                        .findByUserIdAndSkillId(
                                userId,
                                skillId
                        );

        Map<String, String> result =
                new HashMap<>();

        for (JobSeekerDynamicData item : data) {

            result.put(
                    item.getFieldKey(),
                    item.getFieldValue()
            );
        }

        return result;
    }

    public Long getSelectedCategory(String userId) {

        List<JobSeekerDynamicData> data =
                jobSeekerDynamicDataRepository
                        .findByUserId(userId);

        if (data.isEmpty()) {
            return null;
        }

        return data.get(0).getSkillId();
    }


}