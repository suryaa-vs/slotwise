
package com.suryaa.slotwise.controller;

import com.suryaa.slotwise.dto.AppointmentResponse;
import com.suryaa.slotwise.dto.CreateAppointmentRequest;
import com.suryaa.slotwise.dto.RescheduleAppointmentRequest;
import com.suryaa.slotwise.service.AppointmentService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.PageRequest;
import java.util.Set;
@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "appointmentDate",
            "startTime",
            "endTime",
            "status",
            "createdAt"
    );
    public AppointmentController(
            AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    // CREATE APPOINTMENT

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


    // CANCEL APPOINTMENT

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


    // GET PAGINATED PATIENT APPOINTMENT HISTORY

    @GetMapping("/my")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<Page<AppointmentResponse>> getMyAppointments(
            Authentication authentication,
            @PageableDefault(
                    size = 10,
                    sort = {"appointmentDate", "startTime"},
                    direction = Sort.Direction.DESC
            ) Pageable pageable) {

        int pageSize = Math.min(pageable.getPageSize(), 50);

        Sort safeSort = Sort.by(
                pageable.getSort().stream()
                        .filter(order ->
                                ALLOWED_SORT_FIELDS.contains(order.getProperty()))
                        .toList()
        );

        if (safeSort.isUnsorted()) {
            safeSort = Sort.by(
                    Sort.Direction.DESC, "appointmentDate"
            ).and(Sort.by(Sort.Direction.DESC, "startTime"));
        }

        safeSort = safeSort.and(
                Sort.by(Sort.Direction.DESC, "id")
        );

        Pageable safePageable = PageRequest.of(
                pageable.getPageNumber(),
                pageSize,
                safeSort
        );

        Page<AppointmentResponse> appointments =
                appointmentService.getPatientAppointments(
                        authentication.getName(),
                        safePageable
                );

        return ResponseEntity.ok(appointments);
    }

    // RESCHEDULE APPOINTMENT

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
