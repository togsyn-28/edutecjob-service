package com.togsyn.tech.service;

import com.togsyn.tech.dto.AdzunaJobDTO;
import com.togsyn.tech.dto.AdzunaResponseDTO;
import com.togsyn.tech.dto.JobSearchResponseDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.List;

@Service
public class AdzunaService {

    @Value("${adzuna.app.id}")
    private String appId;

    @Value("${adzuna.app.key}")
    private String appKey;

    @Value("${adzuna.base.url}")
    private String baseUrl;

    private final RestTemplate restTemplate =
            new RestTemplate();

    public AdzunaResponseDTO searchJobs(
            String keyword,
            String location) {

        String url = String.format(
                "%s/1?app_id=%s"
                        + "&app_key=%s"
                        + "&what=%s"
                        + "&where=%s"
                        + "&max_days_old=7"
                        + "&salary_min=80000"
                        + "&salary_max=5000000"
                        + "&full_time=1"
                        + "&sort_by=date",
                baseUrl,
                appId,
                appKey,
                keyword,
                location
        );


        return restTemplate.getForObject(
                url,
                AdzunaResponseDTO.class
        );
    }
    public List<JobSearchResponseDTO> getJobs(
            String keyword,
            String location) {

        AdzunaResponseDTO response =
                searchJobs(keyword, location);

        if (response == null ||
                response.getResults() == null) {

            return List.of();
        }

        return response.getResults()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private JobSearchResponseDTO mapToResponse(
            AdzunaJobDTO job) {

        JobSearchResponseDTO dto =
                new JobSearchResponseDTO();

        dto.setJobId(job.getId());

        dto.setTitle(job.getTitle());

        dto.setCompanyName(
                job.getCompany() != null
                        ? job.getCompany().getDisplayName()
                        : null);

        dto.setLocation(
                job.getLocation() != null
                        ? job.getLocation().getDisplayName()
                        : null);
        if (job.getCreated() != null) {

            dto.setCreatedAt(
                    java.time.OffsetDateTime
                            .parse(job.getCreated())
                            .toLocalDateTime()
            );

        }

        dto.setDescription(
                job.getDescription());

        dto.setMinSalary(
                job.getSalaryMin() != null
                        ? BigDecimal.valueOf(job.getSalaryMin())
                        : null);

        dto.setMaxSalary(
                job.getSalaryMax() != null
                        ? BigDecimal.valueOf(job.getSalaryMax())
                        : null);

        dto.setEmploymentType(
                job.getContractTime());

        dto.setApplyUrl(
                job.getRedirectUrl());

        dto.setSource("ADZUNA");

        dto.setExternalJob(true);

        return dto;
    }
}