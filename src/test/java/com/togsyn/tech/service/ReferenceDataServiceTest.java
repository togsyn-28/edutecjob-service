package com.togsyn.tech.service;

import com.togsyn.tech.dto.MasterValueRequest;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferenceDataServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private CategoryFieldRepository categoryFieldRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private NoticePeriodRepository noticePeriodRepository;
    @Mock
    private LicenseTypeRepository licenseTypeRepository;
    @Mock
    private VehicleTypeRepository vehicleTypeRepository;
    @Mock
    private MedicalQualificationRepository medicalQualificationRepository;
    @Mock
    private MedicalSpecializationRepository medicalSpecializationRepository;
    @Mock
    private MachineExpertiseRepository machineExpertiseRepository;
    @Mock
    private QualityStandardRepository qualityStandardRepository;
    @Mock
    private SafetyCertificationRepository safetyCertificationRepository;
    @Mock
    private ProductionLineTypeRepository productionLineTypeRepository;
    @Mock
    private SalesDomainExpertiseRepository salesDomainExpertiseRepository;
    @Mock
    private MarketingToolRepository marketingToolRepository;
    @Mock
    private PreferredSalesTypeRepository preferredSalesTypeRepository;
    @Mock
    private FinanceDomainExpertiseRepository financeDomainExpertiseRepository;
    @Mock
    private FinanceCertificationsRepository financeCertificationsRepository;
    @Mock
    private FinanceSoftwareRepository financeSoftwareRepository;
    @Mock
    private CompetitiveExamRepository competitiveExamRepository;
    @Mock
    private GovernmentJobCategoryRepository governmentJobCategoryRepository;
    @Mock
    private HospitalityDomainRepository hospitalityDomainRepository;
    @Mock
    private HospitalityCertificationRepository hospitalityCertificationRepository;
    private ReferenceDataService service;

    @BeforeEach
    void setUp() {
        service = new ReferenceDataService(jdbcTemplate, categoryFieldRepository, companyRepository, noticePeriodRepository, licenseTypeRepository, vehicleTypeRepository, medicalQualificationRepository, medicalSpecializationRepository, machineExpertiseRepository, qualityStandardRepository, safetyCertificationRepository, productionLineTypeRepository, salesDomainExpertiseRepository, marketingToolRepository, preferredSalesTypeRepository, financeDomainExpertiseRepository, financeCertificationsRepository, financeSoftwareRepository, competitiveExamRepository, governmentJobCategoryRepository, hospitalityDomainRepository, hospitalityCertificationRepository);
        ReflectionTestUtils.setField(service, "jdbcTemplate", jdbcTemplate);
        ReflectionTestUtils.setField(service, "categoryFieldRepository", categoryFieldRepository);
        ReflectionTestUtils.setField(service, "companyRepository", companyRepository);
        ReflectionTestUtils.setField(service, "noticePeriodRepository", noticePeriodRepository);
        ReflectionTestUtils.setField(service, "licenseTypeRepository", licenseTypeRepository);
        ReflectionTestUtils.setField(service, "vehicleTypeRepository", vehicleTypeRepository);
        ReflectionTestUtils.setField(service, "medicalQualificationRepository", medicalQualificationRepository);
        ReflectionTestUtils.setField(service, "medicalSpecializationRepository", medicalSpecializationRepository);
        ReflectionTestUtils.setField(service, "machineExpertiseRepository", machineExpertiseRepository);
        ReflectionTestUtils.setField(service, "qualityStandardRepository", qualityStandardRepository);
        ReflectionTestUtils.setField(service, "safetyCertificationRepository", safetyCertificationRepository);
        ReflectionTestUtils.setField(service, "productionLineTypeRepository", productionLineTypeRepository);
        ReflectionTestUtils.setField(service, "salesDomainExpertiseRepository", salesDomainExpertiseRepository);
        ReflectionTestUtils.setField(service, "marketingToolRepository", marketingToolRepository);
        ReflectionTestUtils.setField(service, "preferredSalesTypeRepository", preferredSalesTypeRepository);
        ReflectionTestUtils.setField(service, "financeDomainExpertiseRepository", financeDomainExpertiseRepository);
        ReflectionTestUtils.setField(service, "financeCertificationsRepository", financeCertificationsRepository);
        ReflectionTestUtils.setField(service, "financeSoftwareRepository", financeSoftwareRepository);
        ReflectionTestUtils.setField(service, "competitiveExamRepository", competitiveExamRepository);
        ReflectionTestUtils.setField(service, "governmentJobCategoryRepository", governmentJobCategoryRepository);
        ReflectionTestUtils.setField(service, "hospitalityDomainRepository", hospitalityDomainRepository);
        ReflectionTestUtils.setField(service, "hospitalityCertificationRepository", hospitalityCertificationRepository);
    }

    @Test
    void getCategoryFields_ShouldReturnFieldsForSkill() {
        when(categoryFieldRepository.findBySkillId(5L)).thenReturn(List.of(new CategoryField()));
        assertThat(service.getCategoryFields(5L)).hasSize(1);
    }

    @Test
    void getRecruiterCategoryFields_ShouldReturnFilteredFields() {
        when(categoryFieldRepository.findBySkillIdAndRecruiterVisibleTrue(5L)).thenReturn(List.of(new CategoryField()));
        assertThat(service.getRecruiterCategoryFields(5L)).hasSize(1);
    }

    @Test
    void getCompanies_ShouldReturnAll_WhenNoSkillIdGiven() {
        when(companyRepository.findAll()).thenReturn(List.of(new Company()));
        assertThat(service.getCompanies(null)).hasSize(1);
    }

    @Test
    void getCompanies_ShouldReturnScopedToCategory_WhenSkillIdGiven() {
        when(companyRepository.findBySkillIdOrSkillIdIsNull(7L)).thenReturn(List.of(new Company()));
        assertThat(service.getCompanies(7L)).hasSize(1);
    }

    @Test
    void createCompany_ShouldTagNewCompanyWithSkillId() {
        when(companyRepository.findByCompanyNameIgnoreCase("Apollo Hospitals")).thenReturn(Optional.empty());
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));
        Company result = service.createCompany("Apollo Hospitals", 7L);
        assertThat(result.getSkillId()).isEqualTo(7L);
        assertThat(result.getCompanyName()).isEqualTo("Apollo Hospitals");
    }

    @Test
    void createCompany_ShouldReuseExisting_AndLeaveItsSkillIdUnchanged() {
        Company existing = new Company();
        existing.setCompanyName("Apollo Hospitals");
        existing.setSkillId(7L);
        when(companyRepository.findByCompanyNameIgnoreCase("Apollo Hospitals")).thenReturn(Optional.of(existing));
        Company result = service.createCompany("Apollo Hospitals", 10L);
        assertThat(result).isSameAs(existing);
        assertThat(result.getSkillId()).isEqualTo(7L);
        verify(companyRepository, never()).save(any());
    }

    @Test
    void getNoticePeriods_ShouldReturnAll() {
        when(noticePeriodRepository.findAll()).thenReturn(List.of(new NoticePeriod()));
        assertThat(service.getNoticePeriods()).hasSize(1);
    }

    @Test
    void getLicenseTypes_ShouldReturnAll() {
        when(licenseTypeRepository.findAll()).thenReturn(List.of(new LicenseType()));
        assertThat(service.getLicenseTypes()).hasSize(1);
    }

    @Test
    void getVehicleTypes_ShouldReturnAll() {
        when(vehicleTypeRepository.findAll()).thenReturn(List.of(new VehicleType()));
        assertThat(service.getVehicleTypes()).hasSize(1);
    }

    @Test
    void getMedicalQualifications_ShouldReturnAll() {
        when(medicalQualificationRepository.findAll()).thenReturn(List.of(new MedicalQualification()));
        assertThat(service.getMedicalQualifications()).hasSize(1);
    }

    @Test
    void getMedicalSecialization_ShouldReturnAll() {
        when(medicalSpecializationRepository.findAll()).thenReturn(List.of(new MedicalSpecialization()));
        assertThat(service.getMedicalSecialization()).hasSize(1);
    }

    @Test
    void getMachineExpertise_ShouldReturnAll() {
        when(machineExpertiseRepository.findAll()).thenReturn(List.of(new MachineExpertise()));
        assertThat(service.getMachineExpertise()).hasSize(1);
    }

    @Test
    void getQualityStandards_ShouldReturnAll() {
        when(qualityStandardRepository.findAll()).thenReturn(List.of(new QualityStandard()));
        assertThat(service.getQualityStandards()).hasSize(1);
    }

    @Test
    void getSafetyCertifications_ShouldReturnAll() {
        when(safetyCertificationRepository.findAll()).thenReturn(List.of(new SafetyCertification()));
        assertThat(service.getSafetyCertifications()).hasSize(1);
    }

    @Test
    void getProductionLineTypes_ShouldReturnAll() {
        when(productionLineTypeRepository.findAll()).thenReturn(List.of(new ProductionLineType()));
        assertThat(service.getProductionLineTypes()).hasSize(1);
    }

    @Test
    void getSalesDomainExpertise_ShouldReturnAll() {
        when(salesDomainExpertiseRepository.findAll()).thenReturn(List.of(new SalesDomainExpertise()));
        assertThat(service.getSalesDomainExpertise()).hasSize(1);
    }

    @Test
    void getMarketingTools_ShouldReturnAll() {
        when(marketingToolRepository.findAll()).thenReturn(List.of(new MarketingTool()));
        assertThat(service.getMarketingTools()).hasSize(1);
    }

    @Test
    void getPreferredSalesTypes_ShouldReturnAll() {
        when(preferredSalesTypeRepository.findAll()).thenReturn(List.of(new PreferredSalesType()));
        assertThat(service.getPreferredSalesTypes()).hasSize(1);
    }

    @Test
    void getFinanceDomainExpertise_ShouldReturnAll() {
        when(financeDomainExpertiseRepository.findAll()).thenReturn(List.of(new FinanceDomainExpertise()));
        assertThat(service.getFinanceDomainExpertise()).hasSize(1);
    }

    @Test
    void getFinanceCertifications_ShouldReturnAll() {
        when(financeCertificationsRepository.findAll()).thenReturn(List.of(new FinanceCertifications()));
        assertThat(service.getFinanceCertifications()).hasSize(1);
    }

    @Test
    void getFinanceSoftware_ShouldReturnAll() {
        when(financeSoftwareRepository.findAll()).thenReturn(List.of(new FinanceSoftware()));
        assertThat(service.getFinanceSoftware()).hasSize(1);
    }

    @Test
    void getCompetitiveExams_ShouldReturnAll() {
        when(competitiveExamRepository.findAll()).thenReturn(List.of(new CompetitiveExams()));
        assertThat(service.getCompetitiveExams()).hasSize(1);
    }

    @Test
    void getGovernmentJobCategories_ShouldReturnAll() {
        when(governmentJobCategoryRepository.findAll()).thenReturn(List.of(new GovernmentJobCategory()));
        assertThat(service.getGovernmentJobCategories()).hasSize(1);
    }

    @Test
    void getHospitalityDomain_ShouldReturnAll() {
        when(hospitalityDomainRepository.findAll()).thenReturn(List.of(new HospitalityDomain()));
        assertThat(service.getHospitalityDomain()).hasSize(1);
    }

    @Test
    void getHospitalityCertifications_ShouldReturnAll() {
        when(hospitalityCertificationRepository.findAll()).thenReturn(List.of(new HospitalityCertification()));
        assertThat(service.getHospitalityCertifications()).hasSize(1);
    }

    @Test
    void createMasterValue_ShouldReturnExistingId_WhenValueAlreadyExists() {
        MasterValueRequest request = new MasterValueRequest();
        request.setType("companies");
        request.setValue("Acme Corp");
        when(jdbcTemplate.queryForList(anyString(), eq(Long.class), eq("Acme Corp"))).thenReturn(List.of(10L));
        Map<String, Object> result = service.createMasterValue(request);
        assertThat(result.get("id")).isEqualTo(10L);
        verify(jdbcTemplate, never()).update(anyString(), any(Object.class));
    }

    @Test
    void createMasterValue_ShouldInsertAndReturnNewId_WhenValueDoesNotExist() {
        MasterValueRequest request = new MasterValueRequest();
        request.setType("companies");
        request.setValue("New Corp");
        when(jdbcTemplate.queryForList(anyString(), eq(Long.class), eq("New Corp"))).thenReturn(List.of()).thenReturn(List.of()); // not used again, but keep contract simple
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), eq("New Corp"))).thenReturn(25L);
        Map<String, Object> result = service.createMasterValue(request);
        assertThat(result.get("id")).isEqualTo(25L);
        verify(jdbcTemplate).update(anyString(), eq("New Corp"));
    }

    @Test
    void createMasterValue_ShouldThrowRuntimeException_WhenTypeInvalid() {
        MasterValueRequest request = new MasterValueRequest();
        request.setType("unknown-type");
        request.setValue("value");
        assertThrows(RuntimeException.class, () -> service.createMasterValue(request));
        verifyNoInteractions(jdbcTemplate);
    }
}
