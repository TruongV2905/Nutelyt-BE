package com.nqt.nutelyt_be.entity;

import com.nqt.nutelyt_be.constant.MembershipPlanCode;
import com.nqt.nutelyt_be.constant.SubscriptionStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "user_subscriptions",
        indexes = {
                @Index(
                        name = "idx_subscription_user_status",
                        columnList = "user_id,status"
                )
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UserSubscription {
    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    @ManyToOne(
            fetch = FetchType.LAZY,
            optional = false
    )
    @JoinColumn(
            name = "user_id",
            nullable = false
    )
    User user;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "plan_code",
            nullable = false,
            length = 50
    )
    MembershipPlanCode planCode;

    /**
     * Order nào đã kích hoạt subscription này.
     */
    @OneToOne(
            fetch = FetchType.LAZY,
            optional = false
    )
    @JoinColumn(
            name = "order_id",
            nullable = false,
            unique = true
    )
    MembershipOrder order;

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            length = 30
    )
    SubscriptionStatus status;

    @Column(
            name = "started_at",
            nullable = false
    )
    Instant startedAt;

    @Column(
            name = "expires_at",
            nullable = false
    )
    Instant expiresAt;

    @Column(
            name = "cancelled_at"
    )
    Instant cancelledAt;
}
