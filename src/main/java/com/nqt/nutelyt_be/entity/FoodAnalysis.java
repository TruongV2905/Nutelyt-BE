package com.nqt.nutelyt_be.entity;

import com.nqt.nutelyt_be.constant.FoodUsageType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "food_analyses")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FoodAnalysis {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversation_id")
    AiConversation conversation;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    com.nqt.nutelyt_be.constant.EatingContext eatingContext;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    com.nqt.nutelyt_be.constant.MealDecision decision;

    @Column(columnDefinition = "LONGTEXT")
    String resultSnapshot;

    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "food_id", nullable = false)
    Food food;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipe_id")
    Recipe recipe;

    @Enumerated(EnumType.STRING)
    @Column(name = "usage_type", nullable = false, length = 40)
    FoodUsageType usageType;

    /*
     * User dự định sử dụng bao nhiêu.
     */
    @Column(
            name = "usage_quantity",
            precision = 14,
            scale = 4
    )
    BigDecimal usageQuantity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usage_unit_id")
    Unit usageUnit;

    /*
     * User thực tế ăn bao nhiêu phần.
     *
     * VD món chia 8 phần nhưng user ăn 2 phần.
     */
    @Column(
            name = "consumed_servings",
            precision = 8,
            scale = 2
    )
    BigDecimal consumedServings;

    /*
     * 0 - 100
     */
    @Column(name = "suitability_score")
    Integer suitabilityScore;

    @Column(name = "risk_summary", length = 3000)
    String riskSummary;

    @Column(name = "recommendation", length = 3000)
    String recommendation;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt;
}
