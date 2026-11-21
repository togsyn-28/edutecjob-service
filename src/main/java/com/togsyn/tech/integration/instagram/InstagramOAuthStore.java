package com.togsyn.tech.integration.instagram;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(name = "integration.instagram.enabled", havingValue = "true")
class InstagramOAuthStore {
    private final JdbcTemplate jdbc;

    InstagramOAuthStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    void begin(UUID attempt, String subject, byte[] state, byte[] session, Instant expires) {
        jdbc.update("""
                UPDATE instagram_oauth_link SET attempt = ?, admin_subject = ?, state_hash = ?,
                    session_hash = ?, state_expires = ? WHERE singleton
                """, attempt, subject, state, session, Timestamp.from(expires));
    }

    Optional<Attempt> consume(byte[] state, byte[] session, Instant now) {
        return jdbc.query("""
                UPDATE instagram_oauth_link SET state_hash = NULL, session_hash = NULL
                WHERE singleton AND state_hash = ? AND session_hash = ? AND state_expires > ?
                RETURNING attempt, admin_subject
                """, (row, n) -> new Attempt(row.getObject(1, UUID.class), row.getString(2)),
                state, session, Timestamp.from(now)).stream().findFirst();
    }

    boolean finish(UUID attempt, String accountId, String username, String portfolioId, String configId,
                   byte[] encrypted, Instant expires, Instant now) {
        return jdbc.update("""
                UPDATE instagram_oauth_link SET account_id = ?, username = ?, token_ciphertext = ?,
                    token_expires = ?, portfolio_id = ?, config_id = ?, attempt = NULL, admin_subject = NULL, state_expires = NULL
                WHERE singleton AND attempt = ? AND state_hash IS NULL AND state_expires > ?
                """, accountId, username, encrypted, expires == null ? null : Timestamp.from(expires),
                portfolioId, configId, attempt, Timestamp.from(now)) == 1;
    }

    void cancel(UUID attempt) {
        jdbc.update("""
                UPDATE instagram_oauth_link SET attempt = NULL, admin_subject = NULL,
                    state_hash = NULL, session_hash = NULL, state_expires = NULL
                WHERE singleton AND attempt = ?
                """, attempt);
    }

    void disconnect() {
        jdbc.update("""
                UPDATE instagram_oauth_link SET attempt = NULL, admin_subject = NULL, state_hash = NULL,
                    session_hash = NULL, state_expires = NULL, account_id = NULL, username = NULL,
                    token_ciphertext = NULL, token_expires = NULL, portfolio_id = NULL, config_id = NULL
                WHERE singleton
                """);
    }

    Status status(Instant now) {
        return jdbc.queryForObject("""
                SELECT account_id, username, token_expires, config_id FROM instagram_oauth_link WHERE singleton
                """, (row, n) -> {
            Timestamp expiry = row.getTimestamp(3);
            if (row.getString(1) == null) return new Status("disconnected", null, null);
            Instant expires = expiry == null ? null : expiry.toInstant();
            boolean current = row.getString(4) != null && (expires == null || expires.isAfter(now));
            return new Status(current ? "connected" : "reauthorization_required",
                    row.getString(2), expires);
        });
    }

    record Attempt(UUID id, String subject) {}
    record Status(String status, String username, Instant expiresAt) {}
}
