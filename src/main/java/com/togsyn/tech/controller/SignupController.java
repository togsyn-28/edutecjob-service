package com.togsyn.tech.controller;

import com.togsyn.tech.dto.ForgotPasswordRequest;
import com.togsyn.tech.dto.RoleDTO;
import com.togsyn.tech.dto.SignupRequestDTO;
import com.togsyn.tech.dto.SocialProvisionRequestDTO;
import com.togsyn.tech.exception.RateLimitExceededException;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.service.AuthService;
import com.togsyn.tech.service.RateLimitService;
import com.togsyn.tech.service.SignUpService;
import com.togsyn.tech.service.UserQueryService;
import com.togsyn.tech.utility.ClientIpUtil;
import com.togsyn.tech.utility.LogMaskingUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class SignupController {

    private static final Logger logger = LoggerFactory.getLogger(SignupController.class);

    private final AuthService authService;
    private final RoleRepository roleRepository;
    private final SignUpService signUpService;
    private final UserQueryService userQueryService;
    private final RateLimitService rateLimitService;

    // Priority-3 launch-readiness fix: signup had no rate limiting at all
    // (forgot-password and resend-verification-email already did, via the
    // same RateLimitService) -- a real automated-signup-abuse surface with
    // paid traffic about to start arriving. Checked before any Keycloak/DB
    // work happens, same position AuthService's own two rate-limited flows
    // use. Doesn't change signup's existing "email already exists"
    // behavior or response shape for a legitimate request within budget.
    @PostMapping("/signup")
    public ResponseEntity<?> signup(@Valid @RequestBody SignupRequestDTO request, HttpServletRequest httpRequest) {
        String clientIp = ClientIpUtil.resolveClientIp(httpRequest);
        String maskedEmail = LogMaskingUtil.maskEmail(request.getEmail());
        if (!rateLimitService.tryConsumeSignup(request.getEmail(), clientIp)) {
            logger.warn("Signup rate limit exceeded. email={}, ip={}", maskedEmail, clientIp);
            throw new RateLimitExceededException("Too many signup attempts. Please try again later.");
        }
        signUpService.signup(request);
        return ResponseEntity.ok(Map.of("message", "User registered successfully"));
    }

    /**
     * Called once, right after a user's first successful federated (Google)
     * login, to create the local profile + wallet that signup() would
     * normally have created already — see SignUpService.provisionSocialUser
     * for why this can't just happen automatically inside Keycloak.
     * Authenticated (not in the permitAll list below): the caller must
     * already hold a valid Keycloak-issued token from completing the Google
     * login, and identity/email/name are read from that token, not trusted
     * from the request body.
     */
    @PostMapping("/provision-social-user")
    public ResponseEntity<?> provisionSocialUser(@Valid @RequestBody SocialProvisionRequestDTO request,
                                                  @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        logger.info("Provisioning social login profile :: userId={}", userId);

        signUpService.provisionSocialUser(
                userId,
                jwt.getClaimAsString("email"),
                jwt.getClaimAsString("given_name"),
                jwt.getClaimAsString("family_name"),
                request.getPhone(),
                request.getMobileCountryId()
        );

        return ResponseEntity.ok(userQueryService.getUserByUserId(userId));
    }

    @GetMapping("/roles")
    public List<RoleDTO> getRoles() {
        return roleRepository.findAll().stream()
                .map(r -> new RoleDTO(r.getRoleId(), r.getRoleName(), r.getRoleCode()))
                .toList();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request,
                                            HttpServletRequest httpRequest) {
        String clientIp = ClientIpUtil.resolveClientIp(httpRequest);
        logger.info("Received forgot-password request. ip={}", clientIp);

        authService.sendResetPasswordEmail(request.getEmail(), clientIp);

        // Same response regardless of whether the email was registered,
        // sent successfully, or failed internally on the Keycloak side —
        // see AuthService.sendResetPasswordEmail for the anti-enumeration logic.
        return ResponseEntity.ok(Map.of("message",
                "If an account exists for this email, a password reset link has been sent."));
    }

    @PostMapping("/resend-verification-email")
    public ResponseEntity<?> resendVerificationEmail(@Valid @RequestBody ForgotPasswordRequest request,
                                                       HttpServletRequest httpRequest) {
        String clientIp = ClientIpUtil.resolveClientIp(httpRequest);
        logger.info("Received resend-verification-email request. ip={}", clientIp);

        authService.resendVerificationEmail(request.getEmail(), clientIp);

        // Same anti-enumeration reasoning as forgot-password: identical
        // response regardless of whether the email was registered.
        return ResponseEntity.ok(Map.of("message",
                "If an account exists for this email, a verification link has been sent."));
    }
}