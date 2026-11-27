package com.suryaa.slotwise.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

public record CreateAppointmentRequest(

        @NotNull(message = "Staff ID is required")
        Long staffId,

        @NotNull(message = "Service ID is required")
        Long serviceId,

        @NotNull(message = "Appointment date is required")
        LocalDate appointmentDate,

        @NotNull(message = "Start time is required")
        LocalTime startTime

) {}