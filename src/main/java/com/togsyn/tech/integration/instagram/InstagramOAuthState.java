package com.togsyn.tech.integration.instagram;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

final class InstagramOAuthState {
    private static final SecureRandom RANDOM = new SecureRandom();

    static String randomValue() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static boolean validShape(String value) {
        return value != null && value.matches("[A-Za-z0-9_-]{43}");
    }

    static byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    static Instant expiresAt(Instant now, Instant bearerExpiry) {
        Instant limit = now.plusSeconds(300);
        return bearerExpiry.isBefore(limit) ? bearerExpiry : limit;
    }

    private InstagramOAuthState() {}
}
