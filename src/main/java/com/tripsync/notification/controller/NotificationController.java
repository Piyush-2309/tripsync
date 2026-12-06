
package com.tripsync.notification.controller;

import com.tripsync.notification.dto.NotificationResponse;
import com.tripsync.notification.dto.UnreadCountResponse;
import com.tripsync.notification.service.NotificationService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    // Extract the email of the currently authenticated user.
    private String getAuthenticatedEmail(Authentication authentication) {

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required"
            );
        }

        return authentication.getName();
    }

    // 1. Get all notifications of the authenticated user.
    @GetMapping
    public ResponseEntity<List<NotificationResponse>> getAllNotifications(
            Authentication authentication) {

        String email = getAuthenticatedEmail(authentication);

        return ResponseEntity.ok(
                notificationService.getAllNotifications(email)
        );
    }

    // 2. Get the unread notification count.
    @GetMapping("/unread-count")
    public ResponseEntity<UnreadCountResponse> getUnreadCount(
            Authentication authentication) {

        String email = getAuthenticatedEmail(authentication);

        return ResponseEntity.ok(
                notificationService.getUnreadCount(email)
        );
    }

    // 3. Mark a particular notification as read.
    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable Long notificationId,
            Authentication authentication) {

        String email = getAuthenticatedEmail(authentication);

        return ResponseEntity.ok(
                notificationService.markAsRead(notificationId, email)
        );
    }

    // 4. Mark all unread notifications as read.
    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAllAsRead(
            Authentication authentication) {

        String email = getAuthenticatedEmail(authentication);

        notificationService.markAllAsRead(email);

        return ResponseEntity.noContent().build();
    }

    // 5. Delete a particular notification.
    @DeleteMapping("/{notificationId}")
    public ResponseEntity<Void> deleteNotification(
            @PathVariable Long notificationId,
            Authentication authentication) {

        String email = getAuthenticatedEmail(authentication);

        notificationService.deleteNotification(notificationId, email);

        return ResponseEntity.noContent().build();
    }
}
