package com.togsyn.tech.service;

import com.togsyn.tech.dto.JobSeekerDynamicDataDTO;
import com.togsyn.tech.entity.JobSeekerDynamicData;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.ContactUnlockRepository;
import com.togsyn.tech.repo.JobSeekerDynamicDataRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobSeekerDynamicDataService {

    private final JobSeekerDynamicDataRepository jobSeekerDynamicDataRepository;
    private final ContactUnlockRepository contactUnlockRepository;

    @Transactional
    public void saveDynamicData(JobSeekerDynamicDataDTO dto, String callerUserId) {
        log.info("Saving dynamic data :: caller={} skillId={}", callerUserId, dto.getSkillId());
        jobSeekerDynamicDataRepository.deleteByUserIdAndSkillId(callerUserId, dto.getSkillId());
        for (Map.Entry<String, Object> entry : dto.getDynamicFields().entrySet()) {
            JobSeekerDynamicData data = new JobSeekerDynamicData();
            data.setUserId(callerUserId);
            data.setSkillId(dto.getSkillId());
            data.setFieldKey(entry.getKey());
            data.setFieldValue(String.valueOf(entry.getValue()));
            jobSeekerDynamicDataRepository.save(data);
        }
        if (dto.getSkills() != null && !dto.getSkills().isEmpty()) {
            JobSeekerDynamicData data = new JobSeekerDynamicData();
            data.setUserId(callerUserId);
            data.setSkillId(dto.getSkillId());
            data.setFieldKey("skills");
            data.setFieldValue(dto.getSkills().toString());
            jobSeekerDynamicDataRepository.save(data);
        }
        log.info("Dynamic data saved successfully :: caller={} skillId={}", callerUserId, dto.getSkillId());
    }

    public Map<String, String> getDynamicData(String userId, Long skillId, String callerUserId) {
        if (!callerUserId.equals(userId) && !contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(callerUserId, userId)) {
            log.warn("Blocked dynamic-data access :: caller={} target={} — not owner and not unlocked", callerUserId, userId);
            throw new UnauthorizedAccessException("Contact not unlocked for this candidate");
        }
        log.debug("Fetching dynamic data :: userId={} skillId={}", userId, skillId);
        List<JobSeekerDynamicData> data = jobSeekerDynamicDataRepository.findByUserIdAndSkillId(userId, skillId);
        Map<String, String> result = new HashMap<>();
        for (JobSeekerDynamicData item : data) {
            result.put(item.getFieldKey(), item.getFieldValue());
        }
        log.debug("Dynamic data fetched :: userId={} skillId={} fieldCount={}", userId, skillId, result.size());
        return result;
    }

    public Long getSelectedCategory(String userId, String callerUserId) {
        if (!callerUserId.equals(userId) && !contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(callerUserId, userId)) {
            log.warn("Blocked selected-category access :: caller={} target={} — not owner and not unlocked", callerUserId, userId);
            throw new UnauthorizedAccessException("Contact not unlocked for this candidate");
        }
        log.debug("Fetching selected category :: userId={}", userId);
        List<JobSeekerDynamicData> data = jobSeekerDynamicDataRepository.findByUserId(userId);
        if (data.isEmpty()) {
            log.debug("No selected category found :: userId={}", userId);
            return null;
        }
        return data.get(0).getSkillId();
    }
}
