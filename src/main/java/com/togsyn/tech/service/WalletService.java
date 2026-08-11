package com.togsyn.tech.service;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.InsufficientBalanceException;
import com.togsyn.tech.exception.WalletNotFoundException;
import com.togsyn.tech.repo.WalletRepository;
import com.togsyn.tech.repo.WalletTransactionRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import org.springframework.web.client.RestTemplate;
import com.togsyn.tech.entity.Wallet;
import com.togsyn.tech.entity.WalletTransaction;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;

@Service
public class WalletService {

    private static final Logger logger = LoggerFactory.getLogger(WalletService.class);

    @Autowired
    private WalletRepository walletRepo;

    @Autowired
    private WalletTransactionRepository txnRepo;

    @Autowired
    private UserDetailsRepository userDetailsRepository;


    public Wallet createWallet(Long userId) {
        UserDetails user = userDetailsRepository.findById(userId).orElseThrow();
        Wallet wallet = new Wallet();
        wallet.setUserDetails(user);
        wallet.setBalance(0.0);
        return walletRepo.save(wallet);
    }

    public Wallet rechargeWallet(Long userId, Double amount) {
        Wallet wallet = walletRepo.findByUserDetails_Id(userId);
        if (wallet == null) {
            UserDetails user= userDetailsRepository.findById(userId).orElseThrow(() ->
                    new RuntimeException("User not found"));
            wallet = new Wallet();
            wallet.setUserDetails(user);
            wallet.setBalance(0.0);
            wallet = walletRepo.save(wallet);
            logger.info("Wallet auto-created for userId:{}",userId);

        }
        wallet.setBalance(wallet.getBalance() + amount);
        walletRepo.save(wallet);
        logger.info("Wallet recharged successfully. userId:{} amount:{} balance:{}", userId, amount, wallet.getBalance());

        WalletTransaction txn =
                WalletTransaction.builder()
                        .walletId(wallet.getWalletId())
                        .amount(amount)
                        .txnType("RECHARGE")
                        .status("SUCCESS")
                        .build();
        txnRepo.save(txn);

        return wallet;
    }

    public Wallet payFromWallet(Long userId, Double amount) {
        Wallet wallet = walletRepo.findByUserDetails_Id(userId);
        if (wallet == null) {
            logger.warn("Wallet not found for userId:{}", userId);
            throw new WalletNotFoundException("Wallet not found");
        }
        if (wallet.getBalance() < amount) {
            logger.warn("Insufficient balance. userId:{} balance:{} amount:{}", userId, wallet.getBalance(), amount);

            throw new InsufficientBalanceException("Insufficient balance");
        }
        wallet.setBalance(wallet.getBalance() - amount);
        walletRepo.save(wallet);
        logger.info("Wallet payment successful. userId:{} amount:{} remainingBalance:{}", userId, amount, wallet.getBalance());

        WalletTransaction txn =
                WalletTransaction.builder()
                        .walletId(wallet.getWalletId())
                        .amount(amount)
                        .txnType("RECHARGE")
                        .status("SUCCESS")
                        .build();
        txnRepo.save(txn);

        return wallet;
    }

    public Double getBalance(Long userId) {
        Wallet wallet = walletRepo.findByUserDetails_Id(userId);

        if (wallet == null) {
            return 0.0;
        }

        return wallet.getBalance();
    }


    public List<WalletTransaction> getTransactions(Long userId) {

        Wallet wallet = walletRepo.findByUserDetails_Id(userId);

        if (wallet == null) {
            return List.of();
        }

        return txnRepo.findByWalletId(wallet.getWalletId());
    }


    public Map<String, Object> initiateRecharge(Long userId, Integer amount, String method, String accessToken) {
        String url;
        logger.info("Initiating recharge. userId:{} amount:{} method:{}", userId, amount, method);
        Map<String, Object> payload = new HashMap<>();
        payload.put("amount", amount);
        payload.put("currency", method.equals("razorpay") ? "INR" : "usd");

        HttpHeaders headers = new HttpHeaders();
        if (accessToken.startsWith("Bearer ")) {
            accessToken = accessToken.substring(7);
        }
        headers.setBearerAuth(accessToken);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

        if (method.equals("razorpay")) {
            url = "http://localhost:8081/api/payments/razorpay/create-order";
        } else {
            url = "http://localhost:8081/api/payments/stripe/create-checkout-session";
        }

        RestTemplate restTemplate = new RestTemplate();
        logger.info("Calling payment service. url:{}", url);
        Map<String, Object> response = restTemplate.postForObject(url, entity, Map.class);

        return response;
    }

}
