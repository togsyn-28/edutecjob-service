package com.togsyn.tech.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@Slf4j
public class PaymentRefundService {

    public void refundRazorpay(
            String paymentId,
            BigDecimal amount) {

        log.info(
                "Refund requested for Razorpay paymentId:{} amount:{}",
                paymentId,
                amount
        );
    }

    public void refundStripe(
            String paymentIntentId,
            BigDecimal amount) {

        log.info(
                "Refund requested for Stripe paymentIntentId:{} amount:{}",
                paymentIntentId,
                amount
        );
    }
}