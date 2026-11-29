package com.suryaa.slotwise.repository;

import com.suryaa.slotwise.entity.StaffAvailability;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.DayOfWeek;
import java.util.List;

public interface StaffAvailabilityRepository
        extends JpaRepository<StaffAvailability, Long> {

    List<StaffAvailability> findByStaff_IdAndDayOfWeekAndActiveTrue(
            Long staffId,
            DayOfWeek dayOfWeek
    );

    List<StaffAvailability> findByStaff_IdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(
            Long staffId
    );
}