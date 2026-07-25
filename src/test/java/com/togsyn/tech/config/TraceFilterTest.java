package com.togsyn.tech.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class TraceFilterTest {

    private final TraceFilter traceFilter = new TraceFilter();

    @Test
    void doFilter_ShouldSetTraceIdInMdc_DuringChainExecution_AndClearItAfter() throws Exception {
        ServletRequest request = mock(ServletRequest.class);
        ServletResponse response = mock(ServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        doAnswer(invocation -> {
            // While the downstream chain is executing, a traceId must be present in MDC
            assertThat(MDC.get("traceId")).isNotNull();
            return null;
        }).when(chain).doFilter(request, response);

        traceFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        // After the filter completes, MDC must be cleared so it doesn't leak into the next request
        assertThat(MDC.get("traceId")).isNull();
    }

    @Test
    void doFilter_ShouldClearMdc_EvenWhenChainThrows() throws Exception {
        ServletRequest request = mock(ServletRequest.class);
        ServletResponse response = mock(ServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        doThrow(new ServletException("downstream failure")).when(chain).doFilter(request, response);

        assertThrows(ServletException.class, () -> traceFilter.doFilter(request, response, chain));

        assertThat(MDC.get("traceId")).isNull();
    }
}