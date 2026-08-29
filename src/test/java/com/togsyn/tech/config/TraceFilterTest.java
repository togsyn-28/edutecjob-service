package com.togsyn.tech.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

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
            assertThat(MDC.get("traceId")).isNotNull();
            return null;
        }).when(chain).doFilter(request, response);
        traceFilter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);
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