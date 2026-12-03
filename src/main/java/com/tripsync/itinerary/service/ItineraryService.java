
package com.tripsync.itinerary.service;

import com.tripsync.itinerary.dto.*;
import com.tripsync.itinerary.entity.Activity;
import com.tripsync.itinerary.entity.Itinerary;
import com.tripsync.itinerary.repository.ActivityRepository;
import com.tripsync.itinerary.repository.ItineraryRepository;
import com.tripsync.trip.entity.Trip;
import com.tripsync.trip.repository.TripMemberRepository;
import com.tripsync.trip.repository.TripRepository;
import com.tripsync.user.entity.User;
import com.tripsync.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional
public class ItineraryService {

    // Repositories required to manage itineraries, activities, trips, members and users.
    private final ActivityRepository activityRepository;
    private final ItineraryRepository itineraryRepository;
    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;
    private final UserRepository userRepository;

    // Creates a new itinerary for a particular trip.
    public ItineraryResponse createItinerary(Long tripId, String authenticatedEmail,
                                             CreateItineraryRequest request) {

        User user = getUser(authenticatedEmail);
        Trip trip = getTrip(tripId);

        // Only users with editing permission can create an itinerary.
        requireCanEdit(trip, user);

        LocalDate date = request.date();

        // Prevent multiple itineraries for the same trip date.
        if (itineraryRepository.existsByTripIdAndItineraryDate(tripId, date)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "An itinerary already exists for this date");
        }

        // Create and associate the itinerary with the trip.
        Itinerary itinerary = new Itinerary();
        itinerary.setTrip(trip);
        itinerary.setItineraryDate(date);
        itinerary.setNotes(request.note());

        Itinerary saved = itineraryRepository.save(itinerary);

        return toItineraryResponse(saved);
    }

    // Retrieves all itineraries of a trip, ordered by date.
    @Transactional(readOnly = true)
    public List<ItineraryResponse> getItineraries(Long tripId, String authenticatedEmail) {

        User user = getUser(authenticatedEmail);
        Trip trip = getTrip(tripId);

        // Any user with trip access can view itineraries.
        requireTripAccess(trip, user);

        return itineraryRepository.findByTripOrderByItineraryDateAsc(tripId)
                .stream()
                .map(this::toItineraryResponse)
                .toList();
    }

    // Retrieves a specific itinerary belonging to a trip.
    @Transactional(readOnly = true)
    public ItineraryResponse getItinerary(Long tripId, Long itineraryId,
                                          String authenticatedEmail) {

        User user = getUser(authenticatedEmail);
        Trip trip = getTrip(tripId);

        requireCanEdit(trip, user);

        // Ensures the requested itinerary actually belongs to this trip.
        Itinerary itinerary = getItineraryForTrip(tripId, itineraryId);

        return toItineraryResponse(itinerary);
    }

    // Updates the date and notes of an existing itinerary.
    public ItineraryResponse updateItinerary(Long tripId, Long itineraryId,
                                             String authenticatedEmail,
                                             UpdateItineraryRequest request) {

        User user = getUser(authenticatedEmail);
        Trip trip = getTrip(tripId);
        requireCanEdit(trip, user);

        Itinerary itinerary = getItineraryForTrip(tripId, itineraryId);

        // Check for another itinerary with the same date, excluding the current one.
        if (itineraryRepository.existsByTripIdAndItineraryDateAndIdNot(
                tripId, request.date(), itineraryId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "An itinerary already exists for this date");
        }

        itinerary.setItineraryDate(request.date());
        itinerary.setNotes(request.note());

        return toItineraryResponse(itineraryRepository.save(itinerary));
    }

    // Deletes an itinerary after checking the user's permission.
    public void deleteItinerary(Long tripId, Long itineraryId, String authenticatedEmail) {

        User user = getUser(authenticatedEmail);
        Trip trip = getTrip(tripId);
        requireCanEdit(trip, user);

        Itinerary itinerary = getItineraryForTrip(tripId, itineraryId);
        itineraryRepository.delete(itinerary);
    }

    // Creates a new activity inside an existing itinerary.
    public ActivityResponse createActivity(Long tripId, Long itineraryId,
                                           String authenticatedEmail,
                                           CreateActivityRequest request) {

        User user = getUser(authenticatedEmail);
        Trip trip = getTrip(tripId);
        requireCanEdit(trip, user);

        Itinerary itinerary = getItineraryForTrip(tripId, itineraryId);

        // Ensure the activity has a valid start and end time.
        validateActivityTimes(request.startTime(), request.endTime());

        Activity activity = new Activity();
        activity.setItinerary(itinerary);
        activity.setTitle(request.title());
        activity.setDescription(request.description());
        activity.setLocation(request.location());
        activity.setStartTime(request.startTime());
        activity.setEndTime(request.endTime());
        activity.setEstimatedCost(request.estimatedCost());
        activity.setDisplayOrder(request.displayOrder());

        return toActivityResponse(activityRepository.save(activity));
    }

    // Retrieves all activities of an itinerary in their display order.
    @Transactional(readOnly = true)
    public List<ActivityResponse> getActivities(Long tripId, Long itineraryId,
                                                String authenticatedEmail) {

        User user = getUser(authenticatedEmail);
        Trip trip = getTrip(tripId);

        // Users with trip access can view its activities.
        requireTripAccess(trip, user);

        Itinerary itinerary = getItineraryForTrip(tripId, itineraryId);

        return activityRepository.findByItineraryIdOrderByDisplayOrderAsc(itinerary.getId())
                .stream()
                .map(this::toActivityResponse)
                .toList();
    }

    // Updates an existing activity.
    public ActivityResponse updateActivity(Long tripId, Long itineraryId,
                                           Long activityId, String authenticatedEmail,
                                           UpdateActivityRequest request) {

        User user = getUser(authenticatedEmail);
        Trip trip = getTrip(tripId);
        requireCanEdit(trip, user);

        Itinerary itinerary = getItineraryForTrip(tripId, itineraryId);

        // Find the activity only if it belongs to the requested itinerary.
        Activity activity = activityRepository.findByIdAndItineraryId(activityId, itineraryId)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Activity not found"));

        validateActivityTimes(request.startTime(), request.endTime());

        activity.setTitle(request.title());
        activity.setDescription(request.description());
        activity.setLocation(request.location());
        activity.setStartTime(request.startTime());
        activity.setEndTime(request.endTime());
        activity.setEstimatedCost(request.estimatedCost());
        activity.setDisplayOrder(request.displayOrder());

        return toActivityResponse(activityRepository.save(activity));
    }

    // Deletes an activity after verifying trip access and ownership of the itinerary.
    public void deleteActivity(Long tripId, Long itineraryId,
                               Long activityId, String authenticatedEmail) {

        User user = getUser(authenticatedEmail);
        Trip trip = getTrip(tripId);
        requireCanEdit(trip, user);

        getItineraryForTrip(tripId, itineraryId);

        Activity activity = activityRepository.findByIdAndItineraryId(activityId, itineraryId)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Activity not found"));

        activityRepository.delete(activity);
    }

    // Finds the authenticated user using their normalized email.
    private User getUser(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }

    // Finds a trip or throws 404 if it does not exist.
    private Trip getTrip(Long tripId) {
        return tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found"));
    }

    // Finds an itinerary and verifies that it belongs to the specified trip.
    private Itinerary getItineraryForTrip(Long tripId, Long itineraryId) {
        Itinerary itinerary = itineraryRepository.findById(itineraryId)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Itinerary not found"));

        if (!itinerary.getTrip().getId().equals(tripId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Itinerary not found for this trip");
        }

        return itinerary;
    }

    // Validates that the activity's end time is later than its start time.
    private void validateActivityTimes(java.time.LocalTime startTime,
                                       java.time.LocalTime endTime) {
        if (!endTime.isAfter(startTime)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Activity end time must be after start time");
        }
    }

    // Converts an itinerary entity into its response DTO, including its activities.
    private ItineraryResponse toItineraryResponse(Itinerary itinerary) {

        List<ActivityResponse> activities =
                activityRepository.findByItineraryIdOrderByDisplayOrderAsc(itinerary.getId())
                        .stream()
                        .map(this::toActivityResponse)
                        .toList();

        return new ItineraryResponse(
                itinerary.getId(),
                itinerary.getTrip().getId(),
                itinerary.getItineraryDate(),
                itinerary.getNotes(),
                activities
        );
    }

    // Converts an Activity entity into an ActivityResponse DTO.
    public ActivityResponse toActivityResponse(Activity activity) {
        return new ActivityResponse(
                activity.getId(),
                activity.getTitle(),
                activity.getDescription(),
                activity.getLocation(),
                activity.getStartTime(),
                activity.getEndTime(),
                activity.getEstimatedCost(),
                activity.getDisplayOrder()
        );
    }

    // Checks whether the user is allowed to view the trip.
    private void requireTripAccess(Trip trip, User user) {
        if (!canAccessTrip(trip, user)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You do not have access to this trip");
        }
    }

    // Checks whether the user is allowed to modify the trip's itinerary.
    private void requireCanEdit(Trip trip, User user) {
        if (!canEditTrip(trip, user)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You do not have permission to edit this trip.");
        }
    }

    // Checks whether the user is the trip owner or an existing trip member.
    private boolean canAccessTrip(Trip trip, User user) {
        if (trip.getOwner().getId().equals(user.getId())) {
            return true;
        }

        return tripMemberRepository.existsByTripIdAndUserId(
                trip.getId(), user.getId());
    }

    // Checks whether the user can edit.
    private boolean canEditTrip(Trip trip, User user) {
        if (trip.getOwner() != null && trip.getOwner().getId().equals(user.getId())) {
            return true;
        }

        return tripMemberRepository.existsByTripIdAndUserId(
                trip.getId(), user.getId());
    }
}
