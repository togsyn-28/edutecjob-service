package com.togsyn.tech.integration.games;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "games.campaign.live.enabled", havingValue = "true")
class CampaignMetaCredentials {
    private final JdbcTemplate db;
    private final String appId, secret, account, config;
    private final SecretKeySpec key;
    private final boolean oauthEnabled;

    CampaignMetaCredentials(JdbcTemplate db,
            @Value("${integration.instagram.enabled:false}") boolean oauthEnabled,
            @Value("${integration.instagram.app-id:}") String appId,
            @Value("${integration.instagram.app-secret:}") String secret,
            @Value("${integration.instagram.account-id:}") String account,
            @Value("${integration.instagram.config-id:}") String config,
            @Value("${integration.instagram.token-key:}") String tokenKey) {
        this.db = db; this.oauthEnabled = oauthEnabled; this.appId = appId; this.secret = secret;
        this.account = account; this.config = config;
        byte[] bytes = Base64.getDecoder().decode(tokenKey);
        this.key = bytes.length == 32 ? new SecretKeySpec(bytes, "AES") : null;
        Arrays.fill(bytes, (byte) 0);
    }

    String account() { return account; }
    String appId() { return appId; }
    String appSecret() { return secret; }

    String token() {
        if (!oauthEnabled || key == null || !account.matches("[0-9]{1,32}")
                || !config.matches("[0-9]{1,32}") || !appId.matches("[0-9]{1,32}") || secret.isBlank())
            throw new CampaignGraph.Failure("live_configuration_unavailable", 0);
        return db.query("""
                SELECT portfolio_id, token_ciphertext, token_expires
                FROM instagram_oauth_link WHERE singleton AND account_id=? AND config_id=?
                """, (rs, i) -> {
            var expiry = rs.getTimestamp(3);
            if (expiry != null && !expiry.toInstant().isAfter(Instant.now().plusSeconds(120)))
                throw new CampaignGraph.Failure("token_expiring", 0);
            String portfolio = rs.getString(1);
            byte[] encrypted = rs.getBytes(2);
            if (portfolio == null || !portfolio.matches("[0-9]{1,32}") || encrypted == null
                    || encrypted.length < 30 || encrypted[0] != 2) throw new CampaignGraph.Failure("token_invalid", 0);
            try {
                var cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, encrypted, 1, 12));
                cipher.updateAAD((config + ":" + portfolio + ":" + account).getBytes(StandardCharsets.US_ASCII));
                byte[] plain = cipher.doFinal(encrypted, 13, encrypted.length - 13);
                try {
                    String token = new String(plain, StandardCharsets.UTF_8);
                    if (token.isBlank() || token.chars().anyMatch(c -> c <= 32 || c >= 127))
                        throw new CampaignGraph.Failure("token_invalid", 0);
                    return token;
                } finally { Arrays.fill(plain, (byte) 0); }
            } catch (java.security.GeneralSecurityException e) {
                throw new CampaignGraph.Failure("token_invalid", 0);
            }
        }, account, config).stream().findFirst().orElseThrow(() -> new CampaignGraph.Failure("token_missing", 0));
    }
}
