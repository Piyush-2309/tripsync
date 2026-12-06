package com.tripsync.invitation.entity;

import com.tripsync.common.entity.BaseEntity;
import com.tripsync.invitation.enums.InvitationStatus;
import com.tripsync.trip.entity.Trip;
import com.tripsync.trip.enums.TripMemberRole;
import com.tripsync.user.entity.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "invitations")
public class TripInvitation extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The trip to which the invitation belongs
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    // User who sent the invitation
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invited_by_id", nullable = false)
    private User invitedBy;

    // Email address of the invited person
    @Column(name = "invitee_email", nullable = false, length = 150)
    private String inviteeEmail;

    // Role assigned after successful acceptance
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TripMemberRole proposedRole = TripMemberRole.VIEWER;

    // Current invitation state
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InvitationStatus status = InvitationStatus.PENDING;

    // SHA-256 hexadecimal hash of the invitation token
    @Column(name = "token_hash", length = 64, unique = true)
    private String tokenHash;

    // Invitation validity deadline
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
}
