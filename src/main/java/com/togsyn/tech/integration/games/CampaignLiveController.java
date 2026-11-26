package com.togsyn.tech.integration.games;

import com.togsyn.tech.repo.UserDetailsRepository;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/games-campaign/admin/live")
@ConditionalOnProperty(name = "games.campaign.live.enabled", havingValue = "true")
class CampaignLiveController {
    private final CampaignLiveJobs jobs;
    private final UserDetailsRepository users;

    CampaignLiveController(CampaignLiveJobs jobs, UserDetailsRepository users) { this.jobs = jobs; this.users = users; }

    @GetMapping
    List<CampaignLiveJobs.View> history(@AuthenticationPrincipal Jwt jwt) {
        GamesAccess.admin(users, jwt);
        return jobs.history();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    void enqueue(@AuthenticationPrincipal Jwt jwt, @RequestBody CampaignLiveJobs.Request request) {
        GamesAccess.admin(users, jwt);
        jobs.enqueue(request);
    }
}
