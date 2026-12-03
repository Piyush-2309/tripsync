package com.tripsync.trip.entity;

import com.tripsync.common.entity.BaseEntity;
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
@Table(name = "trip_members", uniqueConstraints = {
        @UniqueConstraint(
                name = "uk_trip_members_trip_user",
                columnNames = {"trip_id", "user_id"}
        )
})
//uniqueConstraint is used to define the unique key in the database table.
//Here both trip_id and user_id combination serves as unique key.
//Important for database integrity. Same user cannot be the part of same trip multiple times.
//Different Users can be part of same trip and same user can be part of different trips

public class TripMember extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TripMemberRole role = TripMemberRole.VIEWER;

    @Column(name = "joined_at", nullable = false)
    private LocalDateTime joinedAt;
}
