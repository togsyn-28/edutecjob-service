package com.togsyn.tech.service;

import com.togsyn.tech.dto.JobSearchResponseDTO;
import com.togsyn.tech.dto.LeverJobDTO;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/*
 * Fourth external job source -- same direct-to-company-ATS approach as
 * GreenhouseService (see its Javadoc for why this differs from Adzuna/
 * Jooble), just the other major ATS platform. Far fewer verified companies
 * than Greenhouse (Lever's customer base skews smaller/more selective about
 * what they expose publicly) -- most common candidates tried (Canva,
 * Netflix, Shopify, GitHub, Lyft, Twitch, ...) 404'd. Only add a token here
 * after confirming it actually returns data.
 */
@Service
public class LeverService {

    // Verified live (HTTP 200, real job data) on 2026-10-09.
    private static final List<String> COMPANY_TOKENS = List.of("palantir", "spotify");

    private final RestTemplate restTemplate;

    public LeverService(RestTemplateBuilder builder) {
        this.restTemplate = builder.connectTimeout(Duration.ofSeconds(3)).readTimeout(Duration.ofSeconds(5)).build();
    }

    // Same caching rationale as GreenhouseService -- no server-side search,
    // so the full list is cached once and JobService's shared filter chain
    // does keyword/location narrowing after merging all sources.
    @Cacheable(value = "leverJobs", key = "'all'")
    public List<JobSearchResponseDTO> getJobs() {
        List<JobSearchResponseDTO> allJobs = new ArrayList<>();
        for (String token : COMPANY_TOKENS) {
            try {
                LeverJobDTO[] response = restTemplate.getForObject(
                        "https://api.lever.co/v0/postings/" + token + "?mode=json", LeverJobDTO[].class);
                if (response != null) {
                    for (LeverJobDTO job : response) {
                        allJobs.add(mapToResponse(job, token));
                    }
                }
            } catch (Exception e) {
                continue;
            }
        }
        return allJobs;
    }

    private JobSearchResponseDTO mapToResponse(LeverJobDTO job, String companyToken) {
        JobSearchResponseDTO dto = new JobSearchResponseDTO();
        dto.setJobId("LV-" + job.getId());
        dto.setTitle(job.getText());
        dto.setCompanyName(capitalize(companyToken));
        String location = job.getCategories() != null ? job.getCategories().getLocation() : null;
        dto.setLocation(location != null && !location.isBlank() ? List.of(location) : List.of());
        String commitment = job.getCategories() != null ? job.getCategories().getCommitment() : null;
        dto.setEmploymentType(commitment != null && !commitment.isBlank() ? List.of(commitment) : List.of());
        dto.setCreatedAt(job.getCreatedAt() != null
                ? LocalDateTime.ofInstant(Instant.ofEpochMilli(job.getCreatedAt()), ZoneOffset.UTC) : null);
        dto.setApplyUrl(job.getHostedUrl());
        dto.setSource("LEVER");
        dto.setExternalJob(true);
        return dto;
    }

    private String capitalize(String token) {
        return token.isEmpty() ? token : token.substring(0, 1).toUpperCase() + token.substring(1);
    }
}
