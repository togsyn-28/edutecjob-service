package com.togsyn.tech.integration.games;

import com.togsyn.tech.repo.UserDetailsRepository;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/games-campaign")
@ConditionalOnProperty(name = "games.campaign.enabled", havingValue = "true")
public class GamesCampaignController {
    private static final ZoneId REPORT_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Set<String> CHANNELS = Set.of("feed", "story", "reel");
    private static final Set<String> EVENTS = Set.of("game_view", "game_start", "game_complete",
            "share", "explore", "returning", "campaign_click");
    private static final Set<String> GAMES = Set.of("hub", "zip", "tango", "queens", "sudoku", "number-maze",
            "number-connect", "arithmetic", "nonogram", "sliding", "patterns");

    private final JdbcTemplate db;
    private final UserDetailsRepository users;

    GamesCampaignController(JdbcTemplate db, UserDetailsRepository users) {
        this.db = db;
        this.users = users;
    }

    public record Schedule(String zone, String feed, String story, String reel, boolean paused,
                           boolean automaticSimulation) {}
    public record Publication(String day, String channel, String state, int attempts) {}
    public record DailyCount(String day, String game, String event, String source, String campaign,
                             long count, long seconds) {}
    public record Dashboard(Schedule schedule, List<Publication> publications, List<DailyCount> analytics) {}
    public record PublishRequest(String day, String channel) {}
    public record CampaignEvent(String event, String game, String source, String campaign, int seconds) {}

    @GetMapping("/admin")
    Dashboard dashboard(@AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);
        return new Dashboard(schedule(), db.query("""
                SELECT day, channel, state, attempts FROM games_campaign_publication
                ORDER BY day DESC, channel LIMIT 100
                """, (rs, i) -> new Publication(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4))),
                db.query("""
                SELECT day, game, event, source, campaign, event_count, seconds_sum
                FROM games_campaign_count WHERE day >= ? ORDER BY day DESC, game, event, source, campaign
                """, (rs, i) -> new DailyCount(rs.getString(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getString(5), rs.getLong(6), rs.getLong(7)),
                        LocalDate.now(REPORT_ZONE).minusDays(29)));
    }

    @PutMapping("/admin/schedule")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void schedule(@AuthenticationPrincipal Jwt jwt, @RequestBody Schedule input) {
        requireAdmin(jwt);
        if (input.zone() == null || !ZoneId.getAvailableZoneIds().contains(input.zone())) throw badRequest();
        validateTime(input.feed());
        validateTime(input.story());
        validateTime(input.reel());
        db.update("""
                UPDATE games_campaign_schedule SET zone = ?, feed = ?, story = ?, reel = ?,
                  paused = ?, automatic_simulation = ? WHERE singleton
                """, input.zone(), input.feed(), input.story(), input.reel(), input.paused(), input.automaticSimulation());
    }

    @PostMapping("/admin/publications")
    Publication simulate(@AuthenticationPrincipal Jwt jwt, @RequestBody PublishRequest input) {
        requireAdmin(jwt);
        if (input.channel() == null || !CHANNELS.contains(input.channel())) throw badRequest();
        return simulate(date(input.day()), input.channel());
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void event(@RequestBody CampaignEvent input) {
        if (input.event() == null || !EVENTS.contains(input.event()) || input.game() == null || !GAMES.contains(input.game())
                || (!"direct".equals(input.source()) && !"instagram".equals(input.source()))
                || input.seconds() < 0 || input.seconds() > 3600) throw badRequest();
        LocalDate today = LocalDate.now(REPORT_ZONE);
        String campaign = validateCampaign(input.campaign(), today, input.source());
        db.update("""
                INSERT INTO games_campaign_count(day, game, event, source, campaign, event_count, seconds_sum)
                VALUES (?, ?, ?, ?, ?, 1, ?)
                ON CONFLICT (day, game, event, source, campaign) DO UPDATE
                SET event_count = games_campaign_count.event_count + 1,
                    seconds_sum = games_campaign_count.seconds_sum + EXCLUDED.seconds_sum
                """, today, input.game(), input.event(), input.source(), campaign,
                "game_complete".equals(input.event()) ? input.seconds() : 0);
    }

    @Scheduled(cron = "15 * * * * *")
    void runSchedule() {
        runScheduleAt(Instant.now());
    }

    void runScheduleAt(Instant instant) {
        Schedule s = schedule();
        if (s.paused() || !s.automaticSimulation()) return;
        ZonedDateTime now = instant.atZone(ZoneId.of(s.zone()));
        runIfDue(now, s.feed(), "feed");
        runIfDue(now, s.story(), "story");
        runIfDue(now, s.reel(), "reel");
    }

    @Scheduled(cron = "0 30 2 * * *", zone = "Asia/Kolkata")
    void expireCounts() {
        db.update("DELETE FROM games_campaign_count WHERE day < ?", LocalDate.now(REPORT_ZONE).minusDays(89));
    }

    private void runIfDue(ZonedDateTime now, String time, String channel) {
        if (now.toLocalTime().withSecond(0).withNano(0).equals(LocalTime.parse(time))) {
            try {
                simulate(now.toLocalDate(), channel);
            } catch (ResponseStatusException ex) {
                if (ex.getStatusCode() != HttpStatus.CONFLICT) throw ex;
            }
        }
    }

    private Publication simulate(LocalDate day, String channel) {
        // This adapter deliberately has no external effect or access to Meta credentials.
        // The unique key guards manual/scheduled races and replays across JVMs.
        try {
            return db.queryForObject("""
                    INSERT INTO games_campaign_publication(day, channel, state, attempts)
                    VALUES (?, ?, 'simulated', 1)
                    ON CONFLICT (day, channel) DO UPDATE
                      SET state = 'simulated', attempts = games_campaign_publication.attempts + 1
                      WHERE games_campaign_publication.state = 'failed' AND games_campaign_publication.attempts < 3
                    RETURNING day, channel, state, attempts
                    """, (rs, i) -> new Publication(rs.getString(1), rs.getString(2),
                            rs.getString(3), rs.getInt(4)), day, channel);
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Simulation already recorded or retry limit reached");
        }
    }

    private Schedule schedule() {
        return db.queryForObject("""
                SELECT zone, feed, story, reel, paused, automatic_simulation
                FROM games_campaign_schedule WHERE singleton
                """, (rs, i) -> new Schedule(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getBoolean(5), rs.getBoolean(6)));
    }

    private void requireAdmin(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        var user = users.findByUserId(jwt.getSubject());
        if (user == null || !Boolean.TRUE.equals(user.getActive()) || !users.isAdmin(user.getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    private static void validateTime(String value) {
        if (value == null || !value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) throw badRequest();
    }

    private static LocalDate date(String value) {
        if (value == null || !value.matches("20\\d\\d-\\d\\d-\\d\\d")) throw badRequest();
        try {
            LocalDate day = LocalDate.parse(value);
            if (day.getYear() < 2026) throw badRequest();
            return day;
        } catch (DateTimeException ex) {
            throw badRequest();
        }
    }

    private static String validateCampaign(String campaign, LocalDate today, String source) {
        if (campaign == null || campaign.isEmpty()) return "";
        if (!"instagram".equals(source) || !campaign.matches("ig-games-20\\d{6}-(feed|story|reel)")) throw badRequest();
        String part = campaign.substring(9, 17);
        LocalDate campaignDay = date(part.substring(0, 4) + "-" + part.substring(4, 6) + "-" + part.substring(6));
        return campaignDay.isBefore(today.minusDays(29)) || campaignDay.isAfter(today.plusDays(1)) ? "" : campaign;
    }

    private static ResponseStatusException badRequest() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid campaign request");
    }
}
