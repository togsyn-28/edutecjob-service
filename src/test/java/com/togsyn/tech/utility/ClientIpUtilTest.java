package com.togsyn.tech.utility;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClientIpUtilTest {

    @Test
    void resolveClientIp_ShouldReturnFirstForwardedIp_WhenHeaderHasMultipleValues() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn("203.0.113.1, 70.41.3.18, 150.172.238.178");

        String result = ClientIpUtil.resolveClientIp(request);

        assertThat(result).isEqualTo("203.0.113.1");
    }

    @Test
    void resolveClientIp_ShouldTrimWhitespace_AroundFirstIp() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn("  203.0.113.1  ,70.41.3.18");

        String result = ClientIpUtil.resolveClientIp(request);

        assertThat(result).isEqualTo("203.0.113.1");
    }

    @Test
    void resolveClientIp_ShouldReturnSingleIp_WhenNoCommaPresent() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn("203.0.113.1");

        assertThat(ClientIpUtil.resolveClientIp(request)).isEqualTo("203.0.113.1");
    }

    @Test
    void resolveClientIp_ShouldFallBackToRemoteAddr_WhenHeaderMissing() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn("192.168.1.100");

        String result = ClientIpUtil.resolveClientIp(request);

        assertThat(result).isEqualTo("192.168.1.100");
    }

    @Test
    void resolveClientIp_ShouldFallBackToRemoteAddr_WhenHeaderBlank() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn("   ");
        when(request.getRemoteAddr()).thenReturn("192.168.1.100");

        String result = ClientIpUtil.resolveClientIp(request);

        assertThat(result).isEqualTo("192.168.1.100");
    }

    @Test
    void resolveClientIp_ShouldFallBackToRemoteAddr_WhenHeaderEmpty() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn("");
        when(request.getRemoteAddr()).thenReturn("10.0.0.5");

        assertThat(ClientIpUtil.resolveClientIp(request)).isEqualTo("10.0.0.5");
    }
}