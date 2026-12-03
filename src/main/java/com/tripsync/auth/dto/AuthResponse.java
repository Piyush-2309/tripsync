package com.tripsync.auth.dto;

public record AuthResponse(
        String accessToken,
        String expiresIn,
        String tokenType
) {
}
