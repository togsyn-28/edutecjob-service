package com.togsyn.tech.service;

import com.togsyn.tech.dto.JobSearchResponseDTO;
import com.togsyn.tech.dto.LeverCategoriesDTO;
import com.togsyn.tech.dto.LeverJobDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeverServiceTest {

    @Mock private RestTemplateBuilder restTemplateBuilder;
    @Mock private RestTemplate restTemplate;
    private LeverService service;

    @BeforeEach
    void setUp() {
        when(restTemplateBuilder.connectTimeout(any())).thenReturn(restTemplateBuilder);
        when(restTemplateBuilder.readTimeout(any())).thenReturn(restTemplateBuilder);
        when(restTemplateBuilder.build()).thenReturn(restTemplate);
        service = new LeverService(restTemplateBuilder);
    }

    private LeverJobDTO job(String id, String text, String location, String commitment, Long createdAt, String hostedUrl) {
        LeverJobDTO job = new LeverJobDTO();
        job.setId(id);
        job.setText(text);
        job.setHostedUrl(hostedUrl);
        job.setCreatedAt(createdAt);
        LeverCategoriesDTO categories = new LeverCategoriesDTO();
        categories.setLocation(location);
        categories.setCommitment(commitment);
        job.setCategories(categories);
        return job;
    }

    private void stubAllCompaniesWith(LeverJobDTO... jobs) {
        when(restTemplate.getForObject(anyString(), eq(LeverJobDTO[].class))).thenReturn(jobs);
    }

    @Test
    void getJobs_mapsRealCompanyResponse_toJobSearchResponseDTO() {
        stubAllCompaniesWith(job("6ed76ce8-4156-4b60-b120-403538bd66cd", "Administrative Business Partner",
                "Singapore, Singapore", "Full-time", 1786469891368L,
                "https://jobs.lever.co/palantir/6ed76ce8-4156-4b60-b120-403538bd66cd"));

        JobSearchResponseDTO dto = service.getJobs().get(0);

        assertThat(dto.getJobId()).isEqualTo("LV-6ed76ce8-4156-4b60-b120-403538bd66cd");
        assertThat(dto.getTitle()).isEqualTo("Administrative Business Partner");
        assertThat(dto.getCompanyName()).isIn("Palantir", "Spotify");
        assertThat(dto.getLocation()).containsExactly("Singapore, Singapore");
        assertThat(dto.getEmploymentType()).containsExactly("Full-time");
        assertThat(dto.getApplyUrl()).isEqualTo("https://jobs.lever.co/palantir/6ed76ce8-4156-4b60-b120-403538bd66cd");
        assertThat(dto.getSource()).isEqualTo("LEVER");
        assertThat(dto.getExternalJob()).isTrue();
        assertThat(dto.getCreatedAt()).isEqualTo(
                LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(1786469891368L), java.time.ZoneOffset.UTC));
    }

    @Test
    void getJobs_queriesEveryConfiguredCompany() {
        stubAllCompaniesWith(job("1", "Engineer", "Remote", "Full-time", null, "https://example.com"));

        List<JobSearchResponseDTO> result = service.getJobs();

        assertThat(result).hasSize(2); // palantir + spotify, both stubbed identically
    }

    @Test
    void getJobs_oneCompanyFailing_doesNotBreakTheOthers() {
        when(restTemplate.getForObject(anyString(), eq(LeverJobDTO[].class)))
                .thenThrow(new RestClientException("posting not found"));

        List<JobSearchResponseDTO> result = service.getJobs();

        assertThat(result).isEmpty();
    }

    @Test
    void getJobs_blankLocationAndCommitment_handledGracefully() {
        stubAllCompaniesWith(job("1", "Remote Role", "", "", null, "https://example.com"));

        JobSearchResponseDTO dto = service.getJobs().get(0);

        assertThat(dto.getLocation()).isEmpty();
        assertThat(dto.getEmploymentType()).isEmpty();
        assertThat(dto.getCreatedAt()).isNull();
    }
}
