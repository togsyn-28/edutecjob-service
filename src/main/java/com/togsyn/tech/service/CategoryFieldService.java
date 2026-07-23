package com.togsyn.tech.service;

import com.togsyn.tech.dto.JobSeekerDynamicDataDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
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

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private NoticePeriodRepository noticePeriodRepository;

    @Autowired
    private LicenseTypeRepository licenseTypeRepository;

    @Autowired
    private VehicleTypeRepository vehicleTypeRepository;

    @Autowired
    private MedicalQualificationRepository medicalQualificationRepository;

    @Autowired
    private MedicalSpecializationRepository medicalSpecializationRepository;


    public List<CategoryField> getCategoryFields(Long skillId) {

        return categoryFieldRepository.findBySkillId(skillId);

    }



    @Transactional
    public void saveDynamicData(JobSeekerDynamicDataDTO dto) {

        System.out.println("Skills = " + dto.getSkills());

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
        if (dto.getSkills() != null &&
                !dto.getSkills().isEmpty()) {

            JobSeekerDynamicData data =
                    new JobSeekerDynamicData();

            data.setUserId(dto.getUserId());

            data.setSkillId(dto.getSkillId());

            data.setFieldKey("skills");

            data.setFieldValue(
                    dto.getSkills().toString()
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

    public List<Company> getCompanies() {

        return companyRepository.findAll();

    }

    public List<NoticePeriod> getNoticePeriods() {

        return noticePeriodRepository.findAll();

    }


    public List<LicenseType> getLicenseTypes() {

        return licenseTypeRepository.findAll();

    }

    public List<VehicleType> getVehicleTypes(){
         return  vehicleTypeRepository.findAll();
    }

    public List<MedicalQualification> getMedicalQualifications() {
        return medicalQualificationRepository.findAll();
    }

    public List<MedicalSpecialization> getMedicalSecialization(){
        return medicalSpecializationRepository.findAll();
    }

}