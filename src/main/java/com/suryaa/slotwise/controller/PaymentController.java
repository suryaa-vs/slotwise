package com.suryaa.slotwise.controller;

import com.suryaa.slotwise.dto.*;
import com.suryaa.slotwise.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/orders")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<PaymentOrderResponse> createOrder(
            @Valid @RequestBody CreatePaymentOrderRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                paymentService.createOrder(
                        request.appointmentId(),
                        authentication.getName()
                )
        );
    }

    @PostMapping("/orders/{orderRef}/complete")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<PaymentResponse> completeDemoPayment(
            @PathVariable String orderRef,
            @Valid @RequestBody CompleteDemoPaymentRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                paymentService.completeDemoPayment(
                        orderRef,
                        request,
                        authentication.getName()
                )
        );
    }

    @PostMapping("/verify")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<PaymentResponse> verifyPayment(
            @Valid @RequestBody VerifyDemoPaymentRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                paymentService.verifyPayment(
                        request,
                        authentication.getName()
                )
        );
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<List<PaymentResponse>> getMyPayments(
            Authentication authentication) {

        return ResponseEntity.ok(
                paymentService.getMyPayments(authentication.getName())
        );
    }
}