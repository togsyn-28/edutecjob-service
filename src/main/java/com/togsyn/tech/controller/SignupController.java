package com.togsyn.tech.controller;

import com.togsyn.tech.dto.ForgotPasswordRequest;
import com.togsyn.tech.dto.RoleDTO;
import com.togsyn.tech.dto.SignupRequestDTO;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.service.AuthService;
import com.togsyn.tech.service.SignUpService;
import com.togsyn.tech.utility.ClientIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    @PostMapping("/signup")
    public ResponseEntity<?> signup(@Valid @RequestBody SignupRequestDTO request) {
        signUpService.signup(request);
        return ResponseEntity.ok(Map.of("message", "User registered successfully"));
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
}