package com.togsyn.tech.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

// Caches external job-search responses (Adzuna, Jooble, Greenhouse, Lever --
// see each service's @Cacheable methods) for 15 minutes. Job listings don't
// meaningfully change minute-to-minute, and without this, every page load/
// filter change on the public-jobs and job-seeker pages fires a live call
// to every external source, burning through free-tier quotas (Adzuna:
// 1,000 calls/month) and, for Greenhouse/Lever, refetching ~3,000+ jobs
// across every configured company on every request.
@Configuration
@EnableCaching
public class JobCacheConfig {

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager("adzunaJobs", "joobleJobs", "greenhouseJobs", "leverJobs");
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .maximumSize(500));
        return cacheManager;
    }
}
