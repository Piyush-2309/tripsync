
package com.tripsync.expense.service;

import com.tripsync.expense.dto.MemberBalanceResponse;
import com.tripsync.expense.entity.Expense;
import com.tripsync.expense.entity.ExpenseSplit;
import com.tripsync.settlement.entity.Settlement;
import com.tripsync.expense.repository.ExpenseRepository;
import com.tripsync.expense.repository.ExpenseSplitRepository;
import com.tripsync.settlement.repository.SettlementRepository;
import com.tripsync.trip.entity.TripMember;
import com.tripsync.trip.repository.TripMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BalanceService {

    private final TripMemberRepository tripMemberRepository;
    private final ExpenseRepository expenseRepository;
    private final ExpenseSplitRepository splitRepository;
    private final SettlementRepository settlementRepository;

    // Calculates the balance of every member in a particular trip.
    @Transactional(readOnly = true)
    public List<MemberBalanceResponse> getBalances(Long tripId) {

        // Step 1: Fetch all members belonging to this trip.
        List<TripMember> tripMembers =
                tripMemberRepository.findByTripId(tripId);

        // Fetch all expenses recorded for this trip.
        List<Expense> expenses =
                expenseRepository.findByTripIdOrderByExpenseDateDesc(tripId);

        // Fetch all settlements recorded for this trip.
        List<Settlement> settlements =
                settlementRepository.findByTripIdOrderBySettledAtDesc(tripId);

        // Stores the calculated balance response of each member.
        List<MemberBalanceResponse> balanceResponses = new ArrayList<>();

        // Step 2: Calculate the balance separately for every trip member.
        for (TripMember member : tripMembers) {

            // Get the actual user's ID associated with this trip membership.
            Long userId = member.getUser().getId();

            // Step 3: Calculate the total amount paid by this user.
            BigDecimal totalPaid = expenses.stream()
                    .filter(expense ->
                            expense.getPaidBy().getId().equals(userId))
                    .map(Expense::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Fetch all expense splits assigned to this user in this trip.
            List<ExpenseSplit> splits =
                    splitRepository.findByExpenseTripIdAndUserId(
                            tripId, userId);

            // Calculate how much this user is responsible for paying.
            BigDecimal totalShare = splits.stream()
                    .map(ExpenseSplit::getShareAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Step 4: Calculate the total settlements sent by this user.
            BigDecimal settlementsSent = settlements.stream()
                    .filter(settlement ->
                            settlement.getPayer().getId().equals(userId))
                    .map(Settlement::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Calculate the total settlements received by this user.
            BigDecimal settlementsReceived = settlements.stream()
                    .filter(settlement ->
                            settlement.getPayee().getId().equals(userId))
                    .map(Settlement::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Step 5: Calculate the final net balance.
            // Positive = user should receive money.
            // Negative = user still owes money.
            // Zero = user's balance is settled.
            BigDecimal netBalance = totalPaid
                    .subtract(totalShare)
                    .add(settlementsSent)
                    .subtract(settlementsReceived);

            // Step 6: Create a response containing all calculated values.
            balanceResponses.add(new MemberBalanceResponse(
                    userId,
                    member.getUser().getFullName(),
                    totalPaid,
                    totalShare,
                    settlementsSent,
                    settlementsReceived,
                    netBalance
            ));
        }

        // Return the balance summary of all trip members.
        return balanceResponses;
    }
}
