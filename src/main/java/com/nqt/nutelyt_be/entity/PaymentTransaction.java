package com.nqt.nutelyt_be.entity;

import com.nqt.nutelyt_be.constant.PaymentTransactionStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "payment_transactions",
        indexes = {
                @Index(
                        name = "idx_payment_order",
                        columnList = "order_id"
                ),
                @Index(
                        name = "idx_payment_sepay_id",
                        columnList = "sepay_transaction_id"
                )
        },
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_payment_sepay_transaction",
                        columnNames = "sepay_transaction_id"
                )
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PaymentTransaction {

    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    /**
     * Có thể null nếu webhook nhận được
     * nhưng không tìm thấy order tương ứng.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    MembershipOrder order;

    /**
     * field "id" SePay gửi trong webhook.
     *
     * Dùng UNIQUE để chống xử lý webhook hai lần.
     */
    @Column(
            name = "sepay_transaction_id",
            nullable = false,
            unique = true
    )
    Long sepayTransactionId;

    /**
     * Ví dụ:
     * Vietcombank
     * MBBank
     */
    @Column(
            name = "gateway",
            length = 50
    )
    String gateway;

    /**
     * Mã tham chiếu của giao dịch ngân hàng.
     */
    @Column(
            name = "reference_code",
            length = 150
    )
    String referenceCode;

    /**
     * Mã SePay tìm được từ nội dung chuyển khoản.
     *
     * MEM48392715
     */
    @Column(
            name = "payment_code",
            length = 50
    )
    String paymentCode;

    @Column(
            name = "transfer_amount",
            nullable = false
    )
    Long transferAmount;

    @Column(
            name = "transfer_type",
            length = 20
    )
    String transferType;

    @Column(
            name = "content",
            length = 500
    )
    String content;

    @Column(
            name = "transaction_at"
    )
    Instant transactionAt;

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            length = 30
    )
    PaymentTransactionStatus status;

    /**
     * Giữ payload webhook để audit/debug.
     */
    @Lob
    @Column(
            name = "raw_payload",
            columnDefinition = "TEXT"
    )
    String rawPayload;

    @Column(
            name = "created_at",
            nullable = false
    )
    Instant createdAt;
}
