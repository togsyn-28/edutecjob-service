package com.togsyn.tech.service;

import com.togsyn.tech.dto.AdzunaJobDTO;
import com.togsyn.tech.dto.AdzunaResponseDTO;
import com.togsyn.tech.dto.CompanyDTO;
import com.togsyn.tech.dto.LocationDTO;
import com.togsyn.tech.dto.JobSearchResponseDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdzunaServiceTest {

    @Mock
    private RestTemplateBuilder restTemplateBuilder;
    @Mock
    private RestTemplate restTemplate;
    private AdzunaService adzunaService;
    private static final String APP_ID = "test-app-id";
    private static final String APP_KEY = "test-app-key";
    private static final String BASE_URL = "https://api.adzuna.com/v1/api/jobs/in/search";

    @BeforeEach
    void setUp() {
        when(restTemplateBuilder.connectTimeout(any())).thenReturn(restTemplateBuilder);
        when(restTemplateBuilder.readTimeout(any())).thenReturn(restTemplateBuilder);
        when(restTemplateBuilder.build()).thenReturn(restTemplate);
        adzunaService = new AdzunaService(restTemplateBuilder);
        ReflectionTestUtils.setField(adzunaService, "appId", APP_ID);
        ReflectionTestUtils.setField(adzunaService, "appKey", APP_KEY);
        ReflectionTestUtils.setField(adzunaService, "baseUrl", BASE_URL);
    }

    @Test
    void resolveCategoryTag_ShouldReturnMappedTag_ForKnownCategory() {
        assertThat(adzunaService.resolveCategoryTag("IT & Software")).isEqualTo("it-jobs");
        assertThat(adzunaService.resolveCategoryTag("Healthcare")).isEqualTo("healthcare-nursing-jobs");
    }

    @Test
    void resolveCategoryTag_ShouldReturnMappedTag_ForCategoriesAddedForBroaderCoverage() {
        // Confirmed live against Adzuna's actual India category taxonomy
        // (GET /v1/api/jobs/in/categories), not guessed.
        assertThat(adzunaService.resolveCategoryTag("Legal")).isEqualTo("legal-jobs");
        assertThat(adzunaService.resolveCategoryTag("Human Resources")).isEqualTo("hr-jobs");
        assertThat(adzunaService.resolveCategoryTag("Engineering")).isEqualTo("engineering-jobs");
        assertThat(adzunaService.resolveCategoryTag("Customer Support")).isEqualTo("customer-services-jobs");
        assertThat(adzunaService.resolveCategoryTag("Design & Creative")).isEqualTo("creative-design-jobs");
        assertThat(adzunaService.resolveCategoryTag("Administrative / Office Support")).isEqualTo("admin-jobs");
    }

    @Test
    void resolveCategoryTag_ShouldUseDifferentTags_ForSkilledTradesVsRealEstateConstruction() {
        // Both are construction-adjacent, but deliberately NOT mapped to
        // the same Adzuna tag -- otherwise filtering by either EduTecJob
        // category would return identical external results.
        assertThat(adzunaService.resolveCategoryTag("Skilled Trades")).isEqualTo("trade-construction-jobs");
        assertThat(adzunaService.resolveCategoryTag("Real Estate & Construction")).isEqualTo("property-jobs");
    }

    @Test
    void resolveCategoryTag_ShouldReturnNull_ForUnmappedCategory() {
        assertThat(adzunaService.resolveCategoryTag("Government")).isNull();
    }

    @Test
    void resolveCategoryTag_ShouldReturnNull_ForCategoriesWithNoHonestAdzunaMatch() {
        // Confirmed against the live category list -- forcing these onto
        // a nearest-sounding tag would silently exclude genuinely-matching
        // jobs rather than honestly falling back to an unfiltered search.
        assertThat(adzunaService.resolveCategoryTag("Language & Literature")).isNull();
        assertThat(adzunaService.resolveCategoryTag("Performing Arts & Music")).isNull();
        assertThat(adzunaService.resolveCategoryTag("Agriculture")).isNull();
        assertThat(adzunaService.resolveCategoryTag("Business")).isNull();
        assertThat(adzunaService.resolveCategoryTag("Soft Skills")).isNull();
    }

    @Test
    void resolveCategoryTag_ShouldReturnNull_ForUnknownCategory() {
        assertThat(adzunaService.resolveCategoryTag("Nonexistent Category")).isNull();
    }

    @Test
    void resolveCategoryTag_ShouldReturnNull_WhenSkillNameIsNull() {
        assertThat(adzunaService.resolveCategoryTag(null)).isNull();
    }

    @Test
    void resolveCategoryTag_ShouldTrimWhitespace() {
        assertThat(adzunaService.resolveCategoryTag("  IT & Software  ")).isEqualTo("it-jobs");
    }

    @Test
    void searchJobs_ShouldIncludeCategoryParam_WhenProvided() {
        when(restTemplate.getForObject(any(URI.class), eq(AdzunaResponseDTO.class))).thenReturn(new AdzunaResponseDTO());
        adzunaService.searchJobs("java developer", "Hyderabad", "it-jobs");
        ArgumentCaptor<URI> uriCaptor = ArgumentCaptor.forClass(URI.class);
        verify(restTemplate).getForObject(uriCaptor.capture(), eq(AdzunaResponseDTO.class));
        String uri = uriCaptor.getValue().toString();
        assertThat(uri).contains("app_id=" + APP_ID);
        assertThat(uri).contains("app_key=" + APP_KEY);
        assertThat(uri).contains("category=it-jobs");
        assertThat(uri).contains("sort_by=date");
    }

    @Test
    void searchJobs_ShouldOmitCategoryParam_WhenNullOrBlank() {
        when(restTemplate.getForObject(any(URI.class), eq(AdzunaResponseDTO.class))).thenReturn(new AdzunaResponseDTO());
        adzunaService.searchJobs("java developer", "Hyderabad", null);
        ArgumentCaptor<URI> uriCaptor = ArgumentCaptor.forClass(URI.class);
        verify(restTemplate).getForObject(uriCaptor.capture(), eq(AdzunaResponseDTO.class));
        assertThat(uriCaptor.getValue().toString()).doesNotContain("category=");
    }

    @Test
    void getJobs_ShouldReturnEmptyList_WhenResponseIsNull() {
        when(restTemplate.getForObject(any(URI.class), eq(AdzunaResponseDTO.class))).thenReturn(null);
        List<JobSearchResponseDTO> result = adzunaService.getJobs("java", "Hyderabad", null);
        assertThat(result).isEmpty();
    }

    @Test
    void getJobs_ShouldReturnEmptyList_WhenResultsIsNull() {
        AdzunaResponseDTO response = new AdzunaResponseDTO();
        when(restTemplate.getForObject(any(URI.class), eq(AdzunaResponseDTO.class))).thenReturn(response);
        List<JobSearchResponseDTO> result = adzunaService.getJobs("java", "Hyderabad", null);
        assertThat(result).isEmpty();
    }

    @Test
    void getJobs_ShouldMapResultsToJobSearchResponseDTO() {
        AdzunaJobDTO job = new AdzunaJobDTO();
        job.setId("adzuna-123");
        job.setTitle("Backend Engineer");
        job.setDescription("Build things");
        job.setSalaryMin(50000.0);
        job.setSalaryMax(90000.0);
        job.setContractTime("full_time");
        job.setRedirectUrl("https://adzuna.com/job/123");
        job.setCreated("2026-01-15T10:00:00Z");
        CompanyDTO company = new CompanyDTO();
        company.setDisplayName("Acme Corp");
        job.setCompany(company);
        LocationDTO location = new LocationDTO();
        location.setDisplayName("Hyderabad, India");
        job.setLocation(location);
        AdzunaResponseDTO response = new AdzunaResponseDTO();
        response.setResults(List.of(job));
        when(restTemplate.getForObject(any(URI.class), eq(AdzunaResponseDTO.class))).thenReturn(response);
        List<JobSearchResponseDTO> result = adzunaService.getJobs("backend", "Hyderabad", null);
        assertThat(result).hasSize(1);
        JobSearchResponseDTO dto = result.get(0);
        assertThat(dto.getJobId()).isEqualTo("adzuna-123");
        assertThat(dto.getTitle()).isEqualTo("Backend Engineer");
        assertThat(dto.getCompanyName()).isEqualTo("Acme Corp");
        assertThat(dto.getLocation()).containsExactly("Hyderabad, India");
        assertThat(dto.getSource()).isEqualTo("ADZUNA");
        assertThat(dto.getExternalJob()).isTrue();
        assertThat(dto.getMinSalary()).isEqualByComparingTo(java.math.BigDecimal.valueOf(50000.0));
    }

    @Test
    void getJobs_ShouldHandleNullCompanyAndLocation_Gracefully() {
        AdzunaJobDTO job = new AdzunaJobDTO();
        job.setId("adzuna-456");
        job.setTitle("Remote Role");
        AdzunaResponseDTO response = new AdzunaResponseDTO();
        response.setResults(List.of(job));
        when(restTemplate.getForObject(any(URI.class), eq(AdzunaResponseDTO.class))).thenReturn(response);
        List<JobSearchResponseDTO> result = adzunaService.getJobs("remote", "Anywhere", null);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCompanyName()).isNull();
        assertThat(result.get(0).getLocation()).isEmpty();
    }

    @Test
    void getJobs_ShouldLeaveCreatedAtNull_WhenCreatedFieldIsNull() {
        AdzunaJobDTO job = new AdzunaJobDTO();
        job.setId("adzuna-789");
        job.setTitle("No Date Role");
        AdzunaResponseDTO response = new AdzunaResponseDTO();
        response.setResults(List.of(job));
        when(restTemplate.getForObject(any(URI.class), eq(AdzunaResponseDTO.class))).thenReturn(response);
        List<JobSearchResponseDTO> result = adzunaService.getJobs("test", "test", null);
        assertThat(result.get(0).getCreatedAt()).isNull();
    }
}