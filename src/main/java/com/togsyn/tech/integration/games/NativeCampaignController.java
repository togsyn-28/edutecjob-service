package com.togsyn.tech.integration.games;

import com.togsyn.tech.repo.UserDetailsRepository;
import java.io.IOException;
import java.time.LocalDate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/games-campaign/admin/native")
@ConditionalOnProperty(name="games.campaign.native.enabled", havingValue="true")
class NativeCampaignController {
    private final NativeCampaign campaign;
    private final UserDetailsRepository users;

    NativeCampaignController(NativeCampaign campaign,UserDetailsRepository users) {
        this.campaign=campaign; this.users=users;
    }

    @GetMapping
    NativeCampaign.Dashboard dashboard(@AuthenticationPrincipal Jwt jwt,@RequestParam LocalDate start) {
        GamesAccess.admin(users,jwt);
        return campaign.dashboard(date(start));
    }

    @PutMapping
    void settings(@AuthenticationPrincipal Jwt jwt,@RequestBody NativeCampaign.Settings settings) {
        GamesAccess.admin(users,jwt);
        campaign.save(settings);
    }

    @PostMapping("/pause")
    void pause(@AuthenticationPrincipal Jwt jwt) {
        GamesAccess.admin(users,jwt);
        campaign.pause();
    }

    @PostMapping("/inventory")
    void prepare(@AuthenticationPrincipal Jwt jwt,@RequestParam LocalDate start) {
        GamesAccess.admin(users,jwt);
        campaign.inventory(date(start));
    }

    @PostMapping("/approve")
    void approve(@AuthenticationPrincipal Jwt jwt,@RequestParam LocalDate day,@RequestParam String channel) {
        GamesAccess.admin(users,jwt);
        campaign.approve(date(day),channel);
    }

    @GetMapping("/engagement")
    CampaignGraph.Engagement engagement(@AuthenticationPrincipal Jwt jwt,@RequestParam LocalDate day,@RequestParam String channel) {
        GamesAccess.admin(users,jwt);
        return campaign.engagement(date(day),channel);
    }

    @GetMapping("/asset")
    ResponseEntity<byte[]> asset(@AuthenticationPrincipal Jwt jwt,@RequestParam LocalDate day,
                                 @RequestParam String channel,@RequestParam(defaultValue="false") boolean reveal)
            throws IOException,InterruptedException {
        GamesAccess.admin(users,jwt);
        byte[] bytes=campaign.asset(date(day),channel,reveal);
        MediaType type="reel".equals(channel)?MediaType.valueOf("video/mp4"):MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(type).body(bytes);
    }

    private LocalDate date(LocalDate day) {
        if(day.getYear()<2026 || day.getYear()>2099)
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST);
        return day;
    }
}
