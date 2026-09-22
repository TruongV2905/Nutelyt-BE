package com.nqt.nutelyt_be.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(
        name = "food_nutrients",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_food_nutrient",
                        columnNames = {"food_id", "nutrient_id"}
                )
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FoodNutrient {
    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "food_id", nullable = false)
    Food food;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "nutrient_id", nullable = false)
    Nutrient nutrient;

    /*
     * VD: 5 gram sugar
     */
    @Column(nullable = false, precision = 14, scale = 4)
    BigDecimal amount;

    /*
     * VD: tính trên 100 ml.
     */
    @Column(
            name = "basis_quantity",
            nullable = false,
            precision = 14,
            scale = 4
    )
    BigDecimal basisQuantity;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "basis_unit_id", nullable = false)
    Unit basisUnit;
}
