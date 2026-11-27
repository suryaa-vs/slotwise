package com.suryaa.slotwise.controller;

import com.suryaa.slotwise.dto.CreateServiceRequest;
import com.suryaa.slotwise.dto.ServiceResponse;
import com.suryaa.slotwise.service.ClinicManagementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/services")
public class ClinicServiceController {

    private final ClinicManagementService clinicManagementService;

    public ClinicServiceController(
            ClinicManagementService clinicManagementService) {
        this.clinicManagementService = clinicManagementService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ServiceResponse> createService(
            @Valid @RequestBody CreateServiceRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(clinicManagementService.createService(request));
    }

    @GetMapping
    public ResponseEntity<List<ServiceResponse>> getActiveServices() {
        return ResponseEntity.ok(
                clinicManagementService.getActiveServices()
        );
    }

    @PatchMapping("/{serviceId}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ServiceResponse> deactivateService(
            @PathVariable Long serviceId) {

        return ResponseEntity.ok(
                clinicManagementService.deactivateService(serviceId)
        );
    }
}