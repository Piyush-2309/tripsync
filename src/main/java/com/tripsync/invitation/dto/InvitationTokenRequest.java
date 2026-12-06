package com.tripsync.invitation.dto;

import jakarta.validation.constraints.NotBlank;

public record InvitationTokenRequest(

        @NotBlank(message = "Invitation token is required")
        String token

) {
}