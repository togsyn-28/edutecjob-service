package com.togsyn.tech.controller;

import com.togsyn.tech.dto.PayRequestDTO;
import com.togsyn.tech.dto.RazorpayVerifyRequestDto;
import com.togsyn.tech.dto.RechargeRequestDto;
import com.togsyn.tech.dto.WalletBalanceDTO;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.Wallet;
import com.togsyn.tech.entity.WalletTransaction;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.CurrencyRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.service.WalletService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {

    private static final Logger logger = LoggerFactory.getLogger(WalletController.class);

    @Autowired private WalletService walletService;
    @Autowired private UserDetailsRepository userDetailsRepository;


    // Matches the pattern used throughout UserController: jwt.getSubject() is the
    // business userId (String); WalletService keys off UserDetails.id (Long).
    private Long resolveUserId(Jwt jwt) {
        String callerUserId = jwt.getSubject();
        UserDetails user = userDetailsRepository.findByUserId(callerUserId);
        if (user == null) {
            logger.warn("JWT subject did not resolve to a known user. sub:{}", callerUserId);
            throw new UnauthorizedAccessException("User not recognized");
        }
        return user.getId();
    }

    @PostMapping("/create")
    public ResponseEntity<Wallet> createWallet(@AuthenticationPrincipal Jwt jwt) {
        Long userId = resolveUserId(jwt);
        logger.info("Create wallet request received. userId:{}", userId);
        return ResponseEntity.ok(walletService.createWallet(userId));
    }

    @PostMapping("/recharge")
    public ResponseEntity<Map<String, Object>> rechargeWallet(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Authorization") String authHeader,
            @Valid @RequestBody RechargeRequestDto request) {

        Long userId = resolveUserId(jwt);
        logger.info("Recharge request received. userId:{} amount:{} method:{}",
                userId, request.getAmount(), request.getMethod());

        Map<String, Object> paymentResponse =
                walletService.initiateRecharge(userId, request.getAmount(), request.getMethod(), authHeader);
        return ResponseEntity.ok(paymentResponse);
    }

    @PostMapping("/razorpay/verify")
    public ResponseEntity<BigDecimal> verifyRazorpayPayment(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody RazorpayVerifyRequestDto request) {

        Long userId = resolveUserId(jwt);

        Wallet wallet =
                walletService.verifyAndCreditRazorpay(
                        userId,
                        request
                );

        return ResponseEntity.ok(
                wallet.getBalance()
        );
    }

    @PostMapping("/pay")
    public ResponseEntity<Wallet> payFromWallet(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PayRequestDTO request) {

        Long userId = resolveUserId(jwt);
        logger.info("Pay-from-wallet request received. userId:{} amount:{}", userId, request.getAmount());
        return ResponseEntity.ok(walletService.payFromWallet(userId, request.getAmount()));
    }

    @GetMapping("/balance")
    public ResponseEntity<WalletBalanceDTO> getBalance(
            @AuthenticationPrincipal Jwt jwt) {

        Long userId = resolveUserId(jwt);

        return ResponseEntity.ok(
                walletService.getWalletBalance(userId)
        );
    }

    // Derived from the caller's OWN wallet currency (never a client-supplied
    // currency code) — a flat INR-scaled minimum forced foreign-currency
    // users to recharge far more than they needed, since e.g. $1/€1 is
    // already worth several times ₹10.
    @GetMapping("/recharge-minimum")
    public ResponseEntity<Map<String, Object>> getRechargeMinimum(@AuthenticationPrincipal Jwt jwt) {
        Long userId = resolveUserId(jwt);
        return ResponseEntity.ok(walletService.getRechargeMinimum(userId));
    }


    @GetMapping("/transactions")
    public ResponseEntity<List<WalletTransaction>> getTransactions(@AuthenticationPrincipal Jwt jwt) {
        Long userId = resolveUserId(jwt);
        return ResponseEntity.ok(walletService.getTransactions(userId));
    }

    // /update-balance removed permanently — superseded by /razorpay/verify and the
    // Stripe webhook handler, both of which use a server-trusted PaymentOrder amount.
}