package com.togsyn.tech.controller;

import com.togsyn.tech.dto.CertificateDTO;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.service.CertificateService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/certificates")
@RequiredArgsConstructor
public class CertificateController {

    private final CertificateService certificateService;
    private final UserDetailsRepository userDetailsRepository;

    @GetMapping
    public ResponseEntity<List<CertificateDTO>> myCertificates(@AuthenticationPrincipal Jwt jwt) {
        UserDetails userDetails = userDetailsRepository.findByUserId(jwt.getSubject());
        if (userDetails == null) {
            return ResponseEntity.ok(List.of());
        }
        return ResponseEntity.ok(certificateService.listForUser(userDetails.getId()));
    }

    // No @AuthenticationPrincipal -- public, see SecurityConfig. 404 (not
    // 401/403) for an unknown code, since this is a lookup, not an
    // authorization check.
    @GetMapping("/verify/{code}")
    public ResponseEntity<CertificateDTO> verify(@PathVariable String code) {
        return certificateService.findByVerificationCode(code)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
