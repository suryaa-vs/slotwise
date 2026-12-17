package com.suryaa.slotwise.dto;

import com.suryaa.slotwise.entity.AppointmentStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateAppointmentStatusRequest(
        @NotNull(message = "Status is required")
        AppointmentStatus status
) {}