package com.togsyn.tech.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * In-memory sliding-window rate limiter for the forgot-password flow
 * (VULN-FP-004 fix).
 * <p>
 * NOTE: process-local. If this service runs as multiple instances behind a
 * load balancer, each instance enforces its own independent limit. For a
 * horizontally scaled deployment, replace with a shared store
 * (e.g. Redis + Bucket4j) so the limit is enforced globally.
 */
@Service
public class RateLimitService {

    private static final Logger logger = LoggerFactory.getLogger(RateLimitService.class);
    private static final int MAX_ROLE_ASSIGNMENTS_PER_USER = 5;
    private static final Duration ROLE_ASSIGNMENT_WINDOW = Duration.ofMinutes(5);
    private final ConcurrentHashMap<String, Deque<Instant>> roleAssignmentHits = new ConcurrentHashMap<>();
    private static final int MAX_PER_EMAIL = 3;
    private static final Duration EMAIL_WINDOW = Duration.ofMinutes(15);
    private static final int MAX_PER_IP = 10;
    private static final Duration IP_WINDOW = Duration.ofHours(1);
    private final ConcurrentHashMap<String, Deque<Instant>> emailHits = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Deque<Instant>> ipHits = new ConcurrentHashMap<>();

    // Signup (Priority 3 launch-readiness fix) gets its own buckets rather
    // than sharing tryConsume()'s email/IP maps above -- those are the
    // forgot-password/resend-verification budget, and a user legitimately
    // requesting a password reset a few times shouldn't eat into their
    // ability to register. The per-IP ceiling is deliberately looser than
    // forgot-password's (20/hour vs 10/hour): a shared network (a school
    // lab, one office) registering several real accounts in a burst is a
    // plausible legitimate case for signup specifically, not just abuse.
    private static final int MAX_SIGNUP_PER_EMAIL = 3;
    private static final Duration SIGNUP_EMAIL_WINDOW = Duration.ofMinutes(15);
    private static final int MAX_SIGNUP_PER_IP = 20;
    private static final Duration SIGNUP_IP_WINDOW = Duration.ofHours(1);
    private final ConcurrentHashMap<String, Deque<Instant>> signupEmailHits = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Deque<Instant>> signupIpHits = new ConcurrentHashMap<>();

    public boolean tryConsume(String email, String clientIp) {
        String emailKey = email == null ? "unknown" : email.trim().toLowerCase();
        String ipKey = clientIp == null ? "unknown" : clientIp;
        boolean emailOk = consume(emailHits, emailKey, MAX_PER_EMAIL, EMAIL_WINDOW);
        boolean ipOk = consume(ipHits, ipKey, MAX_PER_IP, IP_WINDOW);
        return emailOk && ipOk;
    }

    public boolean tryConsumeSignup(String email, String clientIp) {
        String emailKey = email == null ? "unknown" : email.trim().toLowerCase();
        String ipKey = clientIp == null ? "unknown" : clientIp;
        boolean emailOk = consume(signupEmailHits, emailKey, MAX_SIGNUP_PER_EMAIL, SIGNUP_EMAIL_WINDOW);
        boolean ipOk = consume(signupIpHits, ipKey, MAX_SIGNUP_PER_IP, SIGNUP_IP_WINDOW);
        return emailOk && ipOk;
    }

    /**
     * Rate limit for role-assignment attempts (VULN-ROLE-006 fix), keyed by
     * the authenticated acting user's id rather than email/IP, since this
     * endpoint is behind auth and the caller identity is already verified.
     */
    public boolean tryConsumeRoleAssignment(String actingUserId) {
        String key = actingUserId == null ? "unknown" : actingUserId;
        return consume(roleAssignmentHits, key, MAX_ROLE_ASSIGNMENTS_PER_USER, ROLE_ASSIGNMENT_WINDOW);
    }

    private boolean consume(ConcurrentHashMap<String, Deque<Instant>> store, String key, int maxRequests, Duration window) {
        Instant now = Instant.now();
        Deque<Instant> hits = store.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());
        synchronized (hits) {
            Instant cutoff = now.minus(window);
            while (!hits.isEmpty() && hits.peekFirst().isBefore(cutoff)) {
                hits.pollFirst();
            }
            if (hits.size() >= maxRequests) {
                return false;
            }
            hits.addLast(now);
            return true;
        }
    }

    /**
     * Requires @EnableScheduling on the main application class (or a config
     * class) — add it if not already present, otherwise this method never runs
     * and hit-history for one-off requesters accumulates in memory forever.
     */
    @Scheduled(fixedRate = 30 * 60 * 1000L)
    public void cleanup() {
        Instant cutoff = Instant.now().minus(Duration.ofHours(1));
        int emailRemoved = evictStale(emailHits, cutoff);
        int ipRemoved = evictStale(ipHits, cutoff);
        int roleAssignmentRemoved = evictStale(roleAssignmentHits, cutoff);
        int signupEmailRemoved = evictStale(signupEmailHits, cutoff);
        int signupIpRemoved = evictStale(signupIpHits, cutoff);
        if (emailRemoved > 0 || ipRemoved > 0 || roleAssignmentRemoved > 0 || signupEmailRemoved > 0 || signupIpRemoved > 0) {
            logger.info("Rate limiter cleanup removed {} stale email keys, {} stale IP keys, {} stale role-assignment keys, {} stale signup-email keys, {} stale signup-IP keys", emailRemoved, ipRemoved, roleAssignmentRemoved, signupEmailRemoved, signupIpRemoved);
        }
    }

    private int evictStale(ConcurrentHashMap<String, Deque<Instant>> store, Instant cutoff) {
        int removed = 0;
        for (Map.Entry<String, Deque<Instant>> entry : store.entrySet()) {
            Deque<Instant> hits = entry.getValue();
            synchronized (hits) {
                if (hits.isEmpty() || hits.peekLast().isBefore(cutoff)) {
                    store.remove(entry.getKey());
                    removed++;
                }
            }
        }
        return removed;
    }
}