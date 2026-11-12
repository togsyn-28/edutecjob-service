package com.togsyn.tech.controller;

import com.togsyn.tech.service.GdEditorialPreviewService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@RestController
@RequestMapping("/admin/editorial/gd")
@Profile("gd-editorial-preview & !prod & !production")
@ConditionalOnProperty(name="academy.gd-editorial-preview.enabled", havingValue="true")
public class GdEditorialPreviewController {
    private final GdEditorialPreviewService service;
    public GdEditorialPreviewController(GdEditorialPreviewService service) { this.service=service; }
    private String subject(Jwt jwt) {
        if(jwt==null || jwt.getSubject()==null) throw new ResponseStatusException(UNAUTHORIZED);
        return jwt.getSubject();
    }
    private <T> ResponseEntity<T> response(T value) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(value);
    }
    @GetMapping("/plans")
    public ResponseEntity<?> plans(@AuthenticationPrincipal Jwt jwt) {return response(service.plans(subject(jwt)));}
    @PostMapping("/reviews")
    public ResponseEntity<?> create(@AuthenticationPrincipal Jwt jwt,@RequestBody String body) {
        return response(service.create(subject(jwt),body));
    }
    @GetMapping("/reviews/{id}")
    public ResponseEntity<?> state(@AuthenticationPrincipal Jwt jwt,@PathVariable String id) {
        return response(service.state(subject(jwt),id));
    }
    @PutMapping("/reviews/{id}/responses/{questionId}")
    public ResponseEntity<?> save(@AuthenticationPrincipal Jwt jwt,@PathVariable String id,
                                 @PathVariable String questionId,@RequestBody String body) {
        return response(service.save(subject(jwt),id,questionId,body));
    }
    @PostMapping("/reviews/{id}/finalize")
    public ResponseEntity<?> finish(@AuthenticationPrincipal Jwt jwt,@PathVariable String id,
                                   @RequestBody(required=false) String body) {
        return response(service.finish(subject(jwt),id,body));
    }
    @GetMapping("/reviews/{id}/result")
    public ResponseEntity<?> result(@AuthenticationPrincipal Jwt jwt,@PathVariable String id) {
        return response(service.result(subject(jwt),id));
    }
}
