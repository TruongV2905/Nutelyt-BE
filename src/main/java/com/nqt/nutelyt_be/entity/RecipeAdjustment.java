package com.nqt.nutelyt_be.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "recipe_adjustments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RecipeAdjustment {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "original_analysis_id")
    FoodAnalysis originalAnalysis;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "adjusted_analysis_id")
    FoodAnalysis adjustedAnalysis;


    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    // User yêu cầu điều chỉnh
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    User user;

    // Công thức gốc
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "original_recipe_id", nullable = false)
    Recipe originalRecipe;

    // Công thức sau AI điều chỉnh
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "adjusted_recipe_id")
    Recipe adjustedRecipe;

    @Column(name = "original_score")
    Integer originalScore;

    @Column(name = "adjusted_score")
    Integer adjustedScore;

    @Column(name = "risk_summary", length = 3000)
    String riskSummary;

    @Column(name = "adjustment_summary", length = 3000)
    String adjustmentSummary;

    @Column(name = "portion_advice", length = 2000)
    String portionAdvice;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt;
}
