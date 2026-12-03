
package com.tripsync.expense.controller;

import com.tripsync.expense.dto.CreateExpenseRequest;
import com.tripsync.expense.dto.MemberBalanceResponse;
import com.tripsync.expense.service.BalanceService;
import com.tripsync.expense.service.ExpenseService;
import com.tripsync.settlement.dto.CreateSettlementRequest;
import com.tripsync.settlement.service.SettlementService;
import com.tripsync.trip.repository.TripMemberRepository;
import com.tripsync.user.entity.User;
import com.tripsync.user.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/trips/{tripId}")
public class ExpenseController {

    private final ExpenseService expenseService;
    private final SettlementService settlementService;
    private final BalanceService balanceService;
    private final TripMemberRepository tripMemberRepository;
    private final UserRepository userRepository;

    // API 1: Create a new expense for a particular trip.
    @PostMapping("/expenses")
    public ResponseEntity<Void> createExpense(
            @PathVariable Long tripId,
            @Valid @RequestBody CreateExpenseRequest request,
            Authentication authentication) {

        // Identify the currently authenticated user.
        User currentUser = getCurrentUser(authentication);

        // Create the expense using the authenticated user as the payer.
        expenseService.createExpense(tripId, currentUser.getId(), request);

        // Return HTTP 201 CREATED after successful creation.
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    // API 2: Retrieve the balance of every member in a trip.
    @GetMapping("/balances")
    public ResponseEntity<List<MemberBalanceResponse>> getBalances(
            @PathVariable Long tripId,
            Authentication authentication) {

        // Identify the currently authenticated user.
        User currentUser = getCurrentUser(authentication);

        // Only members of this trip are allowed to view its balances.
        if (!tripMemberRepository.existsByTripIdAndUserId(
                tripId, currentUser.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        // Calculate and return the balances of all trip members.
        return ResponseEntity.ok(balanceService.getBalances(tripId));
    }

    // API 3: Record a settlement between two trip members.
    @PostMapping("/settlements")
    public ResponseEntity<Void> createSettlement(
            @PathVariable Long tripId,
            @Valid @RequestBody CreateSettlementRequest request,
            Authentication authentication) {

        // Identify the currently authenticated user.
        // This user is treated as the payer.
        User currentUser = getCurrentUser(authentication);

        // Record the settlement between the authenticated payer and payee.
        settlementService.createSettlement(
                tripId, currentUser.getId(), request);

        // Return HTTP 201 CREATED after successful creation.
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    // Helper method: Retrieve the currently authenticated user from DB.
    private User getCurrentUser(Authentication authentication) {

        // Spring Security provides the authenticated user's email.
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Authenticated User Not Found!"));
    }
}
