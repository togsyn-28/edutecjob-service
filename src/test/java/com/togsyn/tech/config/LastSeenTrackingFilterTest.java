package com.togsyn.tech.config;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.UserDetailsRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LastSeenTrackingFilterTest {

    @Mock private UserDetailsRepository userDetailsRepository;
    @Mock private HttpServletRequest request;
    @Mock private HttpServletResponse response;
    @Mock private FilterChain chain;
    @Mock private Jwt jwt;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private UserDetails userWithLastSeen(LocalDateTime lastSeenAt) {
        UserDetails user = new UserDetails();
        user.setId(1L);
        user.setLastSeenAt(lastSeenAt);
        return user;
    }

    @Test
    void staleOrNullLastSeen_triggersUpdate() throws Exception {
        LastSeenTrackingFilter f = new LastSeenTrackingFilter(userDetailsRepository);
        when(jwt.getSubject()).thenReturn("user-1");
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(jwt, null));
        when(userDetailsRepository.findByUserId("user-1")).thenReturn(userWithLastSeen(null));

        f.doFilter(request, response, chain);

        verify(userDetailsRepository).updateLastSeenAt(eq(1L), any(LocalDateTime.class));
        verify(chain).doFilter(request, response);
    }

    @Test
    void freshLastSeen_doesNotTriggerUpdate() throws Exception {
        LastSeenTrackingFilter f = new LastSeenTrackingFilter(userDetailsRepository);
        when(jwt.getSubject()).thenReturn("user-1");
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(jwt, null));
        when(userDetailsRepository.findByUserId("user-1")).thenReturn(userWithLastSeen(LocalDateTime.now().minusSeconds(10)));

        f.doFilter(request, response, chain);

        verify(userDetailsRepository, never()).updateLastSeenAt(any(), any());
        verify(chain).doFilter(request, response);
    }

    @Test
    void repositoryFailure_doesNotBlockRequest() throws Exception {
        LastSeenTrackingFilter f = new LastSeenTrackingFilter(userDetailsRepository);
        when(jwt.getSubject()).thenReturn("user-1");
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(jwt, null));
        when(userDetailsRepository.findByUserId("user-1")).thenThrow(new RuntimeException("db unavailable"));

        f.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    void noAuthentication_skipsLookupAndStillProceeds() throws Exception {
        LastSeenTrackingFilter f = new LastSeenTrackingFilter(userDetailsRepository);
        SecurityContextHolder.clearContext();

        f.doFilter(request, response, chain);

        verify(userDetailsRepository, never()).findByUserId(any());
        verify(chain).doFilter(request, response);
    }
}
