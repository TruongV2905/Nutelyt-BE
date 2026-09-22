package com.nqt.nutelyt_be.entity;

import com.nqt.nutelyt_be.constant.IngredientRole;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(
        name = "recipe_ingredients",
        indexes = {
                @Index(
                        name = "idx_recipe_ingredient_recipe",
                        columnList = "recipe_id"
                ),
                @Index(
                        name = "idx_recipe_ingredient_food",
                        columnList = "food_id"
                )
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RecipeIngredient {
    @Builder.Default
    @Column(name = "is_optional", nullable = false)
    @org.hibernate.annotations.ColumnDefault("false")
    Boolean optional = false;

    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id", nullable = false)
    Recipe recipe;

    /*
     * Có thể null trong trường hợp importer chưa resolve
     * được ingredient thành Food.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "food_id")
    Food food;

    /*
     * Chuỗi nguyên bản từ dataset.
     *
     * VD:
     * "1/2 muỗng cà phê muối"
     */
    @Column(name = "raw_text", nullable = false, length = 1000)
    String rawText;

    /*
     * Sau khi parse:
     * 1/2 -> 0.5
     */
    @Column(precision = 14, scale = 4)
    BigDecimal quantity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unit_id")
    Unit unit;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    IngredientRole role;

    @Column(length = 1000)
    String note;

    @Column(name = "display_order")
    Integer displayOrder;
}
