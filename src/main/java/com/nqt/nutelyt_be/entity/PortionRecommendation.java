package com.nqt.nutelyt_be.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "portion_recommendations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PortionRecommendation {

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

    @Column(
            name = "recommended_quantity",
            precision = 14,
            scale = 4
    )
    BigDecimal recommendedQuantity;

    @Column(
            name = "max_quantity",
            precision = 14,
            scale = 4
    )
    BigDecimal maxQuantity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unit_id")
    Unit unit;

    @Column(name = "recommended_frequency", length = 255)
    String recommendedFrequency;

    @Column(name = "pairing_advice", length = 2000)
    String pairingAdvice;

    @Column(name = "warning", length = 2000)
    String warning;

    @Column(length = 2000)
    String reason;

    @CreationTimestamp
    Instant createdAt;
}
