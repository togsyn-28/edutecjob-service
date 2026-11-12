package com.togsyn.tech.controller;

import com.togsyn.tech.entity.Job;
import com.togsyn.tech.repo.JobRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Generates sitemap.xml dynamically from live active jobs, so newly posted
 * jobs become discoverable to Google without a manual/static file update.
 * Mapped at the site root (not under /api or /category-fields) because a
 * sitemap can only list URLs at or below its own path — see nginx config
 * for the /sitemap.xml -> :8080 proxy rule this relies on.
 */
@RestController
public class SitemapController {

    private static final String BASE_URL = "https://www.edutecjob.com";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final JobRepository jobRepository;

    public SitemapController(JobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> sitemap() {
        List<Job> activeJobs = jobRepository.findByActiveTrueOrderByCreatedAtDesc();

        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");

        appendUrl(xml, BASE_URL + "/", null, "daily", "1.0");
        appendUrl(xml, BASE_URL + "/jobs", null, "hourly", "0.9");
        appendUrl(xml, BASE_URL + "/login", null, "monthly", "0.3");
        appendUrl(xml, BASE_URL + "/signup", null, "monthly", "0.3");
        appendUrl(xml, BASE_URL + "/privacy", null, "yearly", "0.2");
        appendUrl(xml, BASE_URL + "/terms", null, "yearly", "0.2");

        for (Job job : activeJobs) {
            String lastmod = job.getCreatedAt() != null ? job.getCreatedAt().format(DATE_FMT) : null;
            appendUrl(xml, BASE_URL + "/jobs/" + job.getId(), lastmod, "weekly", "0.8");
        }

        xml.append("</urlset>\n");

        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
                .body(xml.toString());
    }

    private void appendUrl(StringBuilder xml, String loc, String lastmod, String changefreq, String priority) {
        xml.append("  <url>\n");
        xml.append("    <loc>").append(loc).append("</loc>\n");
        if (lastmod != null) {
            xml.append("    <lastmod>").append(lastmod).append("</lastmod>\n");
        }
        xml.append("    <changefreq>").append(changefreq).append("</changefreq>\n");
        xml.append("    <priority>").append(priority).append("</priority>\n");
        xml.append("  </url>\n");
    }
}
