
package com.tripsync.settlement.service;

import com.tripsync.settlement.dto.CreateSettlementRequest;
import com.tripsync.settlement.entity.Settlement;
import com.tripsync.settlement.repository.SettlementRepository;
import com.tripsync.trip.entity.Trip;
import com.tripsync.trip.repository.TripMemberRepository;
import com.tripsync.trip.repository.TripRepository;
import com.tripsync.user.entity.User;
import com.tripsync.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SettlementService {

    private final SettlementRepository settlementRepository;
    private final TripRepository tripRepository;
    private final UserRepository userRepository;
    private final TripMemberRepository tripMemberRepository;

    // Records a payment from one trip member to another.
    @Transactional
    public Settlement createSettlement(
            Long tripId,
            Long payerId,
            CreateSettlementRequest request) {

        // Step 1: Payer and payee must be different users.
        if (payerId.equals(request.payeeId())) {
            throw new IllegalArgumentException(
                    "Payer and Payee cannot be the same user!");
        }

        // Step 2: Find the trip in which the settlement is being recorded.
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Trip Not Found!"));

        // Step 3: Check whether the payee belongs to this trip.
        if (!tripMemberRepository.existsByTripIdAndUserId(
                tripId, request.payeeId())) {
            throw new IllegalArgumentException(
                    "Payee is not member of this trip");
        }

        // Check whether the payer belongs to this trip.
        if (!tripMemberRepository.existsByTripIdAndUserId(
                tripId, payerId)) {
            throw new IllegalArgumentException(
                    "Payer is not member of this trip");
        }

        // Step 4: Fetch the payer's user details.
        User payer = userRepository.findById(payerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Payer Not Found!"));

        // Fetch the payee's user details.
        User payee = userRepository.findById(request.payeeId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Payee Not Found!"));

        // Step 5: Create a new Settlement entity.
        Settlement settlement = new Settlement();

        // Associate the settlement with the trip.
        settlement.setTrip(trip);

        // Store the settlement details.
        settlement.setNote(request.note());
        settlement.setAmount(request.amount());
        settlement.setPayer(payer);
        settlement.setPayee(payee);

        // Record the date and time when the settlement is created.
        settlement.setSettledAt(LocalDateTime.now());

        // Step 6: Save the settlement in the database.
        return settlementRepository.save(settlement);
    }
}
