package com.suryaa.slotwise.dto;

import com.suryaa.slotwise.entity.AppointmentStatus;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;

public record AppointmentResponse(

        Long id,
        Long patientId,
        String patientName,
        Long staffId,
        String staffName,
        Long serviceId,
        String serviceName,
        LocalDate appointmentDate,
        LocalTime startTime,
        LocalTime endTime,
        AppointmentStatus status,
        LocalDateTime createdAt

) {}