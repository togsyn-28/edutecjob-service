package com.togsyn.tech.service;

import com.togsyn.tech.dto.GreenhouseJobDTO;
import com.togsyn.tech.dto.GreenhouseResponseDTO;
import com.togsyn.tech.dto.JobSearchResponseDTO;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/*
 * Third external job source, alongside Adzuna and Jooble -- but a different
 * kind of source. Adzuna/Jooble are aggregators (search-by-keyword APIs
 * pulling from many sites); Greenhouse is each listed company's OWN
 * applicant-tracking system, read directly -- the apply link
 * (absolute_url) goes straight to that company's own careers page, never a
 * tracking redirect. This is what actually powers the "click a LinkedIn
 * job, land on the company's own site" experience: most of those listings
 * are companies running Greenhouse (or Lever, see LeverService) under the
 * hood.
 *
 * The catch, and why this looks different from AdzunaService/JoobleService:
 * there is no keyword-search endpoint and no public directory of "every
 * company using Greenhouse" -- each company is its own fixed URL
 * (boards-api.greenhouse.io/v1/boards/{token}/jobs), so this is a
 * hand-curated, hand-verified list of companies rather than a live search
 * API call. Added companies must be verified to actually return 200 first
 * (see COMPANY_TOKENS) -- a wrong/renamed token 404s, which is caught and
 * skipped per-company so one bad token doesn't break every other company's
 * results.
 *
 * No keyword/location params on getJobs() -- there's no way to search
 * server-side, so the full combined list is fetched and cached, and
 * JobService.getAllJobs()'s existing shared filter chain (which already
 * runs after merging all sources) does the actual keyword/location
 * narrowing client-side.
 */
@Service
public class GreenhouseService {

    // Verified live (HTTP 200, real job data) against the actual endpoint
    // on 2026-10-09 -- not guessed from a "companies using Greenhouse"
    // list found online, several of which turned out stale (doordash,
    // notion, hashicorp all 404 despite being commonly cited).
    private static final List<String> COMPANY_TOKENS = List.of(
            "stripe", "airbnb", "pinterest", "coinbase", "figma", "gitlab",
            "elastic", "databricks", "reddit", "discord", "robinhood",
            "asana", "webflow", "cloudflare", "dropbox", "instacart"
    );

    private final RestTemplate restTemplate;

    // Bounded, not COMPANY_TOKENS.size() -- a dedicated pool this small
    // shouldn't contend noticeably with request-handling threads on this
    // container's 450m heap, while still cutting a cache-cold fetch from
    // ~16 sequential round-trips down to ~2 sequential batches.
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(8);

    public GreenhouseService(RestTemplateBuilder builder) {
        this.restTemplate = builder.connectTimeout(Duration.ofSeconds(3)).readTimeout(Duration.ofSeconds(5)).build();
    }

    // Cached 15 min (see JobCacheConfig), keyed constant since there's only
    // ever one real query (the full list) -- same reasoning as Adzuna/
    // Jooble's caching, protects against refetching ~3,000+ jobs across 16
    // companies on every page load. Fetched in parallel (was sequential --
    // 16 round-trips back-to-back made a cache-cold request slow enough to
    // risk the whole getAllJobs() call running long, even though Adzuna's
    // own call happens first and completes independently of this).
    @Cacheable(value = "greenhouseJobs", key = "'all'")
    public List<JobSearchResponseDTO> getJobs() {
        List<CompletableFuture<List<JobSearchResponseDTO>>> futures = COMPANY_TOKENS.stream()
                .map(token -> CompletableFuture.supplyAsync(() -> fetchCompany(token), EXECUTOR))
                .toList();
        return futures.stream()
                .map(CompletableFuture::join)
                .flatMap(List::stream)
                .collect(Collectors.toList());
    }

    private List<JobSearchResponseDTO> fetchCompany(String token) {
        try {
            GreenhouseResponseDTO response = restTemplate.getForObject(
                    "https://boards-api.greenhouse.io/v1/boards/" + token + "/jobs", GreenhouseResponseDTO.class);
            if (response == null || response.getJobs() == null) {
                return List.of();
            }
            List<JobSearchResponseDTO> jobs = new ArrayList<>();
            for (GreenhouseJobDTO job : response.getJobs()) {
                jobs.add(mapToResponse(job, token));
            }
            return jobs;
        } catch (Exception e) {
            // One company's board being down/renamed/removed shouldn't
            // break results from the others.
            return List.of();
        }
    }

    private JobSearchResponseDTO mapToResponse(GreenhouseJobDTO job, String companyToken) {
        JobSearchResponseDTO dto = new JobSearchResponseDTO();
        dto.setJobId("GH-" + job.getId());
        dto.setTitle(job.getTitle());
        dto.setCompanyName(job.getCompanyName() != null && !job.getCompanyName().isBlank()
                ? job.getCompanyName() : capitalize(companyToken));
        dto.setLocation(job.getLocation() != null && job.getLocation().getName() != null
                ? List.of(job.getLocation().getName()) : List.of());
        dto.setCreatedAt(parseUpdatedAt(job.getUpdatedAt()));
        dto.setApplyUrl(job.getAbsoluteUrl());
        dto.setSource("GREENHOUSE");
        dto.setExternalJob(true);
        return dto;
    }

    private LocalDateTime parseUpdatedAt(String updatedAt) {
        if (updatedAt == null || updatedAt.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(updatedAt).toLocalDateTime();
        } catch (Exception e) {
            return null;
        }
    }

    private String capitalize(String token) {
        return token.isEmpty() ? token : token.substring(0, 1).toUpperCase(Locale.ROOT) + token.substring(1);
    }
}
