package com.togsyn.tech.service;

import com.togsyn.tech.dto.GreenhouseJobDTO;
import com.togsyn.tech.dto.GreenhouseLocationDTO;
import com.togsyn.tech.dto.GreenhouseResponseDTO;
import com.togsyn.tech.dto.JobSearchResponseDTO;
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
class GreenhouseServiceTest {

    @Mock private RestTemplateBuilder restTemplateBuilder;
    @Mock private RestTemplate restTemplate;
    private GreenhouseService service;

    @BeforeEach
    void setUp() {
        when(restTemplateBuilder.connectTimeout(any())).thenReturn(restTemplateBuilder);
        when(restTemplateBuilder.readTimeout(any())).thenReturn(restTemplateBuilder);
        when(restTemplateBuilder.build()).thenReturn(restTemplate);
        service = new GreenhouseService(restTemplateBuilder);
    }

    private GreenhouseJobDTO job(Long id, String title, String companyName, String locationName, String updatedAt, String url) {
        GreenhouseJobDTO job = new GreenhouseJobDTO();
        job.setId(id);
        job.setTitle(title);
        job.setCompanyName(companyName);
        job.setAbsoluteUrl(url);
        job.setUpdatedAt(updatedAt);
        if (locationName != null) {
            GreenhouseLocationDTO loc = new GreenhouseLocationDTO();
            loc.setName(locationName);
            job.setLocation(loc);
        }
        return job;
    }

    /** Every configured company token returns the same single-job response -- the
     *  per-company loop behavior itself (one call per token) isn't what's under test here. */
    private void stubAllCompaniesWith(GreenhouseJobDTO... jobs) {
        GreenhouseResponseDTO response = new GreenhouseResponseDTO();
        response.setJobs(List.of(jobs));
        when(restTemplate.getForObject(anyString(), eq(GreenhouseResponseDTO.class))).thenReturn(response);
    }

    @Test
    void getJobs_mapsRealCompanyResponse_toJobSearchResponseDTO() {
        stubAllCompaniesWith(job(8172487L, "Abuse Investigator", "Stripe", "Dublin",
                "2026-10-07T19:02:27-04:00", "https://stripe.com/jobs/search?gh_jid=8172487"));

        JobSearchResponseDTO dto = service.getJobs().get(0);

        assertThat(dto.getJobId()).isEqualTo("GH-8172487");
        assertThat(dto.getTitle()).isEqualTo("Abuse Investigator");
        assertThat(dto.getCompanyName()).isEqualTo("Stripe");
        assertThat(dto.getLocation()).containsExactly("Dublin");
        assertThat(dto.getApplyUrl()).isEqualTo("https://stripe.com/jobs/search?gh_jid=8172487");
        assertThat(dto.getSource()).isEqualTo("GREENHOUSE");
        assertThat(dto.getExternalJob()).isTrue();
        assertThat(dto.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 10, 7, 19, 2, 27));
    }

    @Test
    void getJobs_queriesEveryConfiguredCompany_notJustOne() {
        stubAllCompaniesWith(job(1L, "Engineer", "Acme", "Remote", null, "https://example.com/apply"));

        List<JobSearchResponseDTO> result = service.getJobs();

        // One result per configured company token (all stubbed identically).
        assertThat(result.size()).isGreaterThan(10);
    }

    @Test
    void getJobs_fallsBackToCapitalizedToken_whenCompanyNameIsNull() {
        stubAllCompaniesWith(job(1L, "Engineer", null, "Remote", null, "https://example.com/apply"));

        List<JobSearchResponseDTO> result = service.getJobs();

        // Every result falls back to its own token (Stripe, Airbnb, ...) --
        // none should be left null/blank just because company_name was.
        assertThat(result).allSatisfy(dto -> assertThat(dto.getCompanyName()).isNotBlank());
        assertThat(result).extracting(JobSearchResponseDTO::getCompanyName).contains("Stripe");
    }

    @Test
    void getJobs_oneCompanyFailing_doesNotBreakTheOthers() {
        when(restTemplate.getForObject(anyString(), eq(GreenhouseResponseDTO.class)))
                .thenThrow(new RestClientException("board not found"));

        List<JobSearchResponseDTO> result = service.getJobs();

        assertThat(result).isEmpty(); // all fail in this test, but no exception propagates
    }

    @Test
    void getJobs_unparseableUpdatedAt_leavesCreatedAtNull() {
        stubAllCompaniesWith(job(1L, "Engineer", "Acme", "Remote", "not-a-date", "https://example.com/apply"));

        JobSearchResponseDTO dto = service.getJobs().get(0);

        assertThat(dto.getCreatedAt()).isNull();
    }
}
