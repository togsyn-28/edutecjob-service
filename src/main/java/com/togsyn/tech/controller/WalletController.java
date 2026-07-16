package com.togsyn.tech.controller;
import com.togsyn.tech.service.WalletService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.List;
import com.togsyn.tech.entity.Wallet;
import com.togsyn.tech.entity.WalletTransaction;

@RestController
@RequestMapping("/api/wallet")
public class WalletController {
    private static final Logger logger= LoggerFactory.getLogger(WalletController.class);

    @Autowired
    private WalletService walletService;

    // Create wallet
    @PostMapping("/create/{userId}")
    public ResponseEntity<Wallet> createWallet(@PathVariable Long userId) {
        return ResponseEntity.ok(walletService.createWallet(userId));
    }

    // Recharge wallet (calls payment service)
    @PostMapping("/recharge")
    public ResponseEntity<Map<String, Object>> rechargeWallet(
            @RequestHeader("Authorization") String authHeader,
            @RequestParam Long userId,
            @RequestParam Integer amount,
            @RequestParam String method) {
        // method = "razorpay" or "stripe"
        logger.info("Recharge request received. userId:{} amount:{} method:{}", userId, amount, method);

        Map<String, Object> paymentResponse = walletService.initiateRecharge(userId, amount, method, authHeader);
        return ResponseEntity.ok(paymentResponse);
    }

    // Deduct payment
    @PostMapping("/pay")
    public ResponseEntity<Wallet> payFromWallet(@RequestParam Long userId,
                                                @RequestParam Integer amount) {
        return ResponseEntity.ok(walletService.payFromWallet(userId, amount));
    }

    // Get balance
    @GetMapping("/balance/{userId}")
    public ResponseEntity<Integer> getBalance(@PathVariable Long userId) {
        return ResponseEntity.ok(walletService.getBalance(userId));
    }

    // Get transactions
    @GetMapping("/transactions/{userId}")
    public ResponseEntity<List<WalletTransaction>> getTransactions(@PathVariable Long userId) {
        return ResponseEntity.ok(walletService.getTransactions(userId));
    }

    @PostMapping("/update-balance")
    public ResponseEntity<String> updateBalance(@RequestBody Map<String, Object> payload) {
        Long userId = Long.valueOf(payload.get("userId").toString());
        Integer amount = Integer.valueOf(payload.get("amount").toString());
        walletService.rechargeWallet(userId, amount);
        return ResponseEntity.ok("Balance updated after payment success");
    }

}
