package com.togsyn.tech.service;

import com.togsyn.tech.dto.AdzunaJobDTO;
import com.togsyn.tech.dto.AdzunaResponseDTO;
import com.togsyn.tech.dto.JobSearchResponseDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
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

    private static final Logger logger = LoggerFactory.getLogger(AdzunaService.class);

    @Value("${adzuna.app.id}")
    private String appId;
    @Value("${adzuna.app.key}")
    private String appKey;
    @Value("${adzuna.base.url}")
    private String baseUrl;
    private RestTemplate restTemplate = new RestTemplate();

    public AdzunaService(RestTemplateBuilder builder) {
        // readTimeout was 5s -- confirmed live (DIAG logging) that Adzuna
        // itself occasionally takes longer than that under normal load,
        // throwing "Request cancelled" and silently zeroing out results
        // for that search. Adzuna is the ONLY source with real coverage
        // for non-tech categories (Greenhouse/Lever are 100% tech
        // companies, Jooble's spread is inconsistent) -- a timeout here
        // isn't a graceful degradation, it's a full blank page for
        // Electrician/Driver/Hospitality-type searches. 10s gives real
        // headroom without hanging a request indefinitely.
        this.restTemplate = builder.connectTimeout(Duration.ofSeconds(5)).readTimeout(Duration.ofSeconds(10)).build();
    }

    /*
     * Maps EduTecJob's own category names (the `skill_name` on our
     * `skills` table) to Adzuna's job category tags, so external jobs
     * shown alongside our own listings are actually relevant to the
     * category the user belongs to / is browsing, instead of a generic
     * "jobs" keyword search.
     *
     * Reference: GET /v1/api/jobs/in/categories -- queried live against
     * this project's real Adzuna credentials (not just the docs page) to
     * confirm the exact current India taxonomy before adding entries here.
     *
     * 6 of the 22 EduTecJob categories have no honest match in Adzuna's
     * taxonomy at all (confirmed against the full live category list, not
     * guessed) and are intentionally left unmapped -- Government, Language
     * & Literature, Performing Arts & Music, Agriculture, Business, Soft
     * Skills. Forcing these onto the nearest-sounding tag (e.g. Business ->
     * consultancy-jobs) would silently exclude genuinely-matching external
     * jobs that don't fit that narrower bucket, which is worse than no
     * category filter at all. When a category doesn't resolve to a tag,
     * getAllJobs() simply skips the Adzuna category filter for that
     * request instead of guessing -- external results fall back to a
     * plain keyword search.
     *
     * Two categories share Adzuna's "Trade & Construction"/"Property"
     * split deliberately rather than both landing on one tag: Skilled
     * Trades (job_title_example "Electrician") -> trade-construction-jobs,
     * Real Estate & Construction (job_title_example "Site Engineer") ->
     * property-jobs. Mapping both to the same tag would make filtering by
     * either EduTecJob category return identical external results.
     */
    private static final Map<String, String> CATEGORY_TAG_MAP = Map.ofEntries(
            Map.entry("IT & Software", "it-jobs"),
            Map.entry("Driver & Logistics", "logistics-warehouse-jobs"),
            Map.entry("Healthcare", "healthcare-nursing-jobs"),
            Map.entry("Education", "teaching-jobs"),
            Map.entry("Manufacturing", "manufacturing-jobs"),
            Map.entry("Sales & Marketing", "sales-jobs"),
            Map.entry("Finance", "accounting-finance-jobs"),
            Map.entry("Hospitality", "hospitality-catering-jobs"),
            Map.entry("Legal", "legal-jobs"),
            Map.entry("Human Resources", "hr-jobs"),
            Map.entry("Engineering", "engineering-jobs"),
            Map.entry("Real Estate & Construction", "property-jobs"),
            Map.entry("Skilled Trades", "trade-construction-jobs"),
            Map.entry("Customer Support", "customer-services-jobs"),
            Map.entry("Design & Creative", "creative-design-jobs"),
            Map.entry("Administrative / Office Support", "admin-jobs"));

    public String resolveCategoryTag(String skillName) {
        if (skillName == null) {
            return null;
        }
        return CATEGORY_TAG_MAP.get(skillName.trim());
    }

    public AdzunaResponseDTO searchJobs(String keyword, String location, String categoryTag) {
        // Deliberately NOT filtering by max_days_old/salary/full_time
        // anymore -- those were cutting results down to almost nothing
        // regardless of category (a 7-day freshness window plus a fixed
        // salary band plus full-time-only excludes most real listings,
        // especially for categories like Hospitality/Driver & Logistics
        // where part-time/contract roles are common). results_per_page=50
        // is Adzuna's max -- the previous code never set this at all, so
        // every search silently got their default page size of ~10.
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(baseUrl + "/1").queryParam("app_id", appId).queryParam("app_key", appKey).queryParam("what", keyword).queryParam("where", location).queryParam("results_per_page", 50).queryParam("sort_by", "date");
        if (categoryTag != null && !categoryTag.isBlank()) {
            builder.queryParam("category", categoryTag);
        }
        return restTemplate.getForObject(builder.build().toUri(), AdzunaResponseDTO.class);
    }

    // Cached 15 min (see JobCacheConfig) -- every distinct (keyword,
    // location, categoryTag) combo hits Adzuna live once per window, then
    // serves from cache for everyone else searching the same thing.
    @Cacheable(value = "adzunaJobs", key = "#keyword + '|' + #location + '|' + #categoryTag")
    public List<JobSearchResponseDTO> getJobs(String keyword, String location, String categoryTag) {
        AdzunaResponseDTO response;
        try {
            response = searchJobs(keyword, location, categoryTag);
        } catch (Exception e) {
            logger.warn("Adzuna call threw :: keyword={} location={} categoryTag={} :: {}", keyword, location, categoryTag, e.toString());
            throw e;
        }
        logger.debug("Adzuna call :: keyword={} location={} categoryTag={} :: resultsCount={}",
                keyword, location, categoryTag,
                response == null || response.getResults() == null ? "null" : response.getResults().size());
        if (response == null || response.getResults() == null) {
            return List.of();
        }
        return response.getResults().stream().map(this::mapToResponse).toList();
    }

    private JobSearchResponseDTO mapToResponse(AdzunaJobDTO job) {
        JobSearchResponseDTO dto = new JobSearchResponseDTO();
        dto.setJobId(job.getId());
        dto.setTitle(job.getTitle());
        dto.setCompanyName(job.getCompany() != null ? job.getCompany().getDisplayName() : null);
        dto.setLocation(job.getLocation() != null && job.getLocation().getDisplayName() != null ? List.of(job.getLocation().getDisplayName()) : List.of());
        if (job.getCreated() != null) {
            dto.setCreatedAt(java.time.OffsetDateTime.parse(job.getCreated()).toLocalDateTime());
        }
        dto.setDescription(job.getDescription());
        dto.setMinSalary(job.getSalaryMin() != null ? BigDecimal.valueOf(job.getSalaryMin()) : null);
        dto.setMaxSalary(job.getSalaryMax() != null ? BigDecimal.valueOf(job.getSalaryMax()) : null);
        dto.setEmploymentType(job.getContractTime() != null && !job.getContractTime().isBlank() ? List.of(job.getContractTime()) : List.of());
        dto.setApplyUrl(job.getRedirectUrl());
        dto.setSource("ADZUNA");
        dto.setExternalJob(true);
        return dto;
    }
}