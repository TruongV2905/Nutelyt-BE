package com.nqt.nutelyt_be.entity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "ingredient_substitutions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class IngredientSubstitution {
    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_adjustment_id", nullable = false)
    RecipeAdjustment recipeAdjustment;

    // Ingredient gốc trong recipe
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "original_ingredient_id", nullable = false)
    RecipeIngredient originalIngredient;

    // Food dùng để thay thế
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "replacement_food_id", nullable = false)
    Food replacementFood;

    @Column(name = "replacement_quantity", precision = 14, scale = 4)
    BigDecimal replacementQuantity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replacement_unit_id")
    Unit replacementUnit;

    @Column(length = 2000)
    String reason;
}
