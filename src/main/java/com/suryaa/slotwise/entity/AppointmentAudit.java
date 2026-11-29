package com.suryaa.slotwise.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "appointment_audit")
public class AppointmentAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    private Appointment appointment;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_status", length = 20)
    private AppointmentStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 20)
    private AppointmentStatus newStatus;

    @Column(name = "old_appointment_date")
    private LocalDate oldAppointmentDate;

    @Column(name = "old_start_time")
    private LocalTime oldStartTime;

    @Column(name = "new_appointment_date")
    private LocalDate newAppointmentDate;

    @Column(name = "new_start_time")
    private LocalTime newStartTime;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by", nullable = false)
    private User changedBy;

    @Column(name = "changed_at", insertable = false, updatable = false)
    private LocalDateTime changedAt;

    public AppointmentAudit() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Appointment getAppointment() {
        return appointment;
    }

    public void setAppointment(Appointment appointment) {
        this.appointment = appointment;
    }

    public AppointmentStatus getOldStatus() {
        return oldStatus;
    }

    public void setOldStatus(AppointmentStatus oldStatus) {
        this.oldStatus = oldStatus;
    }

    public AppointmentStatus getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(AppointmentStatus newStatus) {
        this.newStatus = newStatus;
    }

    public LocalDate getOldAppointmentDate() {
        return oldAppointmentDate;
    }

    public void setOldAppointmentDate(LocalDate oldAppointmentDate) {
        this.oldAppointmentDate = oldAppointmentDate;
    }

    public LocalTime getOldStartTime() {
        return oldStartTime;
    }

    public void setOldStartTime(LocalTime oldStartTime) {
        this.oldStartTime = oldStartTime;
    }

    public LocalDate getNewAppointmentDate() {
        return newAppointmentDate;
    }

    public void setNewAppointmentDate(LocalDate newAppointmentDate) {
        this.newAppointmentDate = newAppointmentDate;
    }

    public LocalTime getNewStartTime() {
        return newStartTime;
    }

    public void setNewStartTime(LocalTime newStartTime) {
        this.newStartTime = newStartTime;
    }

    public User getChangedBy() {
        return changedBy;
    }

    public void setChangedBy(User changedBy) {
        this.changedBy = changedBy;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }
}