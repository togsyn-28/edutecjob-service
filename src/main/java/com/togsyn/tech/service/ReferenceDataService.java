package com.togsyn.tech.service;

import com.togsyn.tech.config.MasterConfig;
import com.togsyn.tech.dto.MasterValueRequest;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferenceDataService {

    private final JdbcTemplate jdbcTemplate;
    private final CategoryFieldRepository categoryFieldRepository;
    private final CompanyRepository companyRepository;
    private final NoticePeriodRepository noticePeriodRepository;
    private final LicenseTypeRepository licenseTypeRepository;
    private final VehicleTypeRepository vehicleTypeRepository;
    private final MedicalQualificationRepository medicalQualificationRepository;
    private final MedicalSpecializationRepository medicalSpecializationRepository;
    private final MachineExpertiseRepository machineExpertiseRepository;
    private final QualityStandardRepository qualityStandardRepository;
    private final SafetyCertificationRepository safetyCertificationRepository;
    private final ProductionLineTypeRepository productionLineTypeRepository;
    private final SalesDomainExpertiseRepository salesDomainExpertiseRepository;
    private final MarketingToolRepository marketingToolRepository;
    private final PreferredSalesTypeRepository preferredSalesTypeRepository;
    private final FinanceDomainExpertiseRepository financeDomainExpertiseRepository;
    private final FinanceCertificationsRepository financeCertificationsRepository;
    private final FinanceSoftwareRepository financeSoftwareRepository;
    private final CompetitiveExamRepository competitiveExamRepository;
    private final GovernmentJobCategoryRepository governmentJobCategoryRepository;
    private final HospitalityDomainRepository hospitalityDomainRepository;
    private final HospitalityCertificationRepository hospitalityCertificationRepository;

    public List<CategoryField> getCategoryFields(Long skillId) {
        log.debug("Fetching category fields :: skillId={}", skillId);
        List<CategoryField> fields = categoryFieldRepository.findBySkillId(skillId);
        log.debug("Category fields fetched :: skillId={} count={}", skillId, fields.size());
        return fields;
    }

    public List<CategoryField> getRecruiterCategoryFields(Long skillId) {
        log.debug("Fetching recruiter-visible category fields :: skillId={}", skillId);
        return categoryFieldRepository.findBySkillIdAndRecruiterVisibleTrue(skillId);
    }

    // Companies scoped to the requested category (plus the universal
    // "Other" row) — null skillId falls back to the full list, for callers
    // that haven't picked a category yet.
    public List<Company> getCompanies(Long skillId) {
        log.debug("Fetching companies :: skillId={}", skillId);
        return skillId == null
                ? companyRepository.findAll()
                : companyRepository.findBySkillIdOrSkillIdIsNull(skillId);
    }

    /**
     * Reuses an existing company (case-insensitive match) instead of
     * creating a duplicate master-data row every time a different recruiter
     * types the same new company name. New rows are tagged with the
     * category they were created under; an existing match's category is
     * left as-is (the same real employer can legitimately be reused across
     * categories, e.g. a hospital chain also hiring for IT roles).
     */
    public Company createCompany(String companyName, Long skillId) {
        String trimmed = companyName == null ? "" : companyName.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Company name is required");
        }
        return companyRepository.findByCompanyNameIgnoreCase(trimmed)
                .orElseGet(() -> {
                    log.info("Creating new company master-data row :: name={} skillId={}", trimmed, skillId);
                    Company company = new Company();
                    company.setCompanyName(trimmed);
                    company.setActive(true);
                    company.setSkillId(skillId);
                    return companyRepository.save(company);
                });
    }

    public List<NoticePeriod> getNoticePeriods() {
        log.debug("Fetching notice periods");
        return noticePeriodRepository.findAll();
    }

    public List<LicenseType> getLicenseTypes() {
        log.debug("Fetching license types");
        return licenseTypeRepository.findAll();
    }

    public List<VehicleType> getVehicleTypes() {
        log.debug("Fetching vehicle types");
        return vehicleTypeRepository.findAll();
    }

    public List<MedicalQualification> getMedicalQualifications() {
        log.debug("Fetching medical qualifications");
        return medicalQualificationRepository.findAll();
    }

    public List<MedicalSpecialization> getMedicalSecialization() {
        log.debug("Fetching medical specializations");
        return medicalSpecializationRepository.findAll();
    }

    public List<MachineExpertise> getMachineExpertise() {
        log.debug("Fetching machine expertise list");
        return machineExpertiseRepository.findAll();
    }

    public List<QualityStandard> getQualityStandards() {
        log.debug("Fetching quality standards list");
        return qualityStandardRepository.findAll();
    }

    public List<SafetyCertification> getSafetyCertifications() {
        log.debug("Fetching safety certifications list");
        return safetyCertificationRepository.findAll();
    }

    public List<ProductionLineType> getProductionLineTypes() {
        log.debug("Fetching production line types");
        return productionLineTypeRepository.findAll();
    }

    public List<SalesDomainExpertise> getSalesDomainExpertise() {
        log.debug("Fetching sales domain expertise");
        return salesDomainExpertiseRepository.findAll();
    }

    public List<MarketingTool> getMarketingTools() {
        log.debug("Fetching marketing tools");
        return marketingToolRepository.findAll();
    }

    public List<PreferredSalesType> getPreferredSalesTypes() {
        log.debug("Fetching preferred sales types");
        return preferredSalesTypeRepository.findAll();
    }

    public List<FinanceDomainExpertise> getFinanceDomainExpertise() {
        log.debug("Fetching finance domain expertise");
        return financeDomainExpertiseRepository.findAll();
    }

    public List<FinanceCertifications> getFinanceCertifications() {
        log.debug("Fetching finance certifications");
        return financeCertificationsRepository.findAll();
    }

    public List<FinanceSoftware> getFinanceSoftware() {
        log.debug("Fetching finance software list");
        return financeSoftwareRepository.findAll();
    }

    public List<CompetitiveExams> getCompetitiveExams() {
        log.debug("Fetching competitive exams");
        return competitiveExamRepository.findAll();
    }

    public List<GovernmentJobCategory> getGovernmentJobCategories() {
        log.debug("Fetching government job categories");
        return governmentJobCategoryRepository.findAll();
    }

    public List<HospitalityDomain> getHospitalityDomain() {
        log.debug("Fetching hospitality domains");
        return hospitalityDomainRepository.findAll();
    }

    public List<HospitalityCertification> getHospitalityCertifications() {
        log.debug("Fetching hospitality certifications");
        return hospitalityCertificationRepository.findAll();
    }

    private final Map<String, MasterConfig> MASTER_CONFIGS = Map.ofEntries(Map.entry("machineExpertise", new MasterConfig("machine_expertise", "expertise_name")), Map.entry("qualityStandards", new MasterConfig("quality_standards", "quality_standard_name")), Map.entry("safetyCertifications", new MasterConfig("safety_certifications", "safety_certification_name")), Map.entry("salesDomainExpertise", new MasterConfig("sales_domain_expertise", "sales_domain_name")), Map.entry("marketingTools", new MasterConfig("marketing_tools", "marketing_tool_name")), Map.entry("financeDomainExpertise", new MasterConfig("finance_domain_expertise", "finance_domain_name")), Map.entry("financeCertifications", new MasterConfig("finance_certifications", "finance_certification_name")), Map.entry("financeSoftware", new MasterConfig("finance_software", "finance_software_name")), Map.entry("competitiveExams", new MasterConfig("competitive_exams", "exam_name")), Map.entry("governmentJobCategories", new MasterConfig("government_job_category", "government_job_category_name")), Map.entry("hospitalityDomains", new MasterConfig("hospitality_domains", "hospitality_domain_name")), Map.entry("hospitalityCertifications", new MasterConfig("hospitality_certifications", "hospitality_certification_name")), Map.entry("companies", new MasterConfig("companies", "company_name")));

    public Map<String, Object> createMasterValue(MasterValueRequest request) {
        log.info("Creating master value :: type={} value={}", request.getType(), request.getValue());
        MasterConfig config = MASTER_CONFIGS.get(request.getType());
        if (config == null) {
            log.warn("Rejected master value creation :: unknown type={}", request.getType());
            throw new RuntimeException("Invalid master type");
        }
        String findSql = String.format("""
                select id
                from %s
                where lower(%s)=lower(?)
                """, config.getTableName(), config.getColumnName());
        List<Long> existingIds = jdbcTemplate.queryForList(findSql, Long.class, request.getValue());
        if (!existingIds.isEmpty()) {
            log.debug("Master value already exists :: type={} value={} id={}", request.getType(), request.getValue(), existingIds.get(0));
            return Map.of("id", existingIds.get(0));
        }
        String insertSql = String.format("""
                insert into %s(%s,active)
                values (?,true)
                """, config.getTableName(), config.getColumnName());
        jdbcTemplate.update(insertSql, request.getValue());
        Long id = jdbcTemplate.queryForObject(findSql, Long.class, request.getValue());
        log.info("Master value created successfully :: type={} value={} id={}", request.getType(), request.getValue(), id);
        return Map.of("id", id);
    }
}
