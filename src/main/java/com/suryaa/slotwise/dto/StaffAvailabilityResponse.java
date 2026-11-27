package com.suryaa.slotwise.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record StaffAvailabilityResponse(
        Long id,
        Long staffId,
        String staffName,
        DayOfWeek dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        boolean active
) {}