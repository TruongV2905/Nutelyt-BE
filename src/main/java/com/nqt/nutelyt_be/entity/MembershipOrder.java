package com.nqt.nutelyt_be.entity;

import com.nqt.nutelyt_be.constant.MembershipOrderStatus;
import com.nqt.nutelyt_be.constant.MembershipPlanCode;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "membership_orders",
        indexes = {
                @Index(
                        name = "idx_membership_order_user",
                        columnList = "user_id"
                ),
                @Index(
                        name = "idx_membership_order_status",
                        columnList = "status"
                )
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class MembershipOrder {
    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    /**
     * Đồng thời có thể dùng làm mã chuyển khoản.
     *
     * Ví dụ:
     * MEM84725193
     */
    @Column(
            name = "order_code",
            nullable = false,
            unique = true,
            length = 50
    )
    String orderCode;

    @ManyToOne(
            fetch = FetchType.LAZY,
            optional = false
    )
    @JoinColumn(
            name = "user_id",
            nullable = false
    )
    User user;

    /**
     * BASIC không cần tạo order.
     *
     * PREMIUM_MONTHLY
     * PREMIUM_YEARLY
     */
    @Enumerated(EnumType.STRING)
    @Column(
            name = "plan_code",
            nullable = false,
            length = 50
    )
    MembershipPlanCode planCode;

    /**
     * Snapshot giá tại thời điểm đặt hàng.
     *
     * VND không cần phần thập phân.
     */
    @Column(
            nullable = false
    )
    Long amount;

    @Column(
            nullable = false,
            length = 3
    )
    @Builder.Default
    String currency = "VND";

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            length = 30
    )
    MembershipOrderStatus status;

    @Column(
            name = "created_at",
            nullable = false
    )
    Instant createdAt;

    /**
     * Thời hạn để thanh toán QR.
     * Ví dụ 15 phút.
     */
    @Column(
            name = "expires_at",
            nullable = false
    )
    Instant expiresAt;

    @Column(
            name = "paid_at"
    )
    Instant paidAt;
}
