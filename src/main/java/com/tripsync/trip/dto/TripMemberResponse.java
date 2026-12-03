package com.tripsync.trip.dto;

import com.tripsync.trip.enums.TripMemberRole;

import java.time.LocalDateTime;

public record TripMemberResponse (

        Long userId,
        String  fullName,
        String email,
        TripMemberRole role,
        LocalDateTime joinedAt
) {
}