package com.togsyn.tech.service;

import com.togsyn.tech.dto.JobSearchResponseDTO;
import com.togsyn.tech.dto.JoobleJobDTO;
import com.togsyn.tech.dto.JoobleResponseDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JoobleServiceTest {

    @Mock
    private RestTemplateBuilder restTemplateBuilder;
    @Mock
    private RestTemplate restTemplate;
    private JoobleService joobleService;
    private static final String API_KEY = "test-jooble-key";
    private static final String BASE_URL = "https://jooble.org/api";

    @BeforeEach
    void setUp() {
        when(restTemplateBuilder.connectTimeout(any())).thenReturn(restTemplateBuilder);
        when(restTemplateBuilder.readTimeout(any())).thenReturn(restTemplateBuilder);
        when(restTemplateBuilder.build()).thenReturn(restTemplate);
        joobleService = new JoobleService(restTemplateBuilder);
        ReflectionTestUtils.setField(joobleService, "apiKey", API_KEY);
        ReflectionTestUtils.setField(joobleService, "baseUrl", BASE_URL);
    }

    @SuppressWarnings("unchecked")
    private void stubExchange(JoobleResponseDTO body) {
        when(restTemplate.exchange(eq(BASE_URL + "/" + API_KEY), eq(HttpMethod.POST), any(HttpEntity.class), eq(JoobleResponseDTO.class)))
                .thenReturn(ResponseEntity.ok(body));
    }

    @Test
    void searchJobs_PostsKeywordsAndLocation_ToCorrectUrl() {
        stubExchange(new JoobleResponseDTO());

        joobleService.searchJobs("electrician", "Hyderabad");

        ArgumentCaptor<HttpEntity<Map<String, String>>> captor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq(BASE_URL + "/" + API_KEY), eq(HttpMethod.POST), captor.capture(), eq(JoobleResponseDTO.class));
        assertThat(captor.getValue().getBody()).containsEntry("keywords", "electrician").containsEntry("location", "Hyderabad");
    }

    @Test
    void getJobs_ShouldReturnEmptyList_WhenResponseIsNull() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(JoobleResponseDTO.class)))
                .thenReturn(ResponseEntity.ok(null));

        List<JobSearchResponseDTO> result = joobleService.getJobs("jobs", "India");

        assertThat(result).isEmpty();
    }

    @Test
    void getJobs_ShouldReturnEmptyList_WhenJobsListIsNull() {
        stubExchange(new JoobleResponseDTO());

        List<JobSearchResponseDTO> result = joobleService.getJobs("jobs", "India");

        assertThat(result).isEmpty();
    }

    @Test
    void getJobs_ShouldMapResultsToJobSearchResponseDTO() {
        JoobleJobDTO job = new JoobleJobDTO();
        job.setId(-3334195842710461642L); // Jooble ids are seen negative in practice
        job.setTitle("Diesel Technician");
        job.setCompany("Summit Drilling");
        job.setLocation("Hyderabad, India");
        job.setSnippet("Job description snippet");
        job.setSalary("$28 - $33 per hour");
        job.setType("Full-time");
        job.setLink("https://jooble.org/jdp/-3334195842710461642");
        job.setUpdated("2026-09-30T00:00:00.0000000");
        JoobleResponseDTO response = new JoobleResponseDTO();
        response.setJobs(List.of(job));
        stubExchange(response);

        List<JobSearchResponseDTO> result = joobleService.getJobs("diesel technician", "Hyderabad");

        assertThat(result).hasSize(1);
        JobSearchResponseDTO dto = result.get(0);
        assertThat(dto.getJobId()).isEqualTo("-3334195842710461642");
        assertThat(dto.getTitle()).isEqualTo("Diesel Technician");
        assertThat(dto.getCompanyName()).isEqualTo("Summit Drilling");
        assertThat(dto.getLocation()).containsExactly("Hyderabad, India");
        assertThat(dto.getDescription()).isEqualTo("Job description snippet");
        assertThat(dto.getEmploymentType()).containsExactly("Full-time");
        assertThat(dto.getApplyUrl()).isEqualTo("https://jooble.org/jdp/-3334195842710461642");
        assertThat(dto.getSource()).isEqualTo("JOOBLE");
        assertThat(dto.getExternalJob()).isTrue();
        assertThat(dto.getCreatedAt()).isEqualTo(java.time.LocalDateTime.of(2026, 9, 30, 0, 0, 0));
    }

    @Test
    void getJobs_ShouldLeaveSalaryUnset_SinceItsFreeTextNotStructured() {
        JoobleJobDTO job = new JoobleJobDTO();
        job.setId(1L);
        job.setTitle("Some Role");
        job.setSalary("$25 - $30 per hour");
        JoobleResponseDTO response = new JoobleResponseDTO();
        response.setJobs(List.of(job));
        stubExchange(response);

        JobSearchResponseDTO dto = joobleService.getJobs("role", "India").get(0);

        assertThat(dto.getMinSalary()).isNull();
        assertThat(dto.getMaxSalary()).isNull();
    }

    @Test
    void getJobs_ShouldLeaveCreatedAtNull_WhenUpdatedFieldIsUnparseable() {
        JoobleJobDTO job = new JoobleJobDTO();
        job.setId(1L);
        job.setTitle("Some Role");
        job.setUpdated("not-a-real-date");
        JoobleResponseDTO response = new JoobleResponseDTO();
        response.setJobs(List.of(job));
        stubExchange(response);

        JobSearchResponseDTO dto = joobleService.getJobs("role", "India").get(0);

        assertThat(dto.getCreatedAt()).isNull();
    }

    @Test
    void getJobs_ShouldHandleBlankLocationAndType_Gracefully() {
        JoobleJobDTO job = new JoobleJobDTO();
        job.setId(1L);
        job.setTitle("Remote Role");
        job.setLocation("");
        job.setType("");
        JoobleResponseDTO response = new JoobleResponseDTO();
        response.setJobs(List.of(job));
        stubExchange(response);

        JobSearchResponseDTO dto = joobleService.getJobs("remote", "Anywhere").get(0);

        assertThat(dto.getLocation()).isEmpty();
        assertThat(dto.getEmploymentType()).isEmpty();
    }
}
