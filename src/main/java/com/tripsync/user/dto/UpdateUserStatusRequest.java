package com.tripsync.user.dto;

import com.tripsync.user.enums.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusRequest(
        @NotNull(message = "Account status is required")
        AccountStatus status
) {
}