package com.togsyn.tech.controller;

import com.togsyn.tech.dto.AdminDashboardDTO;
import com.togsyn.tech.dto.AdminWalletTransactionDTO;
import com.togsyn.tech.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Admin dashboard data. Every endpoint requires a logged-in caller holding
 * role_admin; none of these paths are in SecurityConfig's permitAll list.
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/stats")
    public ResponseEntity<AdminDashboardDTO> getDashboardStats(
            @AuthenticationPrincipal Jwt jwt) {

        if (!isAdmin(jwt)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        return ResponseEntity.ok(adminService.getDashboardStats());
    }

    @GetMapping("/wallet-transactions")
    public ResponseEntity<List<AdminWalletTransactionDTO>> getWalletTransactions(
            @AuthenticationPrincipal Jwt jwt) {

        if (!isAdmin(jwt)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        return ResponseEntity.ok(adminService.getWalletTransactions());
    }

    private boolean isAdmin(Jwt jwt) {
        return jwt != null && adminService.isAdmin(jwt.getSubject());
    }

}
