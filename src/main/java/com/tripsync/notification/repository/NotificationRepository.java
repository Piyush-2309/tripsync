package com.tripsync.notification.repository;

import com.tripsync.notification.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    // Retrieve all notifications of a user, newest first
    List<Notification> findAllByRecipient_IdOrderByCreatedAtDesc(Long recipientId);

    // Retrieve only unread notifications of a user
    List<Notification> findAllByRecipient_IdAndReadFalseOrderByCreatedAtDesc(Long recipientId);

    // Count unread notifications of a user
    long countByRecipient_IdAndReadFalse(Long recipientId);

    // Find a particular notification belonging to a particular user
    Optional<Notification> findByIdAndRecipient_Id(Long id, Long recipientId);

    // Retrieve all unread notifications belonging to a user
    List<Notification> findAllByRecipient_IdAndReadFalse(Long recipientId);
}
