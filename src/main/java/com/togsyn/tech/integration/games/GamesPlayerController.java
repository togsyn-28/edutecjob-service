package com.togsyn.tech.integration.games;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.repo.UserDetailsRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/games-campaign/player")
@ConditionalOnProperty(name = "games.players.enabled", havingValue = "true")
class GamesPlayerController {
    record Definition(String game, List<Integer> solution) {}
    record Start(String day, boolean rank) {}
    record Session(UUID id, String day, String game, boolean eligible, boolean completed) {}
    record Submit(UUID session, String day, List<Integer> board) {}
    record Entry(String day, String game, Integer seconds, boolean ranked) {}
    record Rank(String name, int seconds) {}
    record Progress(long completed, int currentStreak, int longestStreak, List<Entry> history,
                    Map<String, Integer> best, List<String> achievements) {}

    private final JdbcTemplate db;
    private final UserDetailsRepository users;
    private final Map<String, Definition> catalog;
    private final SecretKeySpec aliasKey;

    GamesPlayerController(JdbcTemplate db, UserDetailsRepository users,
                          @Value("${games.players.alias.key}") String aliasKey) throws Exception {
        this.db = db; this.users = users;
        byte[] key = Base64.getDecoder().decode(aliasKey);
        if (key.length != 32) throw new IllegalArgumentException("Games leaderboard key must be 32 bytes");
        this.aliasKey = new SecretKeySpec(key, "HmacSHA256");
        try (var stream = getClass().getResourceAsStream("/games-daily-v1.json")) {
            this.catalog = new ObjectMapper().readValue(stream, new TypeReference<>() {});
        }
    }

    @PostMapping("/session")
    Session start(@AuthenticationPrincipal Jwt jwt, @RequestBody Start request) {
        String subject = activeSubject(jwt);
        LocalDate day = date(request.day());
        LocalDate today = LocalDate.now(CampaignRotationController.INDIA);
        if (!day.equals(today)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Timed sessions are for today's challenge");
        var definition = definition(day);
        db.update("""
                INSERT INTO games_player_session(id,subject,day,game,eligible) VALUES (?,?,?,?,?)
                ON CONFLICT(subject,day) DO NOTHING
                """, UUID.randomUUID(), subject, day, definition.game(), request.rank());
        return db.queryForObject("""
                SELECT id,day,game,eligible,completed_at IS NOT NULL
                FROM games_player_session WHERE subject=? AND day=?
                """, (rs, i) -> new Session(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3),
                rs.getBoolean(4), rs.getBoolean(5)), subject, day);
    }

    @PostMapping("/finish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void finish(@AuthenticationPrincipal Jwt jwt, @RequestBody Submit submit) {
        String subject = activeSubject(jwt);
        LocalDate day = date(submit.day());
        if (day.isAfter(LocalDate.now(CampaignRotationController.INDIA))) throw invalid();
        var definition = definition(day);
        if (!matches(definition, submit.board())) throw invalid();
        int rows;
        if (submit.session() == null) {
            // A completed guest board may be saved after signup but never enters timed rankings.
            rows = db.update("""
                    INSERT INTO games_player_session(id,subject,day,game,eligible,completed_at)
                    VALUES (?,?,?,?,false,now()) ON CONFLICT (subject,day) DO NOTHING
                    """, UUID.randomUUID(), subject, day, definition.game());
        } else {
            rows = db.update("""
                    UPDATE games_player_session
                    SET completed_at=now(),seconds=greatest(1, floor(extract(epoch FROM now()-started_at))::int),
                        eligible=eligible AND now()-started_at >= interval '3 seconds'
                    WHERE id=? AND subject=? AND day=? AND completed_at IS NULL
                      AND started_at>=now()-interval '24 hours'
                    """, submit.session(), subject, day);
        }
        if (rows != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "Session unavailable or result already saved");
    }

    @GetMapping("/history")
    Progress history(@AuthenticationPrincipal Jwt jwt) {
        String subject = activeSubject(jwt);
        List<Entry> rows = db.query("""
                SELECT day,game,seconds,eligible FROM games_player_session
                WHERE subject=? AND completed_at IS NOT NULL ORDER BY day DESC
                """, (rs, i) -> new Entry(rs.getString(1),rs.getString(2),rs.getObject(3,Integer.class),rs.getBoolean(4)), subject);
        var best = new java.util.TreeMap<String,Integer>();
        int longest = 0, streak = 0, current = 0;
        LocalDate prior = null;
        var today = LocalDate.now(CampaignRotationController.INDIA);
        for (Entry row : rows) {
            LocalDate day = LocalDate.parse(row.day());
            if (row.seconds() != null) best.merge(row.game(), row.seconds(), Math::min);
            if (prior != null && prior.minusDays(1).equals(day)) streak++;
            else streak = 1;
            longest = Math.max(longest, streak);
            prior = day;
        }
        if (!rows.isEmpty()) {
            LocalDate expected = rows.getFirst().day().equals(today.toString()) ? today : today.minusDays(1);
            for (Entry row : rows) {
                if (!row.day().equals(expected.toString())) break;
                current++;
                expected = expected.minusDays(1);
            }
        }
        var earned = new java.util.ArrayList<String>();
        if (!rows.isEmpty()) earned.add("First daily puzzle");
        if (longest >= 7) earned.add("Seven-day streak");
        if (rows.size() >= 10) earned.add("Ten daily puzzles");
        if (rows.stream().map(Entry::game).distinct().count() == 10) earned.add("All ten games");
        return new Progress(rows.size(), current, longest, rows.stream().limit(100).toList(), best, earned);
    }

    @GetMapping("/leaderboard")
    List<Rank> leaderboard(@AuthenticationPrincipal Jwt jwt, @RequestParam String game, @RequestParam String period) {
        activeSubject(jwt);
        if (!CampaignRotationController.CATEGORIES.contains(game)) throw invalid();
        int days = switch (period) { case "week" -> 7; case "month" -> 30; default -> throw invalid(); };
        return db.query("""
                SELECT subject,min(seconds) FROM games_player_session
                WHERE eligible AND completed_at IS NOT NULL AND game=? AND day>=?
                GROUP BY subject ORDER BY min(seconds),subject LIMIT 50
                """, (rs, i) -> new Rank(alias(rs.getString(1)), rs.getInt(2)), game,
                LocalDate.now(CampaignRotationController.INDIA).minusDays(days-1));
    }

    @DeleteMapping("/ranking")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void withdraw(@AuthenticationPrincipal Jwt jwt) {
        db.update("UPDATE games_player_session SET eligible=false WHERE subject=?", activeSubject(jwt));
    }

    private String activeSubject(Jwt jwt) {
        String subject = GamesAccess.subject(jwt);
        var user = users.findByUserId(subject);
        if (user == null || !Boolean.TRUE.equals(user.getActive())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return subject;
    }

    private Definition definition(LocalDate date) {
        Definition definition = catalog.get(date.toString());
        if (definition == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Challenge not in score catalog");
        return definition;
    }

    static boolean matches(Definition definition, List<Integer> board) {
        if (board == null || board.size() != definition.solution().size()) return false;
        for (int i=0;i<board.size();i++) {
            Integer cell = board.get(i);
            int answer = definition.solution().get(i);
            if (cell == null) return false;
            if ("nonogram".equals(definition.game()) && answer == 2 && cell == 0) continue;
            if (cell != answer) return false;
        }
        return true;
    }

    private static LocalDate date(String day) {
        try { return LocalDate.parse(day); } catch (RuntimeException e) { throw invalid(); }
    }

    private String alias(String subject) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(aliasKey);
            return "Player " + HexFormat.of().formatHex(mac.doFinal(subject.getBytes(StandardCharsets.UTF_8)),0,4);
        } catch (java.security.GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    private static ResponseStatusException invalid() { return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid puzzle result"); }
}
