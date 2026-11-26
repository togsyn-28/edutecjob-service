package com.togsyn.tech.integration.games;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.UserDetailsRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named = "GAMES_TEST_DATABASE", matches = "jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/games_campaign_test")
class GamesCampaignStoreTest {
    private JdbcTemplate db;
    private GamesCampaignController campaign;
    private final Jwt admin = new Jwt("fixture", Instant.now(), Instant.now().plusSeconds(600),
            Map.of("alg", "fixture"), Map.of("sub", "local-admin"));

    @BeforeEach
    void setup() throws Exception {
        db = new JdbcTemplate(new DriverManagerDataSource(System.getenv("GAMES_TEST_DATABASE"),
                System.getProperty("user.name"), ""));
        db.execute(Files.readString(Path.of("scripts/games-campaign.sql")));
        db.update("DELETE FROM games_campaign_publication");
        db.update("DELETE FROM games_campaign_count");
        db.update("UPDATE games_campaign_schedule SET paused = true, automatic_simulation = false, zone = 'Asia/Kolkata', feed = '08:00'");
        UserDetailsRepository users = mock(UserDetailsRepository.class);
        UserDetails user = mock(UserDetails.class);
        when(user.getId()).thenReturn(42L);
        when(user.getActive()).thenReturn(true);
        when(users.findByUserId("local-admin")).thenReturn(user);
        when(users.isAdmin(42L)).thenReturn(true);
        campaign = new GamesCampaignController(db, users);
    }

    @Test
    void guardedSimulationPreventsDuplicatesAndCanRetryFailure() {
        var request = new GamesCampaignController.PublishRequest("2026-11-27", "feed");
        assertThatThrownBy(() -> campaign.simulate(null, request)).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("403");
        assertThat(campaign.simulate(admin, request).state()).isEqualTo("simulated");
        assertThatThrownBy(() -> campaign.simulate(admin, request)).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("409");
        db.update("UPDATE games_campaign_publication SET state = 'failed'");
        assertThat(campaign.simulate(admin, request).attempts()).isEqualTo(2);
        assertThat(campaign.dashboard(admin).publications()).hasSize(1);
    }

    @Test
    void defaultPausedAndConfiguredScheduleUsesKolkataClock() {
        Instant due = Instant.parse("2026-11-27T02:30:15Z");
        campaign.runScheduleAt(due);
        assertThat(campaign.dashboard(admin).publications()).isEmpty();
        campaign.schedule(admin, new GamesCampaignController.Schedule(
                "Asia/Kolkata", "08:00", "08:05", "18:00", false, true));
        campaign.runScheduleAt(due);
        campaign.runScheduleAt(due);
        assertThat(campaign.dashboard(admin).publications()).containsExactly(
                new GamesCampaignController.Publication("2026-11-27", "feed", "simulated", 1));
    }

    @Test
    void aggregatesOnlyAllowlistedEventsAndCampaignFields() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        String label = "ig-games-" + today.toString().replace("-", "") + "-story";
        campaign.event(new GamesCampaignController.CampaignEvent("game_complete", "zip", "instagram", label, 12));
        campaign.event(new GamesCampaignController.CampaignEvent("game_complete", "zip", "instagram", label, 25));
        var counts = campaign.dashboard(admin).analytics();
        assertThat(counts).hasSize(1);
        assertThat(counts.getFirst().count()).isEqualTo(2);
        assertThat(counts.getFirst().seconds()).isEqualTo(37);
        assertThatThrownBy(() -> campaign.event(new GamesCampaignController.CampaignEvent(
                "game_complete", "zip", "instagram", "arbitrary-input", 0))).isInstanceOf(ResponseStatusException.class);
    }
}
