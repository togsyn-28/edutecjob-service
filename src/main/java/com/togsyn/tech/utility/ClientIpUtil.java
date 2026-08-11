package com.togsyn.tech.utility;

import jakarta.servlet.http.HttpServletRequest;

public final class ClientIpUtil {

    private ClientIpUtil() {
    }

    /**
     * WARNING: X-Forwarded-For is only trustworthy if EduTecJob sits behind
     * a reverse proxy / load balancer that sets this header itself and
     * strips any client-supplied value. If the backend is reachable
     * directly from the internet, remove the header check below and use
     * request.getRemoteAddr() only — otherwise an attacker can spoof this
     * header to dodge the per-IP rate limiter (VULN-FP-004).
     */
    public static String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}