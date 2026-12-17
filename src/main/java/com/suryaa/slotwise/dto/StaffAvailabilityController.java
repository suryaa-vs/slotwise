package com.suryaa.slotwise.controller;

import com.suryaa.slotwise.dto.StaffAvailabilityRequest;
import com.suryaa.slotwise.dto.StaffAvailabilityResponse;
import com.suryaa.slotwise.service.StaffAvailabilityService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/staff")
public class StaffAvailabilityController {

    private final StaffAvailabilityService availabilityService;

    public StaffAvailabilityController(
            StaffAvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @PostMapping("/availability")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StaffAvailabilityResponse> createAvailability(
            @Valid @RequestBody StaffAvailabilityRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(availabilityService.createAvailability(request));
    }

    @GetMapping("/availability/my")
    @PreAuthorize("hasRole('STAFF')")
    public ResponseEntity<List<StaffAvailabilityResponse>> getMyAvailability(
            Authentication authentication) {

        return ResponseEntity.ok(
                availabilityService.getMyAvailability(authentication.getName())
        );
    }

    @GetMapping("/{staffId}/availability")
    public ResponseEntity<List<StaffAvailabilityResponse>> getAvailability(
            @PathVariable Long staffId) {

        return ResponseEntity.ok(
                availabilityService.getStaffAvailability(staffId)
        );
    }
}