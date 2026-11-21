package com.togsyn.tech.integration.instagram;

import static com.togsyn.tech.integration.instagram.InstagramOAuthState.*;

import com.togsyn.tech.repo.UserDetailsRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/integrations/instagram")
@ConditionalOnProperty(name = "integration.instagram.enabled", havingValue = "true")
class InstagramOAuthController {
    private static final String COOKIE = "__Host-etj-instagram-oauth";
    private static final String STATUS_PAGE = "https://www.edutecjob.com/admin-dashboard/instagram";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final InstagramOAuthStore store;
    private final InstagramMetaClient meta;
    private final UserDetailsRepository users;
    private final SecretKeySpec key;

    InstagramOAuthController(InstagramOAuthStore store, InstagramMetaClient meta, UserDetailsRepository users,
                             @Value("${integration.instagram.token-key}") String encodedKey) {
        this.store = store;
        this.meta = meta;
        this.users = users;
        byte[] bytes = Base64.getDecoder().decode(encodedKey);
        if (bytes.length != 32) throw new IllegalArgumentException("Instagram token key must be 32 bytes");
        this.key = new SecretKeySpec(bytes, "AES");
    }

    @PostMapping("/connect")
    ResponseEntity<Map<String, String>> connect(@AuthenticationPrincipal Jwt jwt) {
        String subject = requireAdmin(jwt);
        Instant now = Instant.now();
        Instant expiry = expiresAt(now, jwt.getExpiresAt());
        String state = randomValue();
        String session = randomValue();
        store.begin(UUID.randomUUID(), subject, digest(state), digest(session), expiry);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie(session, Duration.between(now, expiry)).toString())
                .body(Map.of("authorizationUrl", meta.authorize(state)));
    }

    @GetMapping("/callback")
    ResponseEntity<Void> callback(HttpServletRequest request,
                                 @CookieValue(name = COOKIE, required = false) String session) {
        String state = only(request, "state");
        if (!validShape(state) || !validShape(session)) return invalid();
        var attempt = store.consume(digest(state), digest(session), Instant.now()).orElse(null);
        if (attempt == null) return invalid();
        String outcome = "failed";
        try {
            String code = only(request, "code");
            if ("access_denied".equals(only(request, "error"))) {
                outcome = "denied";
            } else if (!request.getParameterMap().containsKey("error") && code != null
                    && !code.isBlank() && code.length() <= 4096 && isAdmin(attempt.subject())) {
                var token = meta.exchange(code);
                if (isAdmin(attempt.subject()) && store.finish(attempt.id(), token.userId(), token.username(),
                        token.portfolioId(), token.configId(), encrypt(token), token.expiresAt(), Instant.now())) {
                    outcome = "connected";
                }
            }
        } catch (RuntimeException e) {
            // Provider/DB errors must not serialize the callback parameters or exchange details.
        } finally {
            store.cancel(attempt.id());
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER)
                .location(URI.create(STATUS_PAGE + "?result=" + outcome))
                .cacheControl(CacheControl.noStore()).header("Referrer-Policy", "no-referrer")
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString()).build();
    }

    @GetMapping("/status")
    ResponseEntity<InstagramOAuthStore.Status> status(@AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(store.status(Instant.now()));
    }

    @DeleteMapping("/connection")
    ResponseEntity<Void> disconnect(@AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);
        store.disconnect();
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    private String requireAdmin(Jwt jwt) {
        if (jwt == null || jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(Instant.now())
                || !isAdmin(jwt.getSubject())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return jwt.getSubject();
    }

    private boolean isAdmin(String subject) {
        if (subject == null || subject.isBlank()) return false;
        var user = users.findByUserId(subject);
        return user != null && Boolean.TRUE.equals(user.getActive()) && users.isAdmin(user.getId());
    }

    private byte[] encrypt(InstagramMetaClient.Token token) {
        byte[] nonce = new byte[12];
        RANDOM.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
            String context = token.configId() + ":" + token.portfolioId() + ":" + token.userId();
            cipher.updateAAD(context.getBytes(StandardCharsets.US_ASCII));
            byte[] encrypted = cipher.doFinal(token.secret().getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.allocate(1 + nonce.length + encrypted.length)
                    .put((byte) 2).put(nonce).put(encrypted).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Instagram token encryption failed");
        }
    }

    private static String only(HttpServletRequest request, String parameter) {
        String[] values = request.getParameterValues(parameter);
        return values != null && values.length == 1 ? values[0] : null;
    }

    private static ResponseCookie cookie(String value, Duration age) {
        return ResponseCookie.from(COOKIE, value).httpOnly(true).secure(true).path("/")
                .sameSite("Lax").maxAge(age).build();
    }

    private static ResponseEntity<Void> invalid() {
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore())
                .header("Referrer-Policy", "no-referrer").build();
    }
}
