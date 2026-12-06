package com.tripsync.notification.service;

import com.tripsync.notification.dto.NotificationResponse;
import com.tripsync.notification.dto.UnreadCountResponse;
import com.tripsync.notification.entity.Notification;
import com.tripsync.notification.enums.NotificationType;
import com.tripsync.notification.repository.NotificationRepository;
import com.tripsync.trip.entity.Trip;
import com.tripsync.user.entity.User;
import com.tripsync.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    /*
     * INTERNAL METHOD:
     * Called by TripInvitationService.
     * Creates a notification for a particular user.
     */
    @Transactional
    public void createNotification(
            User recipient,
            Trip trip,
            NotificationType type,
            String title,
            String message
    ) {
        Notification notification = new Notification();

        notification.setRecipient(recipient);
        notification.setTrip(trip);
        notification.setNotificationType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRead(false);

        notificationRepository.save(notification);
    }

    // Fetch all notifications belonging to the authenticated user.
    @Transactional(readOnly = true)
    public List<NotificationResponse> getAllNotifications(String authenticatedEmail) {

        Long userId = getUserId(authenticatedEmail);
        return notificationRepository
                .findAllByRecipient_IdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Fetch the unread notification count for the authenticated user.
    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount(String authenticatedEmail) {

        Long userId = getUserId(authenticatedEmail);
        long count = notificationRepository
                .countByRecipient_IdAndReadFalse(userId);

        return new UnreadCountResponse(count);
    }

    // Mark one notification as read.
    @Transactional
    public NotificationResponse markAsRead(Long notificationId, String authenticatedEmail) {

        Long userId = getUserId(authenticatedEmail);
        Notification notification = notificationRepository
                .findByIdAndRecipient_Id(notificationId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Notification not found"
                ));

        notification.setRead(true);

        return mapToResponse(notification);
    }

    // Mark all unread notifications of the authenticated user as read.
    @Transactional
    public void markAllAsRead(String authenticatedEmail) {

        Long userId = getUserId(authenticatedEmail);
        List<Notification> notifications = notificationRepository
                .findAllByRecipient_IdAndReadFalse(userId);

        notifications.forEach(notification -> notification.setRead(true));

        // JPA dirty checking updates the managed entities at transaction commit.
    }

    // Delete a notification only if it belongs to the authenticated user.
    @Transactional
    public void deleteNotification(Long notificationId, String authenticatedEmail) {

        Long userId = getUserId(authenticatedEmail);
        Notification notification = notificationRepository
                .findByIdAndRecipient_Id(notificationId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Notification not found"
                ));

        notificationRepository.delete(notification);
    }

    // Convert the entity into a safe response DTO.
    private NotificationResponse mapToResponse(Notification notification) {

        return new NotificationResponse(
                notification.getId(),
                notification.getTrip().getId(),
                notification.getNotificationType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.isRead(),
                notification.getCreatedAt()
        );
    }

    // Resolve the authenticated user's database ID using their email.
    private Long getUserId(String authenticatedEmail) {

        return userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ))
                .getId();
    }
}
