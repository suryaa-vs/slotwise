package com.suryaa.slotwise.dto;

import com.suryaa.slotwise.entity.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CompleteDemoPaymentRequest(
        @NotNull(message = "Payment method is required")
        PaymentMethod method,

        @NotNull(message = "Payment outcome is required")
        Outcome outcome,

        @Size(max = 255)
        String failureReason
) {
    public enum Outcome {
        SUCCESS,
        FAILURE
    }
}