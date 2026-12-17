package com.suryaa.slotwise.repository;

import com.suryaa.slotwise.entity.Payment;
import com.suryaa.slotwise.entity.PaymentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @EntityGraph(attributePaths = {"appointment", "patient"})
    Optional<Payment> findByOrderRef(String orderRef);

    @EntityGraph(attributePaths = {"appointment"})
    List<Payment> findByPatient_IdOrderByCreatedAtDescIdDesc(Long patientId);

    Optional<Payment> findFirstByAppointment_IdAndStatusOrderByIdDesc(
            Long appointmentId,
            PaymentStatus status
    );

    boolean existsByAppointment_IdAndStatus(
            Long appointmentId,
            PaymentStatus status
    );
}