package com.suryaa.slotwise.controller;

import com.suryaa.slotwise.dto.AuthResponse;
import com.suryaa.slotwise.dto.LoginRequest;
import com.suryaa.slotwise.dto.RegisterRequest;
import com.suryaa.slotwise.dto.UserResponse;
import com.suryaa.slotwise.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.suryaa.slotwise.dto.CreateStaffRequest;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid @RequestBody RegisterRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request) {

        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/staff")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> createStaff(
            @Valid @RequestBody CreateStaffRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(authService.createStaff(request));
    }

}