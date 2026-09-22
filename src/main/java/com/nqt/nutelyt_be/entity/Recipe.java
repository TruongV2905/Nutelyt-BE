package com.nqt.nutelyt_be.entity;

import com.nqt.nutelyt_be.constant.RecipeSourceType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(
        name = "recipes",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_recipe_source_identity",
                        columnNames = {"source_type", "source_name", "source_external_id"}
                )
        },
        indexes = {
                @Index(name = "idx_recipe_food", columnList = "food_id"),
                @Index(name = "idx_recipe_name", columnList = "name")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Recipe {

    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    /*
     * Món ăn mà recipe tạo ra.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "food_id", nullable = false)
    Food food;

    @Column(nullable = false, length = 255)
    String name;

    @Column(length = 4000)
    String description;

    /*
     * Số phần ăn recipe tạo ra.
     */
    Integer servings;

    /*
     * User tự tạo recipe thì owner != null.
     * Dataset/Admin recipe thì null.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_user_id")
    User owner;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    RecipeSourceType sourceType;

    @Column(name = "source_name", length = 100)
    String sourceName;

    @Column(name = "source_external_id", length = 255)
    String sourceExternalId;

    @Column(name = "source_url", length = 1000)
    String sourceUrl;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    Boolean isActive = true;

    @Builder.Default
    @OneToMany(
            mappedBy = "recipe",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    List<RecipeIngredient> ingredients = new ArrayList<>();

    @Builder.Default
    @OneToMany(
            mappedBy = "recipe",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    List<RecipeStep> steps = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    Instant updatedAt;
}
