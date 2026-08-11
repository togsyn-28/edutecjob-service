package com.togsyn.tech.utility;

/**
 * Masks PII before it hits the logs. VULN-FP-005/FP-006/FP-012 fix.
 */
public final class LogMaskingUtil {

    private LogMaskingUtil() {
    }

    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "[empty]";
        }
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***" + email.substring(Math.max(at, 0));
        }
        String local = email.substring(0, at);
        String domain = email.substring(at);
        String visible = local.substring(0, Math.min(2, local.length()));
        return visible + "***" + domain;
    }
}