package com.togsyn.tech.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class RechargeRequestDto {

    @Positive(message = "Amount must be greater than 0")
    @Max(value = 100000, message = "Amount exceeds maximum allowed recharge limit")
    private Integer amount;
    @NotBlank(message = "Payment method is required")
    private String method; // razorpay | stripe

}
