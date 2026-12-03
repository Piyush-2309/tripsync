package com.tripsync.settlement.controller;

import com.tripsync.settlement.dto.CreateSettlementRequest;
import com.tripsync.settlement.service.SettlementService;
import com.tripsync.user.entity.User;
import com.tripsync.user.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/trips/{tripId}/settlements")
public class SettlementController {

    // Dependencies injected through constructor by Lombok.
    private final UserRepository userRepository;
    private final SettlementService settlementService;

    // Handles POST requests to create a settlement for a particular trip.
    @PostMapping("/settlements")
    public ResponseEntity<Void> createSettlement(

            // ID of the trip for which the settlement is being recorded.
            @PathVariable Long tripId,

            // Request body containing settlement details.
            // @Valid triggers validation rules defined in CreateSettlementRequest.
            @Valid @RequestBody CreateSettlementRequest request,

            // Contains details of the currently authenticated user.
            Authentication authentication
    ) {

        // Retrieve the authenticated user using their email.
        // authentication.getName() returns the username configured in UserDetails.
        User currentUser = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException("Authenticated user not found"));

        // Create the settlement.
        // The authenticated user is passed as the payer, so the client
        // cannot choose another user as the payer through this endpoint.
        settlementService.createSettlement(
                tripId,
                currentUser.getId(),
                request
        );

        // Return HTTP 201 CREATED after successful settlement creation.
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
