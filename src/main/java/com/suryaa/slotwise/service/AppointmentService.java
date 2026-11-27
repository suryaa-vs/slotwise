
package com.suryaa.slotwise.service;

import com.suryaa.slotwise.dto.AppointmentResponse;
import com.suryaa.slotwise.dto.CreateAppointmentRequest;
import com.suryaa.slotwise.dto.RescheduleAppointmentRequest;
import com.suryaa.slotwise.entity.*;
import com.suryaa.slotwise.exception.*;
import com.suryaa.slotwise.repository.AppointmentRepository;
import com.suryaa.slotwise.repository.ClinicServiceRepository;
import com.suryaa.slotwise.repository.StaffAvailabilityRepository;
import com.suryaa.slotwise.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            StaffAvailabilityRepository staffAvailabilityRepository,
            UserRepository userRepository,
            ClinicServiceRepository clinicServiceRepository) {

        this.appointmentRepository = appointmentRepository;
        this.staffAvailabilityRepository = staffAvailabilityRepository;
        this.userRepository = userRepository;
        this.clinicServiceRepository = clinicServiceRepository;
    }

    // CREATE APPOINTMENT
    @Transactional
    public AppointmentResponse createAppointment(
            CreateAppointmentRequest request,
            String patientEmail) {

        // 1. Find and validate patient
        User patient = userRepository.findByEmail(patientEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patient not found"));

        if (patient.getRole() != Role.PATIENT || !patient.isActive()) {
            throw new BusinessException(
                    "Only active patients can book appointments");
        }

        // 2. Find and lock staff row
        User staff = userRepository.findByIdWithLock(request.staffId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Staff not found"));

        if (staff.getRole() != Role.STAFF || !staff.isActive()) {
            throw new BusinessException(
                    "Selected staff is not available");
        }

        // 3. Find and validate service
        ClinicService clinicService = clinicServiceRepository
                .findById(request.serviceId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Service not found"));

        if (!clinicService.isActive()) {
            throw new BusinessException(
                    "Selected service is inactive");
        }

        // 4. Validate appointment date
        LocalDate date = request.appointmentDate();

        if (!date.isAfter(LocalDate.now())) {
            throw new BusinessException(
                    "Appointment date must be in the future");
        }

        // 5. Calculate appointment end time
        LocalTime startTime = request.startTime();

        LocalTime endTime = startTime.plusMinutes(
                clinicService.getDurationMinutes());

        DayOfWeek dayOfWeek = date.getDayOfWeek();

        // 6. Validate staff availability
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

        // 7. Check overlapping appointments
        // 7. Check overlapping appointments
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
        // 8. Create appointment
        Appointment appointment = new Appointment();

        appointment.setPatient(patient);
        appointment.setStaff(staff);
        appointment.setService(clinicService);
        appointment.setAppointmentDate(date);
        appointment.setStartTime(startTime);
        appointment.setEndTime(endTime);
        appointment.setStatus(AppointmentStatus.BOOKED);

        Appointment saved = appointmentRepository.save(appointment);

        // 9. Return response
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

    // CANCEL APPOINTMENT
    @Transactional
    public AppointmentResponse cancelAppointment(
            Long appointmentId,
            String patientEmail) {

        // 1. Find patient
        User patient = userRepository.findByEmail(patientEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patient not found"));

        // 2. Find appointment
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Appointment not found"));

        // 3. Verify appointment ownership
        if (!appointment.getPatient().getId().equals(patient.getId())) {
            throw new BusinessException(
                    "You are not allowed to cancel this appointment");
        }

        // 4. Validate appointment status
        if (appointment.getStatus() != AppointmentStatus.BOOKED
                && appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new BusinessException(
                    "Only booked or confirmed appointments can be cancelled");
        }

        // 5. Cancel appointment
        appointment.setStatus(AppointmentStatus.CANCELLED);

        Appointment saved = appointmentRepository.save(appointment);

        // 6. Return response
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

    // GET PATIENT APPOINTMENT HISTORY
    @Transactional(readOnly = true)
    public List<AppointmentResponse> getPatientAppointments(
            String patientEmail) {

        User patient = userRepository.findByEmail(patientEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patient not found"));

        return appointmentRepository
                .findByPatient_IdOrderByAppointmentDateDescStartTimeDesc(
                        patient.getId()
                )
                .stream()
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
                ))
                .toList();
    }

    // RESCHEDULE APPOINTMENT
    @Transactional
    public AppointmentResponse rescheduleAppointment(
            Long appointmentId,
            RescheduleAppointmentRequest request,
            String patientEmail) {

        // 1. Find patient
        User patient = userRepository.findByEmail(patientEmail)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Patient not found"));

        // 2. Find appointment
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Appointment not found"));

        // 3. Verify ownership
        if (!appointment.getPatient().getId().equals(patient.getId())) {
            throw new BusinessException(
                    "You are not allowed to reschedule this appointment");
        }

        // 4. Validate status
        if (appointment.getStatus() != AppointmentStatus.BOOKED
                && appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new BusinessException(
                    "Only booked or confirmed appointments can be rescheduled");
        }

        // 5. Lock the same staff row used by booking
        User staff = userRepository.findByIdWithLock(
                appointment.getStaff().getId()
        ).orElseThrow(() ->
                new ResourceNotFoundException("Staff not found"));

        // 6. Validate future date
        LocalDate newDate = request.appointmentDate();

        if (!newDate.isAfter(LocalDate.now())) {
            throw new BusinessException(
                    "Appointment date must be in the future");
        }

        // 7. Calculate new time
        LocalTime newStartTime = request.startTime();

        LocalTime newEndTime = newStartTime.plusMinutes(
                appointment.getService().getDurationMinutes());

        // 8. Validate staff availability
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

        // 9. Check overlapping appointments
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

        // 10. Update existing appointment
        appointment.setAppointmentDate(newDate);
        appointment.setStartTime(newStartTime);
        appointment.setEndTime(newEndTime);

        Appointment saved = appointmentRepository.save(appointment);

        // 11. Return response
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
}
