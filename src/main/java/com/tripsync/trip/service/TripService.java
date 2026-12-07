
package com.tripsync.trip.service;

import com.tripsync.common.exception.ResourceNotFoundException;
import com.tripsync.trip.dto.*;
import com.tripsync.trip.entity.Trip;
import com.tripsync.trip.entity.TripMember;
import com.tripsync.trip.enums.TripMemberRole;
import com.tripsync.trip.repository.TripMemberRepository;
import com.tripsync.trip.repository.TripRepository;
import com.tripsync.user.entity.User;
import com.tripsync.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional // All public methods use transactions by default.
public class TripService {

    // Repositories used to access users, trips and trip memberships.
    private final UserRepository userRepository;
    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;

    // Creates a new trip and automatically adds its creator as OWNER.
    @CacheEvict(
            value = "myTrips",
            key = "#authenticatedEmail"
    )
    public TripResponse createTrip(
            String authenticatedEmail, CreateTripRequest request) {

        // Validate that the end date is not before the start date.
        validateDates(request.startDate(), request.endDate());

        // Find the currently authenticated user.
        User owner = getUserByEmail(authenticatedEmail);

        // Create and populate the Trip entity.
        Trip trip = new Trip();
        trip.setTitle(request.title().trim());
        trip.setDescription(request.description());
        trip.setDestination(request.destination());
        trip.setStartDate(request.startDate());
        trip.setEndDate(request.endDate());
        trip.setBudget(request.budget());
        trip.setOwner(owner);

        // Save the trip first to generate its database ID.
        Trip savedTrip = tripRepository.save(trip);

        // Create a membership record for the trip owner.
        TripMember ownerMembership = new TripMember();
        ownerMembership.setTrip(savedTrip);
        ownerMembership.setUser(owner);
        ownerMembership.setRole(TripMemberRole.OWNER);
        ownerMembership.setJoinedAt(LocalDateTime.now());

        // Save the owner's membership.
        tripMemberRepository.save(ownerMembership);

        // Return the created trip as a DTO.
        return toTripResponse(savedTrip);
    }

    // Retrieves all trips in which the authenticated user is a member.
    @Transactional(readOnly = true)
    @Cacheable(
            value = "myTrips",
            key = "#authenticatedEmail"
    )
    public List<TripResponse> getMyTrips(String authenticatedEmail) {

        User user = getUserByEmail(authenticatedEmail);

        // Find all membership records belonging to this user.
        List<TripMember> memberships =
                tripMemberRepository.findByUserId(user.getId());

        // Extract trips from memberships and convert them into DTOs.
        return memberships.stream()
                .map(TripMember::getTrip)
                .distinct()
                .map(this::toTripResponse)
                .toList();
    }

    // Retrieves a particular trip only if the user belongs to it.
    @Transactional(readOnly = true)
    public TripResponse getTripById(
            Long tripId, String authenticatedEmail) {

        User user = getUserByEmail(authenticatedEmail);
        Trip trip = getTrip(tripId);

        // Prevent users outside the trip from accessing its details.
        requireMembership(trip.getId(), user.getId());

        return toTripResponse(trip);
    }

    // Updates trip information. Only the trip owner can perform this action.
    @CacheEvict(
            value = "myTrips",
            allEntries = true
    )
    public TripResponse updateTrip(
            Long tripId, String authenticatedEmail, UpdateTripRequest request) {

        validateDates(request.startDate(), request.endDate());

        User user = getUserByEmail(authenticatedEmail);
        Trip trip = getTrip(tripId);

        // Verify that the authenticated user owns this trip.
        requireOwnership(trip, user);

        // Update the trip fields.
        trip.setTitle(request.title().trim());
        trip.setDescription(request.description());
        trip.setDestination(request.destination());
        trip.setStartDate(request.startDate());
        trip.setEndDate(request.endDate());

        return toTripResponse(tripRepository.save(trip));
    }

    // Deletes a trip and its associated membership records.
    @CacheEvict(
            value = "myTrips",
            allEntries = true
    )
    public void deleteTrip(Long tripId, String authenticatedEmail) {

        User user = getUserByEmail(authenticatedEmail);
        Trip trip = getTrip(tripId);

        // Only the owner is allowed to delete the trip.
        requireOwnership(trip, user);

        // Delete membership records before deleting the trip.
        tripMemberRepository.deleteAll(
                tripMemberRepository.findByTripId(tripId));

        tripRepository.delete(trip);
    }

    // Retrieves all members of a trip.
    @Transactional(readOnly = true)
    public List<TripMemberResponse> getMembers(
            Long tripId, String authenticatedEmail) {

        User user = getUserByEmail(authenticatedEmail);
        getTrip(tripId);

        // Only existing trip members can view the member list.
        requireMembership(tripId, user.getId());

        return tripMemberRepository.findByTripId(tripId)
                .stream()
                .map(member -> new TripMemberResponse(
                        member.getUser().getId(),
                        member.getUser().getFullName(),
                        member.getUser().getEmail(),
                        member.getRole(),
                        member.getJoinedAt()
                ))
                .toList();
    }

    // Changes a trip member's role. Only the trip owner can do this.
    public TripMemberResponse updateMemberRole(
            Long tripId,
            Long targetUserId,
            String authenticatedEmail,
            UpdateMemberRoleRequest request) {

        User actor = getUserByEmail(authenticatedEmail);
        Trip trip = getTrip(tripId);

        // Verify that the person making the request owns the trip.
        requireOwnership(trip, actor);

        // OWNER role cannot be assigned through this operation.
        if (request.role() == TripMemberRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "OWNER role cannot be assigned through this endpoint");
        }

        // Find the target user within this particular trip.
        TripMember target = tripMemberRepository
                .findByTripIdAndUserId(tripId, targetUserId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Trip member not found"));

        // Prevent modification of the existing owner's role.
        if (target.getRole() == TripMemberRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The owner role cannot be changed here");
        }

        target.setRole(request.role());

        TripMember saved = tripMemberRepository.save(target);
        return toMemberResponse(saved);
    }

    // Removes a member from a trip. Only the owner can perform this action.
    @CacheEvict(
            value = "myTrips",
            allEntries = true
    )
    public void removeMember(
            Long tripId, Long targetUserId, String authenticatedEmail) {

        User actor = getUserByEmail(authenticatedEmail);
        Trip trip = getTrip(tripId);

        requireOwnership(trip, actor);

        // Find the target membership record.
        TripMember target = tripMemberRepository
                .findByTripIdAndUserId(tripId, targetUserId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Trip member not found"));

        // The owner cannot remove themselves through this method.
        if (target.getRole() == TripMemberRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Trip owner cannot be removed");
        }

        tripMemberRepository.delete(target);
    }

    // Finds a trip using its ID or throws a not-found exception.
    private Trip getTrip(Long tripId) {
        return tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Trip not found with id: " + tripId));
    }

    // Finds a user using their email.
    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Authenticated user not found"));
    }

    // Checks whether the given user is a member of the given trip.
    private void requireMembership(Long tripId, Long userId) {
        if (!tripMemberRepository.existsByTripIdAndUserId(tripId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not a member of this trip");
        }
    }

    // Converts a Trip entity into a TripResponse DTO.
    private TripResponse toTripResponse(Trip trip) {
        return new TripResponse(
                trip.getId(),
                trip.getTitle(),
                trip.getDescription(),
                trip.getDestination(),
                trip.getStartDate(),
                trip.getEndDate(),
                trip.getOwner().getId(),
                trip.getOwner().getFullName()
        );
    }

    // Checks whether the authenticated user is the owner of the trip.
    private void requireOwnership(Trip trip, User user) {

        boolean isOwner =
                trip.getOwner().getId().equals(user.getId());

        if (!isOwner) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only the trip owner can perform this action");
        }
    }

    // Converts a TripMember entity into a TripMemberResponse DTO.
    private TripMemberResponse toMemberResponse(TripMember member) {
        return new TripMemberResponse(
                member.getUser().getId(),
                member.getUser().getFullName(),
                member.getUser().getEmail(),
                member.getRole(),
                member.getJoinedAt()
        );
    }

    // Validates the trip's start and end dates.
    private void validateDates(LocalDate startDate, LocalDate endDate) {

        if (endDate.isBefore(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "End date cannot be before start date");
        }
    }
}
