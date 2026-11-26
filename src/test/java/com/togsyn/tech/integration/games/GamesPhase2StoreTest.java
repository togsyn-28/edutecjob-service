package com.togsyn.tech.integration.games;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.NotificationRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

@EnabledIfEnvironmentVariable(named = "GAMES_TEST_DATABASE", matches = "jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/games_campaign_test")
class GamesPhase2StoreTest {
    private JdbcTemplate db;
    private UserDetailsRepository users;
    private final Jwt alice = jwt("fixture-alice"), bob = jwt("fixture-bob");

    @BeforeEach
    void init() throws Exception {
        db = new JdbcTemplate(new DriverManagerDataSource(System.getenv("GAMES_TEST_DATABASE"), System.getProperty("user.name"), ""));
        db.execute(Files.readString(Path.of("scripts/games-campaign.sql")));
        db.execute(Files.readString(Path.of("scripts/games-campaign-phase2.sql")));
        db.update("DELETE FROM games_campaign_live");
        db.update("DELETE FROM games_player_session");
        db.update("UPDATE games_campaign_schedule SET paused=true WHERE singleton");
        users = mock(UserDetailsRepository.class);
        var player = new UserDetails(); player.setActive(true); player.setId(10L);
        when(users.findByUserId(anyString())).thenReturn(player);
    }

    @Test
    void completionRequiresCorrectBoardOwnedSessionAndLandsOnlyOnce() throws Exception {
        var players = new GamesPlayerController(db, users, Base64.getEncoder().encodeToString(new byte[32]));
        LocalDate day = LocalDate.now(CampaignRotationController.INDIA);
        var catalog = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(Files.readString(Path.of("src/main/resources/games-daily-v1.json")));
        List<Integer> solution = new java.util.ArrayList<>();
        catalog.path(day.toString()).path("solution").forEach(cell -> solution.add(cell.asInt()));
        var session = players.start(alice, new GamesPlayerController.Start(day.toString(),true));
        var submission = new GamesPlayerController.Submit(session.id(),day.toString(),solution);
        assertThatThrownBy(() -> players.finish(bob,submission)).isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
        var incorrect = new java.util.ArrayList<>(solution);
        incorrect.set(0, 999);
        assertThatThrownBy(() -> players.finish(alice,new GamesPlayerController.Submit(session.id(),day.toString(),incorrect)))
                .hasMessageContaining("400");
        db.update("UPDATE games_player_session SET started_at=now()-interval '20 seconds'");
        players.finish(alice,submission);
        assertThatThrownBy(() -> players.finish(alice,submission)).hasMessageContaining("409");
        assertThat(players.history(alice).currentStreak()).isEqualTo(1);
        var rows = players.leaderboard(bob,session.game(),"week");
        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.name()).matches("Player [a-f0-9]{8}");
            assertThat(row.seconds()).isGreaterThanOrEqualTo(20);
        });
        players.withdraw(alice);
        assertThat(players.leaderboard(bob,session.game(),"month")).isEmpty();
    }

    @Test
    void durableIntentReconcilesAmbiguousPublishWithoutSecondPost() {
        @SuppressWarnings("unchecked") ObjectProvider<CampaignMedia> assets = mock(ObjectProvider.class);
        var media = mock(CampaignMedia.class);
        when(assets.getIfAvailable()).thenReturn(media);
        when(media.fetchUrl(anyString())).thenReturn(URI.create("https://fixture.example/movie.mp4"));
        var credentials = mock(CampaignMetaCredentials.class);
        when(credentials.account()).thenReturn("34");
        when(credentials.token()).thenReturn("FIXTURE");
        var graph = mock(CampaignGraph.class);
        when(graph.create(eq("34"),eq("reel"),any(),anyString(),eq("FIXTURE"))).thenReturn("56");
        when(graph.status("56","FIXTURE")).thenReturn("FINISHED","PUBLISHED");
        when(graph.publish("34","56","FIXTURE")).thenThrow(new CampaignGraph.Failure("provider_transport",60));
        var worker = new CampaignLiveJobs(db,assets,credentials,mock(NotificationRepository.class),users,"",graph);
        var request = new CampaignLiveJobs.Request("2026-11-27","reel","instagram-games/reel/"+"a".repeat(64)+".mp4","caption",false);
        worker.enqueue(request);
        assertThatThrownBy(() -> worker.enqueue(request)).hasMessageContaining("409");
        var otherWorker = new CampaignLiveJobs(db,assets,credentials,mock(NotificationRepository.class),users,"",graph);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            for (int i=0; i<3; i++) {
                db.update("UPDATE games_campaign_live SET next_at=now()");
                try {
                    var one = pool.submit(worker::tick);
                    var two = pool.submit(otherWorker::tick);
                    one.get();
                    two.get();
                } catch (Exception e) { throw new AssertionError(e); }
            }
        }
        assertThat(worker.history()).singleElement().satisfies(row -> assertThat(row.state()).isEqualTo("published"));
        verify(graph,times(1)).publish("34","56","FIXTURE");
    }

    @Test
    void rotationCanChangeOnlyFutureCampaignsAndPreservesOrder() {
        when(users.isAdmin(10L)).thenReturn(true);
        var rotation = new CampaignRotationController(db,users);
        db.update("DELETE FROM games_campaign_rotation");
        var today = LocalDate.now(CampaignRotationController.INDIA);
        assertThatThrownBy(() -> rotation.save(alice,new CampaignRotationController.Rotation(today.toString(),List.of("zip"))))
                .hasMessageContaining("400");
        var future = new CampaignRotationController.Rotation(today.plusDays(1).toString(),List.of("tango","zip"));
        rotation.save(alice,future);
        assertThat(rotation.history(alice)).containsExactly(future);
    }

    private static Jwt jwt(String s) {
        return new Jwt("fixture",Instant.now(),Instant.now().plusSeconds(300),Map.of("alg","fixture"),Map.of("sub",s));
    }
}
