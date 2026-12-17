package com.suryaa.slotwise.service;

import com.suryaa.slotwise.dto.CompleteDemoPaymentRequest;
import com.suryaa.slotwise.dto.PaymentOrderResponse;
import com.suryaa.slotwise.dto.PaymentResponse;
import com.suryaa.slotwise.dto.VerifyDemoPaymentRequest;
import com.suryaa.slotwise.entity.*;
import com.suryaa.slotwise.exception.BusinessException;
import com.suryaa.slotwise.exception.ForbiddenException;
import com.suryaa.slotwise.exception.ResourceNotFoundException;
import com.suryaa.slotwise.repository.AppointmentAuditRepository;
import com.suryaa.slotwise.repository.AppointmentRepository;
import com.suryaa.slotwise.repository.PaymentRepository;
import com.suryaa.slotwise.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
public class PaymentService {

    private static final String DEFAULT_CURRENCY = "INR";

    private final PaymentRepository paymentRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final AppointmentAuditRepository appointmentAuditRepository;
    private final DemoPaymentSigner demoPaymentSigner;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public PaymentService(
            PaymentRepository paymentRepository,
            AppointmentRepository appointmentRepository,
            UserRepository userRepository,
            AppointmentAuditRepository appointmentAuditRepository,
            DemoPaymentSigner demoPaymentSigner,
            Clock clock) {

        this.paymentRepository = paymentRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
        this.appointmentAuditRepository = appointmentAuditRepository;
        this.demoPaymentSigner = demoPaymentSigner;
        this.clock = clock;
    }

    @Transactional
    public PaymentOrderResponse createOrder(Long appointmentId, String patientEmail) {
        User patient = loadActivePatient(patientEmail);

        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));

        if (!appointment.getPatient().getId().equals(patient.getId())) {
            throw new ForbiddenException("You are not allowed to pay for this appointment");
        }

        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new BusinessException(
                    "Only booked appointments can be paid (current status: " + appointment.getStatus() + ")",
                    HttpStatus.CONFLICT
            );
        }

        if (paymentRepository.existsByAppointment_IdAndStatus(appointmentId, PaymentStatus.PAID)) {
            throw new BusinessException("This appointment is already paid", HttpStatus.CONFLICT);
        }

        long amountPaise = toPaise(appointment.getService().getPrice());

        Optional<Payment> existingPending = paymentRepository
                .findFirstByAppointment_IdAndStatusOrderByIdDesc(appointmentId, PaymentStatus.PENDING);

        if (existingPending.isPresent()
                && existingPending.get().getAmountPaise() == amountPaise
                && DEFAULT_CURRENCY.equals(existingPending.get().getCurrency())) {

            return toOrderResponse(existingPending.get(), appointment, patient);
        }

        Payment payment = new Payment();
        payment.setAppointment(appointment);
        payment.setPatient(patient);
        payment.setOrderRef(generateRef("demo_ord_"));
        payment.setAmountPaise(amountPaise);
        payment.setCurrency(DEFAULT_CURRENCY);
        payment.setStatus(PaymentStatus.PENDING);

        Payment saved = paymentRepository.save(payment);
        return toOrderResponse(saved, appointment, patient);
    }

    @Transactional
    public PaymentResponse completeDemoPayment(
            String orderRef,
            CompleteDemoPaymentRequest request,
            String patientEmail) {

        User patient = loadActivePatient(patientEmail);

        Payment payment = paymentRepository.findByOrderRef(orderRef.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Payment order not found"));

        if (!payment.getPatient().getId().equals(patient.getId())) {
            throw new ForbiddenException("You are not allowed to update this payment");
        }

        if (payment.getStatus() == PaymentStatus.PAID) {
            return toResponse(payment);
        }

        if (payment.getStatus() == PaymentStatus.FAILED) {
            throw new BusinessException(
                    "This payment attempt already failed. Please start a new payment.",
                    HttpStatus.CONFLICT
            );
        }

        Appointment appointment = payment.getAppointment();
        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new BusinessException(
                    "Only booked appointments can be paid (current status: " + appointment.getStatus() + ")",
                    HttpStatus.CONFLICT
            );
        }

        payment.setPaymentMethod(request.method());

        if (request.outcome() == CompleteDemoPaymentRequest.Outcome.FAILURE) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(truncate(request.failureReason(), 250));
            return toResponse(paymentRepository.save(payment));
        }

        if (paymentRepository.existsByAppointment_IdAndStatus(appointment.getId(), PaymentStatus.PAID)) {
            throw new BusinessException("This appointment is already paid", HttpStatus.CONFLICT);
        }

        String transactionRef = generateRef("demo_txn_");
        String signature = demoPaymentSigner.sign(payment.getOrderRef(), transactionRef);

        if (!demoPaymentSigner.verify(payment.getOrderRef(), transactionRef, signature)) {
            throw new BusinessException("Payment signature verification failed", HttpStatus.BAD_REQUEST);
        }

        payment.setTransactionRef(transactionRef);
        payment.setSignature(signature);
        payment.setStatus(PaymentStatus.PAID);
        payment.setFailureReason(null);
        payment.setPaidAt(LocalDateTime.now(clock));

        AppointmentStatus oldStatus = appointment.getStatus();
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointmentRepository.save(appointment);

        AppointmentAudit audit = new AppointmentAudit();
        audit.setAppointment(appointment);
        audit.setOldStatus(oldStatus);
        audit.setNewStatus(AppointmentStatus.CONFIRMED);
        audit.setChangedBy(patient);
        audit.setOldAppointmentDate(null);
        audit.setOldStartTime(null);
        audit.setNewAppointmentDate(appointment.getAppointmentDate());
        audit.setNewStartTime(appointment.getStartTime());
        appointmentAuditRepository.save(audit);

        return toResponse(paymentRepository.save(payment));
    }

    @Transactional(readOnly = true)
    public PaymentResponse verifyPayment(VerifyDemoPaymentRequest request, String patientEmail) {
        User patient = loadActivePatient(patientEmail);

        String orderRef = request.orderRef().trim();
        String transactionRef = request.transactionRef().trim();
        String signature = request.signature().trim();

        Payment payment = paymentRepository.findByOrderRef(orderRef)
                .orElseThrow(() -> new ResourceNotFoundException("Payment order not found"));

        if (!payment.getPatient().getId().equals(patient.getId())) {
            throw new ForbiddenException("You are not allowed to verify this payment");
        }

        if (!demoPaymentSigner.verify(orderRef, transactionRef, signature)) {
            throw new BusinessException("Invalid payment signature", HttpStatus.BAD_REQUEST);
        }

        if (payment.getStatus() != PaymentStatus.PAID
                || !transactionRef.equals(payment.getTransactionRef())) {
            throw new BusinessException(
                    "Payment record does not match transaction reference",
                    HttpStatus.CONFLICT
            );
        }

        return toResponse(payment);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getMyPayments(String patientEmail) {
        User patient = loadActivePatient(patientEmail);
        return paymentRepository
                .findByPatient_IdOrderByCreatedAtDescIdDesc(patient.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private User loadActivePatient(String patientEmail) {
        User patient = userRepository.findByEmail(patientEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));

        if (patient.getRole() != Role.PATIENT || !patient.isActive()) {
            throw new BusinessException(
                    "Only active patients can access payments",
                    HttpStatus.FORBIDDEN
            );
        }
        return patient;
    }

    private long toPaise(BigDecimal price) {
        if (price == null) {
            throw new BusinessException("Service price is missing", HttpStatus.BAD_REQUEST);
        }
        long paise;
        try {
            paise = price.multiply(BigDecimal.valueOf(100))
                    .setScale(0, RoundingMode.UNNECESSARY)
                    .longValueExact();
        } catch (ArithmeticException ex) {
            throw new BusinessException(
                    "Service price must have at most 2 decimal places",
                    HttpStatus.BAD_REQUEST
            );
        }
        if (paise < 100L) {
            throw new BusinessException(
                    "Online payment requires a minimum amount of Rs. 1.00",
                    HttpStatus.BAD_REQUEST
            );
        }
        return paise;
    }

    private String generateRef(String prefix) {
        byte[] bytes = new byte[8];
        secureRandom.nextBytes(bytes);
        return prefix + HexFormat.of().formatHex(bytes);
    }

    private String truncate(String value, int maxLen) {
        if (value == null || value.isBlank()) {
            return "Simulated payment decline (Demo)";
        }
        String clean = value.trim();
        return clean.length() > maxLen ? clean.substring(0, maxLen) : clean;
    }

    private PaymentOrderResponse toOrderResponse(
            Payment payment,
            Appointment appointment,
            User patient) {

        return new PaymentOrderResponse(
                payment.getId(),
                appointment.getId(),
                appointment.getService().getName(),
                patient.getFullName(),
                payment.getOrderRef(),
                payment.getAmountPaise(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getPaidAt()
        );
    }

    private PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getAppointment().getId(),
                payment.getOrderRef(),
                payment.getTransactionRef(),
                payment.getPaymentMethod(),
                payment.getAmountPaise(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getFailureReason(),
                payment.getPaidAt(),
                payment.getAppointment().getStatus()
        );
    }
}