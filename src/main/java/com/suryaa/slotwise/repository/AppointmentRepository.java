package com.suryaa.slotwise.repository;

import com.suryaa.slotwise.entity.Appointment;
import com.suryaa.slotwise.entity.AppointmentStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;

public interface AppointmentRepository
        extends JpaRepository<Appointment, Long> {

    // Existing patient appointment history query
    List<Appointment> findByPatient_IdOrderByAppointmentDateDescStartTimeDesc(
            Long patientId
    );

    // Paginated patient appointment history
    @EntityGraph(attributePaths = {"staff", "service"})
    Page<Appointment> findByPatient_Id(
            Long patientId,
            Pageable pageable
    );

    // Paginated staff assigned appointments
    @EntityGraph(attributePaths = {"patient", "service"})
    Page<Appointment> findByStaff_Id(
            Long staffId,
            Pageable pageable
    );

    List<Appointment> findByStaff_IdAndAppointmentDateAndStatusIn(
            Long staffId,
            LocalDate appointmentDate,
            Collection<AppointmentStatus> statuses
    );

    // Check overlapping appointments for new booking
    @Query("""
            SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END
            FROM Appointment a
            WHERE a.staff.id = :staffId
            AND a.appointmentDate = :date
            AND a.status IN :statuses
            AND a.startTime < :endTime
            AND a.endTime > :startTime
            """)
    boolean existsOverlappingAppointment(
            @Param("staffId") Long staffId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("statuses") Collection<AppointmentStatus> statuses
    );

    // Check overlapping appointments excluding current appointment
    @Query("""
            SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END
            FROM Appointment a
            WHERE a.staff.id = :staffId
            AND a.appointmentDate = :date
            AND a.status IN :statuses
            AND a.startTime < :endTime
            AND a.endTime > :startTime
            AND a.id <> :excludeAppointmentId
            """)
    boolean existsOverlappingAppointmentExcludingId(
            @Param("staffId") Long staffId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("statuses") Collection<AppointmentStatus> statuses,
            @Param("excludeAppointmentId") Long excludeAppointmentId
    );
}