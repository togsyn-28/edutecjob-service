package com.togsyn.tech.service;

import com.togsyn.tech.dto.JobSearchResponseDTO;
import com.togsyn.tech.dto.JoobleJobDTO;
import com.togsyn.tech.dto.JoobleResponseDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/*
 * Second external job source, alongside Adzuna -- same "in-house jobs
 * first, external after" merge in JobService.getAllJobs(), just another
 * entry in that external batch. Added specifically for broader category
 * coverage: unlike Adzuna, Jooble has no category-tag taxonomy to map into
 * (see AdzunaService's CATEGORY_TAG_MAP), so this deliberately does NOT try
 * to replicate that -- a plain keyword+location search already returns a
 * genuinely mixed spread of categories (confirmed live: electricians,
 * diesel technicians, dispatch, sales roles, not just IT), which is the
 * whole point of adding it.
 *
 * API shape confirmed live against the real endpoint, not just docs --
 * POST a JSON body to https://jooble.org/api/{key}, flat response (no
 * nested location/company objects like Adzuna, salary is free text, id is
 * a 64-bit signed number that can be negative).
 */
@Service
public class JoobleService {

    @Value("${jooble.api-key}")
    private String apiKey;
    @Value("${jooble.base-url}")
    private String baseUrl;

    private final RestTemplate restTemplate;

    private static final DateTimeFormatter UPDATED_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss[.SSSSSSS]");

    public JoobleService(RestTemplateBuilder builder) {
        this.restTemplate = builder.connectTimeout(Duration.ofSeconds(3)).readTimeout(Duration.ofSeconds(5)).build();
    }

    public JoobleResponseDTO searchJobs(String keyword, String location) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, String> body = Map.of("keywords", keyword, "location", location);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);
        return restTemplate.exchange(baseUrl + "/" + apiKey, HttpMethod.POST, request, JoobleResponseDTO.class).getBody();
    }

    // Cached 15 min (see JobCacheConfig) -- same reasoning as
    // AdzunaService.getJobs, protects Jooble's own free-tier quota too.
    @Cacheable(value = "joobleJobs", key = "#keyword + '|' + #location")
    public List<JobSearchResponseDTO> getJobs(String keyword, String location) {
        JoobleResponseDTO response = searchJobs(keyword, location);
        if (response == null || response.getJobs() == null) {
            return List.of();
        }
        return response.getJobs().stream().map(this::mapToResponse).toList();
    }

    private JobSearchResponseDTO mapToResponse(JoobleJobDTO job) {
        JobSearchResponseDTO dto = new JobSearchResponseDTO();
        dto.setJobId(job.getId() != null ? String.valueOf(job.getId()) : null);
        dto.setTitle(job.getTitle());
        dto.setCompanyName(job.getCompany());
        dto.setLocation(job.getLocation() != null && !job.getLocation().isBlank() ? List.of(job.getLocation()) : List.of());
        dto.setDescription(job.getSnippet());
        // Jooble's salary is free text (e.g. "$25 - $30 per hour"), not a
        // structured min/max like Adzuna -- left unset rather than
        // guessing at a parse, same as how Adzuna jobs with no salary
        // posted are already handled by the shared filter chain.
        dto.setEmploymentType(job.getType() != null && !job.getType().isBlank() ? List.of(job.getType()) : List.of());
        dto.setCreatedAt(parseUpdated(job.getUpdated()));
        dto.setApplyUrl(job.getLink());
        dto.setSource("JOOBLE");
        dto.setExternalJob(true);
        return dto;
    }

    private LocalDateTime parseUpdated(String updated) {
        if (updated == null || updated.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(updated, UPDATED_FORMAT);
        } catch (Exception e) {
            // Different source sites feed Jooble slightly different date
            // shapes -- a parse miss here shouldn't break the whole
            // response, just leave this one job's date unset.
            return null;
        }
    }
}
