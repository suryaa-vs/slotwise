
package com.suryaa.slotwise.controller;

import com.suryaa.slotwise.dto.AppointmentResponse;
import com.suryaa.slotwise.dto.CreateAppointmentRequest;
import com.suryaa.slotwise.service.AppointmentService;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.suryaa.slotwise.dto.RescheduleAppointmentRequest;
@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(
            AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }
    @PatchMapping("/{appointmentId}/cancel")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<AppointmentResponse> cancelAppointment(
            @PathVariable Long appointmentId,
            Authentication authentication) {

        AppointmentResponse response =
                appointmentService.cancelAppointment(
                        appointmentId,
                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }
    @PostMapping
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<AppointmentResponse> createAppointment(
            @Valid @RequestBody CreateAppointmentRequest request,
            Authentication authentication) {

        AppointmentResponse response =
                appointmentService.createAppointment(
                        request,
                        authentication.getName()
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<List<AppointmentResponse>> getMyAppointments(
            Authentication authentication) {

        List<AppointmentResponse> appointments =
                appointmentService.getPatientAppointments(
                        authentication.getName()
                );

        return ResponseEntity.ok(appointments);
    }
    @PatchMapping("/{appointmentId}/reschedule")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<AppointmentResponse> rescheduleAppointment(
            @PathVariable Long appointmentId,
            @Valid @RequestBody RescheduleAppointmentRequest request,
            Authentication authentication) {

        AppointmentResponse response =
                appointmentService.rescheduleAppointment(
                        appointmentId,
                        request,
                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }
}
