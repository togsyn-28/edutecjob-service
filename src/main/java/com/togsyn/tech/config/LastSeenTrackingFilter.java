package com.togsyn.tech.config;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.UserDetailsRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;

// Registered as a plain @Component (same pattern as TraceFilter in this
// package) so Spring Boot's default filter ordering places it after Spring
// Security's whole filter chain (registered at order -100) has already run
// -- by the time doFilterInternal() executes, SecurityContextHolder already
// holds the validated JWT principal for an authenticated request, with no
// extra wiring needed in SecurityConfig.
//
// This is the only activity signal available in this app: auth is pure
// stateless JWT validation between the Angular SPA and Keycloak directly,
// so the backend never sees an actual login event (see UserDetails.lastSeenAt).
@Component
public class LastSeenTrackingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LastSeenTrackingFilter.class);

    // Only write if the existing value is missing or older than this --
    // keeps the DB write rate low under normal SPA polling/navigation
    // instead of touching the row on every single authenticated request.
    private static final Duration MIN_UPDATE_INTERVAL = Duration.ofSeconds(60);

    private final UserDetailsRepository userDetailsRepository;

    public LastSeenTrackingFilter(UserDetailsRepository userDetailsRepository) {
        this.userDetailsRepository = userDetailsRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            trackIfAuthenticated();
        } catch (Exception e) {
            // Never block or fail a request over this -- it's a best-effort
            // side effect, not a request-critical concern.
            log.warn("LastSeenTrackingFilter failed to record activity", e);
        }
        chain.doFilter(request, response);
    }

    private void trackIfAuthenticated() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            return;
        }

        UserDetails user = userDetailsRepository.findByUserId(jwt.getSubject());
        if (user == null) {
            return;
        }

        LocalDateTime lastSeen = user.getLastSeenAt();
        LocalDateTime now = LocalDateTime.now();
        if (lastSeen == null || Duration.between(lastSeen, now).compareTo(MIN_UPDATE_INTERVAL) > 0) {
            userDetailsRepository.updateLastSeenAt(user.getId(), now);
        }
    }
}
