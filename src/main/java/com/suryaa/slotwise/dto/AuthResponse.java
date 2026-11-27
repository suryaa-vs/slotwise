package com.suryaa.slotwise.dto;

public record AuthResponse(
        String message,
        String token,
        String tokenType
) {}