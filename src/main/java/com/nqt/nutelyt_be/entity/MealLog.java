package com.nqt.nutelyt_be.entity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;
@Entity
@Table(name = "meal_logs", uniqueConstraints = @UniqueConstraint(name = "uk_meal_user_request", columnNames = {"user_id", "client_request_id"}),
        indexes = @Index(name = "idx_meal_user_consumed", columnList = "user_id,consumedAt"))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class MealLog {
    @Id @GeneratedValue @UuidGenerator
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false) private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_id", nullable = false) private FoodAnalysis analysis;
    @Column(name = "client_request_id", nullable = false) private UUID clientRequestId;
    @Column(nullable = false, precision = 10, scale = 4) private java.math.BigDecimal servingAmount;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private com.nqt.nutelyt_be.constant.MealType mealType;
    @Column(nullable = false) private Instant consumedAt;
    @Column(nullable = false, columnDefinition = "LONGTEXT") private String nutritionSnapshot;
    @CreationTimestamp @Column(nullable = false, updatable = false)
    private Instant createdAt;
}

