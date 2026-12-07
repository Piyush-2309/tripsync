
package com.tripsync.invitation.service;

import com.tripsync.invitation.dto.InvitationResponse;
import com.tripsync.invitation.dto.InviteMemberRequest;
import com.tripsync.invitation.enums.InvitationStatus;
import com.tripsync.invitation.entity.TripInvitation;
import com.tripsync.invitation.repository.TripInvitationRepository;
import com.tripsync.notification.enums.NotificationType;
import com.tripsync.trip.entity.Trip;
import com.tripsync.trip.entity.TripMember;
import com.tripsync.trip.enums.TripMemberRole;
import com.tripsync.trip.repository.TripMemberRepository;
import com.tripsync.trip.repository.TripRepository;
import com.tripsync.user.entity.User;
import com.tripsync.user.repository.UserRepository;
import com.tripsync.notification.service.NotificationService;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TripInvitationService {

    private final TripInvitationRepository tripInvitationRepository;
    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;
    private final UserRepository userRepository;
    // Responsible for creating in-app notifications.
    private final NotificationService notificationService;


    // Responsible only for sending invitation emails.
    private final InvitationEmailService emailService;

    // SecureRandom generates unpredictable invitation tokens.
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    // Default invitation validity is 48 hours.
    @Value("${app.invitation.expiration-hours:48}")
    private int expirationHours;


    // --------------------------------------------------
    // 1. INVITE A MEMBER
    // --------------------------------------------------

    @Transactional
    public InvitationResponse inviteMember(
            Long tripId,
            InviteMemberRequest request,
            String authenticatedEmail) {

        // Find the user who is sending the invitation.
        User inviter = getUser(authenticatedEmail);

        // Find the trip for which the invitation is being sent.
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Trip not found"
                        ));

        // Only the trip owner can invite new members.
        if (trip.getOwner() == null ||
                !trip.getOwner().getId().equals(inviter.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only the trip owner can invite members"
            );
        }

        // Validate invitation expiry configuration.
        if (expirationHours <= 0) {
            throw new IllegalStateException(
                    "Invitation expiration hours must be greater than zero"
            );
        }

        // Validate the incoming request.
        if (request == null ||
                request.email() == null ||
                request.email().isBlank() ||
                request.role() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Valid email and role are required"
            );
        }

        // Normalize the invitee email before storing or comparing it.
        String inviteeEmail = normalizeEmail(request.email());

        // Prevent the owner from inviting themselves.
        if (inviteeEmail.equals(normalizeEmail(inviter.getEmail()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot invite yourself"
            );
        }

        // OWNER permission cannot be assigned through an invitation.
        if (request.role() == TripMemberRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "OWNER role cannot be assigned through an invitation"
            );
        }

        // Check whether the invitee already has an account.
        // An invitation is still allowed if the user is not registered.
        Optional<User> existingUser =
                userRepository.findByEmail(inviteeEmail);

        // An existing user must not be invited again if already a member.
        if (existingUser.isPresent() &&
                tripMemberRepository.existsByTripIdAndUserId(
                        tripId,
                        existingUser.get().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "User is already a member of this trip"
            );
        }

        // Prevent multiple pending invitations for the same email and trip.
        boolean pendingInvitation =
                tripInvitationRepository
                        .existsByTripIdAndInviteeEmailIgnoreCaseAndStatus(
                                tripId,
                                inviteeEmail,
                                InvitationStatus.PENDING
                        );

        if (pendingInvitation) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A pending invitation already exists for this email"
            );
        }

        // Generate a raw token to include in the invitation email.
        String rawToken = generateToken();

        // Create the invitation entity.
        TripInvitation invitation = new TripInvitation();

        invitation.setTrip(trip);
        invitation.setInvitedBy(inviter);
        invitation.setInviteeEmail(inviteeEmail);
        invitation.setProposedRole(request.role());
        invitation.setStatus(InvitationStatus.PENDING);

        // Set the invitation expiry date.
        invitation.setExpiresAt(
                LocalDateTime.now().plusHours(expirationHours)
        );

        // Store only the SHA-256 hash, never the raw token.
        invitation.setTokenHash(hashToken(rawToken));

        // Save the invitation in the database.
        TripInvitation savedInvitation =
                tripInvitationRepository.save(invitation);

        // Send the raw token to the invitee through email.
        // The email service will use it to construct the acceptance link.
        emailService.sendInvitation(
                inviteeEmail,
                trip.getTitle(),
                rawToken
        );

        // Create an in-app notification only if the invitee is registered.
        existingUser.ifPresent(invitee -> {

            notificationService.createNotification(
                    invitee,
                    trip,
                    NotificationType.TRIP_INVITATION_RECEIVED,
                    "New Trip Invitation",
                    "You have been invited to join " + trip.getTitle() + "."
            );

        });

        // Return a safe DTO without exposing the token or its hash.
        return toResponse(savedInvitation);
    }


    // --------------------------------------------------
    // 2. ACCEPT AN INVITATION
    // --------------------------------------------------

    @Transactional
    @CacheEvict(
            value = "myTrips",
            key = "#authenticatedEmail"
    )
    public InvitationResponse acceptInvitation(
            String token,
            String authenticatedEmail) {

        // Find the currently authenticated user.
        User user = getUser(authenticatedEmail);

        // Find the invitation using the hash of the supplied token.
        TripInvitation invitation = getInvitationByToken(token);

        // Verify that the invitation belongs to this user and is valid.
        validateInvitation(invitation, user);

        Trip trip = invitation.getTrip();

        // Do not add the same user to the same trip twice.
        if (tripMemberRepository.existsByTripIdAndUserId(
                trip.getId(),
                user.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You are already a member of this trip"
            );
        }

        // Create a new trip membership after successful validation.
        TripMember member = new TripMember();

        member.setTrip(trip);
        member.setUser(user);
        member.setRole(invitation.getProposedRole());
        member.setJoinedAt(LocalDateTime.now());

        // Persist the new membership.
        tripMemberRepository.save(member);

        // Mark the invitation as accepted.
        invitation.setStatus(InvitationStatus.ACCEPTED);

        TripInvitation savedInvitation =
                tripInvitationRepository.save(invitation);

        // Notify the trip owner that the invitation was accepted.
        notificationService.createNotification(
                trip.getOwner(),
                trip,
                NotificationType.TRIP_INVITATION_ACCEPTED,
                "Invitation Accepted",
                user.getEmail() + " accepted your invitation to join "
                        + trip.getTitle() + "."
        );

        // Return the updated invitation details.
        return toResponse(savedInvitation);
    }


    // --------------------------------------------------
    // 3. REJECT AN INVITATION
    // --------------------------------------------------

    @Transactional
    public InvitationResponse rejectInvitation(
            String token,
            String authenticatedEmail) {

        // Find the currently authenticated user.
        User user = getUser(authenticatedEmail);

        // Find the invitation using the supplied token.
        TripInvitation invitation = getInvitationByToken(token);

        // The same ownership, status and expiry checks apply.
        validateInvitation(invitation, user);

        // Mark the invitation as rejected.
        invitation.setStatus(InvitationStatus.REJECTED);

        // Save the updated invitation.
        TripInvitation savedInvitation =
                tripInvitationRepository.save(invitation);

        // Notify the trip owner that the invitation was rejected.
        notificationService.createNotification(
                invitation.getTrip().getOwner(),
                invitation.getTrip(),
                NotificationType.TRIP_INVITATION_REJECTED,
                "Invitation Rejected",
                user.getEmail() + " rejected your invitation to join "
                        + invitation.getTrip().getTitle() + "."
        );

        return toResponse(savedInvitation);
    }


    // --------------------------------------------------
    // 4. FIND USER
    // --------------------------------------------------

    private User getUser(String email) {

        String normalizedEmail = normalizeEmail(email);

        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        ));
    }


    // --------------------------------------------------
    // 5. FIND INVITATION USING TOKEN
    // --------------------------------------------------

    private TripInvitation getInvitationByToken(String token) {

        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invitation token is required"
            );
        }

        // Hash the received token before searching the database.
        String tokenHash = hashToken(token);

        return tripInvitationRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Invalid invitation token"
                        ));
    }


    // --------------------------------------------------
    // 6. VALIDATE INVITATION
    // --------------------------------------------------

    private void validateInvitation(
            TripInvitation invitation,
            User user) {

        // Only the user whose email was invited can accept or reject it.
        if (!normalizeEmail(invitation.getInviteeEmail())
                .equals(normalizeEmail(user.getEmail()))) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This invitation belongs to another email address"
            );
        }

        // An invitation can only be processed once.
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invitation has already been processed"
            );
        }

        // Check whether the invitation has expired.
        if (invitation.getExpiresAt() == null ||
                !invitation.getExpiresAt().isAfter(LocalDateTime.now())) {

            throw new ResponseStatusException(
                    HttpStatus.GONE,
                    "Invitation has expired"
            );
        }
    }


    // --------------------------------------------------
    // 7. GENERATE SECURE TOKEN
    // --------------------------------------------------

    private String generateToken() {

        // Generate 32 cryptographically secure random bytes.
        byte[] bytes = new byte[32];

        SECURE_RANDOM.nextBytes(bytes);

        // Convert to URL-safe Base64 without padding.
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }


    // --------------------------------------------------
    // 8. HASH TOKEN USING SHA-256
    // --------------------------------------------------

    private String hashToken(String token) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            // SHA-256 produces a 64-character hexadecimal string.
            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 algorithm is unavailable",
                    exception
            );
        }
    }


    // --------------------------------------------------
    // 9. NORMALIZE EMAIL
    // --------------------------------------------------

    private String normalizeEmail(String email) {

        if (email == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email is required"
            );
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }


    // --------------------------------------------------
    // 10. CONVERT ENTITY TO RESPONSE DTO
    // --------------------------------------------------

    private InvitationResponse toResponse(TripInvitation invitation) {

        return new InvitationResponse(
                invitation.getId(),
                invitation.getTrip().getId(),
                invitation.getInviteeEmail(),
                invitation.getProposedRole(),
                invitation.getStatus(),
                invitation.getExpiresAt()
        );
    }
}
