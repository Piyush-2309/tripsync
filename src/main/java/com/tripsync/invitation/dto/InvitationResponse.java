package com.tripsync.invitation.dto;

import com.tripsync.invitation.enums.InvitationStatus;
import com.tripsync.trip.enums.TripMemberRole;

import java.time.LocalDateTime;

public record InvitationResponse(
        Long invitationId,
        Long tripId,
        String inviteeEmail,
        TripMemberRole proposedRole,
        InvitationStatus status,
        LocalDateTime expiresAt

) {
}