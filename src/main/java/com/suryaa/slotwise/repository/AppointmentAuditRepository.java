package com.suryaa.slotwise.repository;

import com.suryaa.slotwise.entity.AppointmentAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AppointmentAuditRepository
        extends JpaRepository<AppointmentAudit, Long> {

    List<AppointmentAudit> findByAppointment_IdOrderByChangedAtDesc(
            Long appointmentId
    );
}