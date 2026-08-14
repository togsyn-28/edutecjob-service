package com.togsyn.tech.service;

import com.togsyn.tech.dto.AdzunaJobDTO;
import com.togsyn.tech.dto.AdzunaResponseDTO;
import com.togsyn.tech.dto.JobSearchResponseDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class AdzunaService {

    @Value("${adzuna.app.id}")
    private String appId;

    @Value("${adzuna.app.key}")
    private String appKey;

    @Value("${adzuna.base.url}")
    private String baseUrl;

    private RestTemplate restTemplate =
            new RestTemplate();
    public AdzunaService(RestTemplateBuilder builder) {
        this.restTemplate = builder
                .connectTimeout(Duration.ofSeconds(3))
                .readTimeout(Duration.ofSeconds(5))
                .build();
    }

    /*
     * Maps EduTecJob's own category names (the `skill_name` on our
     * `skills` table) to Adzuna's job category tags, so external jobs
     * shown alongside our own listings are actually relevant to the
     * category the user belongs to / is browsing, instead of a generic
     * "jobs" keyword search.
     *
     * Reference: https://developer.adzuna.com/docs/categories
     * (tags are stable across countries, confirmed against both the
     * UK and India category listings as of 2026).
     *
     * NOTE: Adzuna's taxonomy has no "Government" category (closest
     * options are Admin / Other-General, neither of which is an honest
     * match), so "Government" is intentionally left unmapped below.
     * When a category doesn't resolve to a tag, getAllJobs() simply
     * skips the Adzuna category filter for that request instead of
     * guessing — external results fall back to a plain keyword search.
     */
    private static final Map<String, String> CATEGORY_TAG_MAP = Map.ofEntries(
            Map.entry("IT & Software", "it-jobs"),
            Map.entry("Driver & Logistics", "logistics-warehouse-jobs"),
            Map.entry("Healthcare", "healthcare-nursing-jobs"),
            Map.entry("Education", "teaching-jobs"),
            Map.entry("Manufacturing", "manufacturing-jobs"),
            Map.entry("Sales & Marketing", "sales-jobs"),
            Map.entry("Finance", "accounting-finance-jobs"),
            Map.entry("Hospitality", "hospitality-catering-jobs")
    );

    public String resolveCategoryTag(String skillName) {

        if (skillName == null) {
            return null;
        }

        return CATEGORY_TAG_MAP.get(skillName.trim());
    }

    public AdzunaResponseDTO searchJobs(
            String keyword,
            String location,
            String categoryTag) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl + "/1")
                .queryParam("app_id", appId)
                .queryParam("app_key", appKey)
                .queryParam("what", keyword)
                .queryParam("where", location)
                .queryParam("max_days_old", 7)
                .queryParam("salary_min", 80000)
                .queryParam("salary_max", 5000000)
                .queryParam("full_time", 1)
                .queryParam("sort_by", "date");

        if (categoryTag != null && !categoryTag.isBlank()) {
            builder.queryParam("category", categoryTag);
        }

        return restTemplate.getForObject(
                builder.build().toUri(),
                AdzunaResponseDTO.class
        );
    }
    public List<JobSearchResponseDTO> getJobs(
            String keyword,
            String location,
            String categoryTag) {

        AdzunaResponseDTO response =
                searchJobs(keyword, location, categoryTag);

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