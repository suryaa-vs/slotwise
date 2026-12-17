
package com.suryaa.slotwise.service;

import com.suryaa.slotwise.dto.AppointmentResponse;
import com.suryaa.slotwise.dto.CreateAppointmentRequest;
import com.suryaa.slotwise.dto.RescheduleAppointmentRequest;
import com.suryaa.slotwise.entity.*;
import com.suryaa.slotwise.exception.*;
import com.suryaa.slotwise.repository.AppointmentAuditRepository;
import com.suryaa.slotwise.repository.AppointmentRepository;
import com.suryaa.slotwise.repository.ClinicServiceRepository;
import com.suryaa.slotwise.repository.StaffAvailabilityRepository;
import com.suryaa.slotwise.repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final StaffAvailabilityRepository staffAvailabilityRepository;
    private final UserRepository userRepository;
    private final ClinicServiceRepository clinicServiceRepository;
    private final AppointmentAuditRepository appointmentAuditRepository;
    private final Clock clock;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            StaffAvailabilityRepository staffAvailabilityRepository,
            UserRepository userRepository,
            ClinicServiceRepository clinicServiceRepository,
            AppointmentAuditRepository appointmentAuditRepository,
            Clock clock) {

        this.appointmentRepository = appointmentRepository;
        this.staffAvailabilityRepository = staffAvailabilityRepository;
        this.userRepository = userRepository;
        this.clinicServiceRepository = clinicServiceRepository;
        this.appointmentAuditRepository = appointmentAuditRepository;
        this.clock = clock;
    }

    private void validateActivePatient(User patient) {
        if (patient.getRole() != Role.PATIENT || !patient.isActive()) {
            throw new BusinessException(
                    "Only active patients can access appointments",
                    HttpStatus.FORBIDDEN
            );
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AppointmentResponse createAppointment(
            CreateAppointmentRequest request,
            String patientEmail) {

        User patient = userRepository.findByEmail(patientEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patient not found"));

        if (patient.getRole() != Role.PATIENT || !patient.isActive()) {
            throw new BusinessException(
                    "Only active patients can access appointments",
                    HttpStatus.FORBIDDEN
            );
        }

        User staff = userRepository.findByIdWithLock(request.staffId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Staff not found"));

        if (staff.getRole() != Role.STAFF || !staff.isActive()) {
            throw new BusinessException(
                    "Selected staff is not available",
                    HttpStatus.CONFLICT
            );
        }

        ClinicService clinicService = clinicServiceRepository
                .findById(request.serviceId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Service not found"));

        if (!clinicService.isActive()) {
            throw new BusinessException(
                    "Selected service is inactive");
        }

        LocalDate date = request.appointmentDate();

        if (!date.isAfter(LocalDate.now(clock))) {
            throw new BusinessException(
                    "Appointment date must be in the future",
                    HttpStatus.BAD_REQUEST);
        }

        LocalTime startTime = request.startTime();

        LocalTime endTime = startTime.plusMinutes(
                clinicService.getDurationMinutes());

        if (!endTime.isAfter(startTime)) {
            throw new BusinessException(
                    "Appointment cannot extend beyond midnight",
                    HttpStatus.BAD_REQUEST
            );
        }

        DayOfWeek dayOfWeek = date.getDayOfWeek();

        boolean withinAvailability = staffAvailabilityRepository
                .findByStaff_IdAndDayOfWeekAndActiveTrue(
                        staff.getId(), dayOfWeek)
                .stream()
                .anyMatch(slot ->
                        !startTime.isBefore(slot.getStartTime())
                                && !endTime.isAfter(slot.getEndTime()));

        if (!withinAvailability) {
            throw new BusinessException(
                    "Requested time is outside staff availability");
        }

        boolean overlapping = appointmentRepository
                .existsOverlappingAppointment(
                        staff.getId(),
                        date,
                        startTime,
                        endTime,
                        List.of(
                                AppointmentStatus.BOOKED,
                                AppointmentStatus.CONFIRMED
                        ));

        if (overlapping) {
            throw new BusinessException(
                    "This appointment slot is already booked");
        }

        Appointment appointment = new Appointment();

        appointment.setPatient(patient);
        appointment.setStaff(staff);
        appointment.setService(clinicService);
        appointment.setAppointmentDate(date);
        appointment.setStartTime(startTime);
        appointment.setEndTime(endTime);
        appointment.setStatus(AppointmentStatus.BOOKED);

        Appointment saved = appointmentRepository.save(appointment);

        saveAudit(saved, null, AppointmentStatus.BOOKED, patient);

        return new AppointmentResponse(
                saved.getId(),
                patient.getId(),
                patient.getFullName(),
                staff.getId(),
                staff.getFullName(),
                clinicService.getId(),
                clinicService.getName(),
                saved.getAppointmentDate(),
                saved.getStartTime(),
                saved.getEndTime(),
                saved.getStatus(),
                saved.getCreatedAt()
        );
    }

    @Transactional
    public AppointmentResponse cancelAppointment(
            Long appointmentId,
            String patientEmail) {

        User patient = userRepository.findByEmail(patientEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patient not found"));

        validateActivePatient(patient);

        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Appointment not found"));

        if (!appointment.getPatient().getId().equals(patient.getId())) {
            throw new ForbiddenException(
                    "You are not allowed to cancel this appointment");
        }

        if (appointment.getStatus() != AppointmentStatus.BOOKED
                && appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new BusinessException(
                    "Only booked or confirmed appointments can be cancelled");
        }

        AppointmentStatus oldStatus = appointment.getStatus();

        appointment.setStatus(AppointmentStatus.CANCELLED);

        Appointment saved = appointmentRepository.save(appointment);

        saveAudit(saved, oldStatus, AppointmentStatus.CANCELLED, patient);

        return new AppointmentResponse(
                saved.getId(),
                patient.getId(),
                patient.getFullName(),
                saved.getStaff().getId(),
                saved.getStaff().getFullName(),
                saved.getService().getId(),
                saved.getService().getName(),
                saved.getAppointmentDate(),
                saved.getStartTime(),
                saved.getEndTime(),
                saved.getStatus(),
                saved.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> getPatientAppointments(
            String patientEmail,
            Pageable pageable) {

        User patient = userRepository.findByEmail(patientEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patient not found"));

        validateActivePatient(patient);

        return appointmentRepository
                .findByPatient_Id(patient.getId(), pageable)
                .map(appointment -> new AppointmentResponse(
                        appointment.getId(),
                        patient.getId(),
                        patient.getFullName(),
                        appointment.getStaff().getId(),
                        appointment.getStaff().getFullName(),
                        appointment.getService().getId(),
                        appointment.getService().getName(),
                        appointment.getAppointmentDate(),
                        appointment.getStartTime(),
                        appointment.getEndTime(),
                        appointment.getStatus(),
                        appointment.getCreatedAt()
                ));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AppointmentResponse rescheduleAppointment(
            Long appointmentId,
            RescheduleAppointmentRequest request,
            String patientEmail) {

        User patient = userRepository.findByEmail(patientEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patient not found"));

        validateActivePatient(patient);

        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Appointment not found"));

        if (!appointment.getPatient().getId().equals(patient.getId())) {
            throw new ForbiddenException(
                    "You are not allowed to reschedule this appointment");
        }

        if (appointment.getStatus() != AppointmentStatus.BOOKED
                && appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new BusinessException(
                    "Only booked or confirmed appointments can be rescheduled");
        }

        User staff = userRepository.findByIdWithLock(
                appointment.getStaff().getId()
        ).orElseThrow(() ->
                new ResourceNotFoundException("Staff not found"));

        if (staff.getRole() != Role.STAFF || !staff.isActive()) {
            throw new BusinessException(
                    "Selected staff is not available",
                    HttpStatus.CONFLICT
            );
        }

        LocalDate newDate = request.appointmentDate();

        if (!newDate.isAfter(LocalDate.now(clock))) {
            throw new BusinessException(
                    "Appointment date must be in the future",
                    HttpStatus.BAD_REQUEST);
        }

        LocalTime newStartTime = request.startTime();

        LocalTime newEndTime = newStartTime.plusMinutes(
                appointment.getService().getDurationMinutes());

        if (!newEndTime.isAfter(newStartTime)) {
            throw new BusinessException(
                    "Appointment cannot extend beyond midnight",
                    HttpStatus.BAD_REQUEST
            );
        }

        DayOfWeek dayOfWeek = newDate.getDayOfWeek();

        boolean withinAvailability = staffAvailabilityRepository
                .findByStaff_IdAndDayOfWeekAndActiveTrue(
                        staff.getId(), dayOfWeek)
                .stream()
                .anyMatch(slot ->
                        !newStartTime.isBefore(slot.getStartTime())
                                && !newEndTime.isAfter(slot.getEndTime()));

        if (!withinAvailability) {
            throw new BusinessException(
                    "Requested time is outside staff availability");
        }

        boolean overlapping = appointmentRepository
                .existsOverlappingAppointmentExcludingId(
                        staff.getId(),
                        newDate,
                        newStartTime,
                        newEndTime,
                        List.of(
                                AppointmentStatus.BOOKED,
                                AppointmentStatus.CONFIRMED
                        ),
                        appointment.getId()
                );

        if (overlapping) {
            throw new BusinessException(
                    "This appointment slot is already booked");
        }

        AppointmentStatus oldStatus = appointment.getStatus();
        LocalDate oldDate = appointment.getAppointmentDate();
        LocalTime oldStartTime = appointment.getStartTime();

        appointment.setAppointmentDate(newDate);
        appointment.setStartTime(newStartTime);
        appointment.setEndTime(newEndTime);

        Appointment saved = appointmentRepository.save(appointment);

        saveAudit(
                saved,
                oldStatus,
                saved.getStatus(),
                patient,
                oldDate,
                oldStartTime,
                newDate,
                newStartTime
        );

        return new AppointmentResponse(
                saved.getId(),
                patient.getId(),
                patient.getFullName(),
                saved.getStaff().getId(),
                saved.getStaff().getFullName(),
                saved.getService().getId(),
                saved.getService().getName(),
                saved.getAppointmentDate(),
                saved.getStartTime(),
                saved.getEndTime(),
                saved.getStatus(),
                saved.getCreatedAt()
        );
    }

    private void saveAudit(
            Appointment appointment,
            AppointmentStatus oldStatus,
            AppointmentStatus newStatus,
            User changedBy) {

        saveAudit(
                appointment,
                oldStatus,
                newStatus,
                changedBy,
                null,
                null,
                appointment.getAppointmentDate(),
                appointment.getStartTime()
        );
    }

    private void validateActiveStaff(User staff) {
        if (staff.getRole() != Role.STAFF || !staff.isActive()) {
            throw new BusinessException(
                    "Only active staff can access assigned appointments",
                    HttpStatus.FORBIDDEN
            );
        }
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> getStaffAppointments(
            String staffEmail,
            Pageable pageable) {

        User staff = userRepository.findByEmail(staffEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Staff not found"));

        validateActiveStaff(staff);

        return appointmentRepository
                .findByStaff_Id(staff.getId(), pageable)
                .map(appointment -> new AppointmentResponse(
                        appointment.getId(),
                        appointment.getPatient().getId(),
                        appointment.getPatient().getFullName(),
                        staff.getId(),
                        staff.getFullName(),
                        appointment.getService().getId(),
                        appointment.getService().getName(),
                        appointment.getAppointmentDate(),
                        appointment.getStartTime(),
                        appointment.getEndTime(),
                        appointment.getStatus(),
                        appointment.getCreatedAt()
                ));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AppointmentResponse updateAppointmentStatusByStaff(
            Long appointmentId,
            AppointmentStatus newStatus,
            String staffEmail) {

        User staff = userRepository.findByEmail(staffEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Staff not found"));

        validateActiveStaff(staff);

        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Appointment not found"));

        if (!appointment.getStaff().getId().equals(staff.getId())) {
            throw new ForbiddenException(
                    "You are not allowed to update this appointment");
        }

        AppointmentStatus oldStatus = appointment.getStatus();

        if (oldStatus != AppointmentStatus.BOOKED
                && oldStatus != AppointmentStatus.CONFIRMED) {
            throw new BusinessException(
                    "Only booked or confirmed appointments can be updated");
        }

        if (newStatus == null || newStatus == AppointmentStatus.BOOKED) {
            throw new BusinessException(
                    "Invalid target status",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (oldStatus == newStatus) {
            throw new BusinessException(
                    "Appointment is already " + newStatus,
                    HttpStatus.BAD_REQUEST
            );
        }

        appointment.setStatus(newStatus);

        Appointment saved = appointmentRepository.save(appointment);

        saveAudit(saved, oldStatus, newStatus, staff);

        return new AppointmentResponse(
                saved.getId(),
                saved.getPatient().getId(),
                saved.getPatient().getFullName(),
                staff.getId(),
                staff.getFullName(),
                saved.getService().getId(),
                saved.getService().getName(),
                saved.getAppointmentDate(),
                saved.getStartTime(),
                saved.getEndTime(),
                saved.getStatus(),
                saved.getCreatedAt()
        );
    }
    private void saveAudit(
            Appointment appointment,
            AppointmentStatus oldStatus,
            AppointmentStatus newStatus,
            User changedBy,
            LocalDate oldDate,
            LocalTime oldStartTime,
            LocalDate newDate,
            LocalTime newStartTime) {

        AppointmentAudit audit = new AppointmentAudit();

        audit.setAppointment(appointment);
        audit.setOldStatus(oldStatus);
        audit.setNewStatus(newStatus);
        audit.setChangedBy(changedBy);

        audit.setOldAppointmentDate(oldDate);
        audit.setOldStartTime(oldStartTime);
        audit.setNewAppointmentDate(newDate);
        audit.setNewStartTime(newStartTime);

        appointmentAuditRepository.save(audit);
    }
}
