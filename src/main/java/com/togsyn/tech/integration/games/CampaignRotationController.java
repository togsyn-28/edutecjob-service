package com.togsyn.tech.integration.games;

import com.togsyn.tech.repo.UserDetailsRepository;
import java.sql.Array;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/games-campaign/admin/rotation")
@ConditionalOnProperty(name = "games.campaign.enabled", havingValue = "true")
class CampaignRotationController {
    static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    static final List<String> CATEGORIES = List.of("zip","tango","queens","sudoku","number-maze",
            "number-connect","arithmetic","nonogram","sliding","patterns");
    record Rotation(String effectiveDay, List<String> categories) {}
    private final JdbcTemplate db;
    private final UserDetailsRepository users;

    CampaignRotationController(JdbcTemplate db, UserDetailsRepository users) { this.db = db; this.users = users; }

    @GetMapping
    List<Rotation> history(@AuthenticationPrincipal Jwt jwt) {
        GamesAccess.admin(users, jwt);
        return db.query("SELECT effective_day,categories FROM games_campaign_rotation ORDER BY effective_day",
                (rs, i) -> new Rotation(rs.getString(1), List.of((String[]) rs.getArray(2).getArray())));
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@AuthenticationPrincipal Jwt jwt, @RequestBody Rotation rotation) {
        GamesAccess.admin(users, jwt);
        if (rotation.categories() == null || rotation.categories().isEmpty()
                || rotation.categories().stream().anyMatch(java.util.Objects::isNull)
                || new HashSet<>(rotation.categories()).size() != rotation.categories().size()
                || !CATEGORIES.containsAll(rotation.categories()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        LocalDate effective;
        try { effective = LocalDate.parse(rotation.effectiveDay()); }
        catch (RuntimeException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST); }
        LocalDate today = LocalDate.now(INDIA);
        if (!effective.isAfter(today) || effective.isAfter(today.plusDays(365)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a future date within one year");
        db.update(connection -> {
            var statement = connection.prepareStatement("""
                    INSERT INTO games_campaign_rotation(effective_day,categories) VALUES (?,?)
                    ON CONFLICT(effective_day) DO UPDATE SET categories=EXCLUDED.categories
                    """);
            statement.setObject(1, effective);
            Array items = connection.createArrayOf("text", rotation.categories().toArray(String[]::new));
            statement.setArray(2, items);
            return statement;
        });
    }
}
