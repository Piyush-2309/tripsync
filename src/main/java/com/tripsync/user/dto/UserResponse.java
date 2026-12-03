package com.tripsync.user.dto;

import com.tripsync.user.enums.AccountStatus;
import com.tripsync.user.enums.Role;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        Role role,
        AccountStatus status
) {
}