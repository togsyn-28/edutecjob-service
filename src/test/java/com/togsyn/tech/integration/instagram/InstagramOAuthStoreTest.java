package com.togsyn.tech.integration.instagram;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@EnabledIfEnvironmentVariable(named = "INSTAGRAM_OAUTH_TEST_DB", matches = "jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/instagram_oauth_test")
class InstagramOAuthStoreTest {
    @Test
    void stateMustMatchBrowserAndExpiryAndCanOnlyBeUsedOnce() throws Exception {
        String url = System.getenv("INSTAGRAM_OAUTH_TEST_DB");
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(url, System.getProperty("user.name"), ""));
        jdbc.execute(Files.readString(Path.of("scripts/instagram-oauth.sql")));
        var store = new InstagramOAuthStore(jdbc);
        store.disconnect();
        Instant now = Instant.now();
        UUID attempt = UUID.randomUUID();
        byte[] state = InstagramOAuthState.digest(InstagramOAuthState.randomValue());
        byte[] browser = InstagramOAuthState.digest(InstagramOAuthState.randomValue());
        byte[] wrong = InstagramOAuthState.digest(InstagramOAuthState.randomValue());
        store.begin(attempt, "admin", state, browser, now.plusSeconds(60));
        assertThat(store.consume(wrong, browser, now)).isEmpty();
        assertThat(store.consume(state, wrong, now)).isEmpty();
        assertThat(store.consume(state, browser, now.plusSeconds(60))).isEmpty();
        assertThat(store.consume(state, browser, now)).contains(new InstagramOAuthStore.Attempt(attempt, "admin"));
        assertThat(store.consume(state, browser, now)).isEmpty();
        store.disconnect();
        assertThat(store.finish(attempt, "19", "edutecjob", "55", "77", new byte[]{1}, now.plusSeconds(120), now)).isFalse();
        assertThat(store.status(now).status()).isEqualTo("disconnected");

        UUID next = UUID.randomUUID();
        store.begin(next, "admin", state, browser, now.plusSeconds(60));
        assertThat(store.consume(state, browser, now)).isPresent();
        assertThat(store.finish(next, "19", "edutecjob", "55", "77", new byte[]{2}, null, now)).isTrue();
        assertThat(store.status(now)).isEqualTo(new InstagramOAuthStore.Status("connected", "edutecjob", null));
        assertThat(jdbc.queryForObject("SELECT portfolio_id FROM instagram_oauth_link", String.class)).isEqualTo("55");
        store.disconnect();
    }
}
