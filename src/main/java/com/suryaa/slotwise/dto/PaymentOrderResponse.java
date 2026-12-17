package com.suryaa.slotwise.dto;

import com.suryaa.slotwise.entity.PaymentStatus;

import java.time.LocalDateTime;

public record PaymentOrderResponse(
        Long paymentId,
        Long appointmentId,
        String serviceName,
        String patientName,
        String orderRef,
        Long amountPaise,
        String currency,
        PaymentStatus status,
        LocalDateTime paidAt
) {}