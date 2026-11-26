package com.togsyn.tech.integration.games;

import com.togsyn.tech.repo.UserDetailsRepository;
import java.io.IOException;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/games-campaign/admin/media")
@ConditionalOnProperty(name = "games.campaign.media.enabled", havingValue = "true")
class CampaignMediaController {
    private final CampaignMedia media;
    private final UserDetailsRepository users;

    CampaignMediaController(CampaignMedia media, UserDetailsRepository users) {
        this.media = media;
        this.users = users;
    }

    @GetMapping
    ResponseEntity<Void> available(@AuthenticationPrincipal Jwt jwt) {
        GamesAccess.admin(users, jwt);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @PostMapping("/{channel}")
    ResponseEntity<Map<String, String>> upload(@PathVariable String channel, @RequestParam MultipartFile file,
                                                @AuthenticationPrincipal Jwt jwt) throws IOException {
        GamesAccess.admin(users, jwt);
        if (file.getSize() > ("reel".equals(channel) ? CampaignMedia.MAX_VIDEO : CampaignMedia.MAX_IMAGE))
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE);
        var asset = media.put(channel, file.getContentType(), file.getBytes());
        Map<String,String> result = "result".equals(channel)
                ? Map.of("key", asset.key(), "type", asset.type(), "shareUrl", media.fetchUrl(asset.key()).toASCIIString())
                : Map.of("key", asset.key(), "type", asset.type());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
    }
}
