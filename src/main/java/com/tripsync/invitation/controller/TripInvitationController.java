package com.tripsync.invitation.controller;

import com.tripsync.invitation.dto.InvitationResponse;
import com.tripsync.invitation.dto.InvitationTokenRequest;
import com.tripsync.invitation.dto.InviteMemberRequest;
import com.tripsync.invitation.service.TripInvitationService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class TripInvitationController {

    private final TripInvitationService tripInvitationService;

    // --------------------------------------------------
    // 1. SEND INVITATION
    // --------------------------------------------------

    @PostMapping("/trips/{tripId}/invitations")
    public ResponseEntity<InvitationResponse> inviteMember(
            @PathVariable Long tripId,
            @Valid @RequestBody InviteMemberRequest request,
            Authentication authentication
    ) {

        // Extract the email of the currently authenticated user.
        String authenticatedEmail = authentication.getName();

        // Delegate invitation creation and email delivery to the service.
        InvitationResponse response =
                tripInvitationService.inviteMember(
                        tripId,
                        request,
                        authenticatedEmail
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // --------------------------------------------------
    // 2. ACCEPT INVITATION
    // --------------------------------------------------

    @PostMapping("/invitations/accept")
    public ResponseEntity<InvitationResponse> acceptInvitation(
            @Valid @RequestBody InvitationTokenRequest request,
            Authentication authentication
    ) {

        String authenticatedEmail = authentication.getName();

        InvitationResponse response =
                tripInvitationService.acceptInvitation(
                        request.token(),
                        authenticatedEmail
                );

        return ResponseEntity.ok(response);
    }

    // --------------------------------------------------
    // 3. REJECT INVITATION
    // --------------------------------------------------

    @PostMapping("/invitations/reject")
    public ResponseEntity<InvitationResponse> rejectInvitation(
            @Valid @RequestBody InvitationTokenRequest request,
            Authentication authentication
    ) {

        String authenticatedEmail = authentication.getName();

        InvitationResponse response =
                tripInvitationService.rejectInvitation(
                        request.token(),
                        authenticatedEmail
                );

        return ResponseEntity.ok(response);
    }
}