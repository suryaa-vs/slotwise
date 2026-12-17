package com.suryaa.slotwise.dto;

import com.suryaa.slotwise.entity.AppointmentStatus;
import com.suryaa.slotwise.entity.PaymentMethod;
import com.suryaa.slotwise.entity.PaymentStatus;

import java.time.LocalDateTime;

public record PaymentResponse(
        Long paymentId,
        Long appointmentId,
        String orderRef,
        String transactionRef,
        PaymentMethod paymentMethod,
        Long amountPaise,
        String currency,
        PaymentStatus status,
        String failureReason,
        LocalDateTime paidAt,
        AppointmentStatus appointmentStatus
) {}