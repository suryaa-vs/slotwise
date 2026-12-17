package com.suryaa.slotwise.dto;

import jakarta.validation.constraints.NotBlank;

public record VerifyDemoPaymentRequest(
        @NotBlank(message = "Order reference is required")
        String orderRef,

        @NotBlank(message = "Transaction reference is required")
        String transactionRef,

        @NotBlank(message = "Signature is required")
        String signature
) {}