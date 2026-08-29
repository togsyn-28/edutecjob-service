package com.togsyn.tech.service;

import com.togsyn.tech.repo.SubSkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Resolves raw job-dynamic-requirement / job-seeker-dynamic-data field values
 * (which are stored as bare IDs or ID lists) into human-readable names for
 * display. Shared by JobService (job requirement display) and
 * CandidateMatchingService (candidate profile display).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DynamicFieldResolverService {

    private final JdbcTemplate jdbcTemplate;
    private final SubSkillRepository subSkillRepository;
    private static final Map<String, String> DYNAMIC_ID_FIELD_TABLES = Map.ofEntries(Map.entry("licenseType", "license_types,license_type_name"), Map.entry("vehicleTypesDriven", "vehicle_types,vehicle_type_name"), Map.entry("medicalQualification", "medical_qualifications,qualification_name"), Map.entry("medicalSpecializations", "medical_specializations,specialization_name"), Map.entry("noticePeriod", "notice_periods,notice_period_name"), Map.entry("currentCompany", "companies,company_name"), Map.entry("teachingLevels", "teaching_levels,level_name"), Map.entry("machineExpertise", "machine_expertise,expertise_name"), Map.entry("qualityStandards", "quality_standards,quality_standard_name"), Map.entry("safetyCertifications", "safety_certifications,safety_certification_name"), Map.entry("productionLineType", "production_line_type,production_line_type_name"), Map.entry("salesDomainExpertise", "sales_domain_expertise,sales_domain_name"), Map.entry("marketingTools", "marketing_tools,marketing_tool_name"), Map.entry("preferredSalesType", "preferred_sales_type,preferred_sales_type_name"), Map.entry("financeDomainExpertise", "finance_domain_expertise,finance_domain_name"), Map.entry("financeCertifications", "finance_certifications,finance_certification_name"), Map.entry("financeSoftwareProficiency", "finance_software,finance_software_name"), Map.entry("examsQualified", "competitive_exams,exam_name"), Map.entry("govJobCategory", "government_job_category,government_job_category_name"), Map.entry("hospitalityCertifications", "hospitality_certifications,hospitality_certification_name"), Map.entry("hospitalityDomain", "hospitality_domains,hospitality_domain_name"), Map.entry("subjectExpertise", "sub_skill,name"));

    public Map<String, Object> resolveDynamicFieldsForDisplay(Map<String, String> rawFields) {
        Map<String, Object> resolved = new HashMap<>();
        for (Map.Entry<String, String> entry : rawFields.entrySet()) {
            String fieldKey = entry.getKey();
            String rawValue = entry.getValue();
            if ("skills".equalsIgnoreCase(fieldKey)) {
                resolved.put(fieldKey, resolveSkillIdsToNames(rawValue));
                continue;
            }
            String tableConfig = DYNAMIC_ID_FIELD_TABLES.get(fieldKey);
            log.debug("Resolving dynamic field :: field={} value={}", fieldKey, rawValue);
            if (tableConfig == null) {
                // Not an ID-backed field (e.g. drivingExperience, hasAccidentHistory) — pass through as-is
                resolved.put(fieldKey, rawValue);
                continue;
            }
            String[] parts = tableConfig.split(",");
            String tableName = parts[0];
            String columnName = parts[1];
            if (rawValue != null && rawValue.trim().startsWith("[")) {
                // Multi-select field, e.g. "[5, 4, 6]"
                List<String> ids = Arrays.stream(rawValue.replace("[", "").replace("]", "").split(",")).map(String::trim).filter(id -> id.matches("\\d+")).toList();
                List<String> names = ids.stream().map(id -> lookupNameById(tableName, columnName, Long.parseLong(id))).filter(Objects::nonNull).toList();
                resolved.put(fieldKey, names);
            } else if (rawValue != null && rawValue.matches("\\d+")) {
                // Single-select field, e.g. "1"
                String name = lookupNameById(tableName, columnName, Long.parseLong(rawValue));
                resolved.put(fieldKey, name != null ? name : rawValue);
            } else {
                resolved.put(fieldKey, rawValue);
            }
        }
        return resolved;
    }

    private String lookupNameById(String tableName, String columnName, Long id) {
        try {
            String sql = String.format("select %s from %s where id = ?", columnName, tableName);
            return jdbcTemplate.queryForObject(sql, String.class, id);
        } catch (Exception e) {
            log.warn("Failed to resolve dynamic field id. table:{} id:{}", tableName, id);
            return null;
        }
    }

    private List<String> resolveSkillIdsToNames(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) return List.of();
        String[] ids = rawValue.replace("[", "").replace("]", "").split(",");
        List<String> names = new ArrayList<>();
        for (String id : ids) {
            if (id.trim().isEmpty() || !id.trim().matches("\\d+")) continue;
            subSkillRepository.findById(Long.parseLong(id.trim())).ifPresent(subSkill -> names.add(subSkill.getName()));
        }
        return names;
    }
}
