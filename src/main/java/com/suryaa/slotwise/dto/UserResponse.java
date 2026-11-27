package com.suryaa.slotwise.dto;

import com.suryaa.slotwise.entity.Role;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        Role role,
        boolean active
) {}