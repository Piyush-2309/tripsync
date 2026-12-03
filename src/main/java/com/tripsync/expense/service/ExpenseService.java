
package com.tripsync.expense.service;

import com.tripsync.expense.dto.CreateExpenseRequest;
import com.tripsync.expense.dto.ExpenseSplitRequest;
import com.tripsync.expense.entity.Expense;
import com.tripsync.expense.entity.ExpenseSplit;
import com.tripsync.expense.repository.ExpenseRepository;
import com.tripsync.expense.repository.ExpenseSplitRepository;
import com.tripsync.trip.entity.Trip;
import com.tripsync.trip.repository.TripMemberRepository;
import com.tripsync.trip.repository.TripRepository;
import com.tripsync.user.entity.User;
import com.tripsync.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final ExpenseSplitRepository splitRepository;
    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;
    private final UserRepository userRepository;

    // Ensures expense and all its splits are saved as one transaction.
    @Transactional
    public Expense createExpense(
            Long tripId,
            Long paidByUserId,
            CreateExpenseRequest request) {

        // Step 1: Find the trip for which the expense is being created.
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Trip Not Found!!"));

        // Step 2: Check whether the payer belongs to this trip.
        if (!tripMemberRepository.existsByTripIdAndUserId(tripId, paidByUserId)) {
            throw new IllegalArgumentException(
                    "Payment user is not a trip member !!");
        }

        // Used to calculate the total amount of all expense splits.
        BigDecimal splitTotal = BigDecimal.ZERO;

        // HashSet helps identify duplicate users in the split request.
        Set<Long> userIds = new HashSet<>();

        // Step 3: Validate every expense split provided in the request.
        for (ExpenseSplitRequest split : request.splits()) {

            // Split amount cannot be negative.
            if (split.shareAmount().signum() < 0) {
                throw new IllegalArgumentException(
                        "Split amount cannot be negative !");
            }

            // add() returns false if the user ID already exists.
            if (!userIds.add(split.userId())) {
                throw new IllegalArgumentException(
                        "Duplicate user in expense splits");
            }

            // Every user receiving a split must belong to the trip.
            if (!tripMemberRepository.existsByTripIdAndUserId(
                    tripId, split.userId())) {
                throw new IllegalArgumentException(
                        "Expense Split user is not a trip member");
            }

            // Add the current user's share to the running total.
            splitTotal = splitTotal.add(split.shareAmount());
        }

        // Ensure the split total equals the actual expense amount.
        if (splitTotal.compareTo(request.amount()) != 0) {
            throw new IllegalArgumentException(
                    "Expense Split is not equal to total expense");
        }

        // Step 4: Fetch the user who paid for the expense.
        User paidBy = userRepository.findById(paidByUserId)
                .orElseThrow(() ->
                        new IllegalArgumentException("User Not Found!"));

        // Step 5: Create and populate the Expense entity.
        Expense expense = new Expense();
        expense.setTrip(trip);
        expense.setExpenseDate(request.expenseDate());
        expense.setAmount(request.amount());
        expense.setCategory(request.category());
        expense.setTitle(request.title());
        expense.setPaidBy(paidBy);
        expense.setDescription(request.description());

        // Save the expense first to generate its database ID.
        Expense savedExpense = expenseRepository.save(expense);

        // Step 6: Create and save individual splits for each user.
        for (ExpenseSplitRequest split : request.splits()) {

            // Fetch the user associated with this split.
            User splitUser = userRepository.findById(split.userId())
                    .orElseThrow(() ->
                            new IllegalArgumentException("User Not found!"));

            ExpenseSplit expenseSplit = new ExpenseSplit();

            // Associate the split with its user and parent expense.
            expenseSplit.setUser(splitUser);
            expenseSplit.setExpense(savedExpense);

            // Store the amount this user owes.
            expenseSplit.setShareAmount(split.shareAmount());

            // Save this user's expense split.
            splitRepository.save(expenseSplit);
        }

        // Return the saved expense.
        return savedExpense;
    }
}
