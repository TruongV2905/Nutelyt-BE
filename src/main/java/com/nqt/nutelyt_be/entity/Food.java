package com.nqt.nutelyt_be.entity;

import com.nqt.nutelyt_be.constant.FoodType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "foods",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_food_source_identity",
                        columnNames = {"source_name", "source_external_id"}
                )
        },
        indexes = {
                @Index(name = "idx_food_name", columnList = "name"),
                @Index(name = "idx_food_normalized_name", columnList = "normalized_name"),
                @Index(name = "idx_food_type", columnList = "type"),
                @Index(name = "idx_food_barcode", columnList = "barcode")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Food {
    @Builder.Default
    @Column(name = "safety_reviewed", nullable = false)
    @org.hibernate.annotations.ColumnDefault("false")
    Boolean safetyReviewed = false;

    @Builder.Default
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "food_allergies",
            joinColumns = @JoinColumn(name = "food_id"),
            inverseJoinColumns = @JoinColumn(name = "allergy_id"))
    java.util.Set<Allergy> allergies = new java.util.LinkedHashSet<>();

    @Builder.Default
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "food_incompatible_diets", joinColumns = @JoinColumn(name = "food_id"))
    @Column(name = "diet_code", length = 50)
    java.util.Set<String> incompatibleDietCodes = new java.util.LinkedHashSet<>();

    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    @Column(nullable = false, length = 255)
    String name;

    @Column(name = "normalized_name", nullable = false, length = 255)
    String normalizedName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    FoodType type;

    @Column(length = 150)
    String category;

    @Column(length = 2000)
    String description;

    @Column(name = "image_url", length = 1000)
    String imageUrl;

    @Column(length = 100)
    String barcode;

    @Column(length = 255)
    String brand;

    /*
     * Nguồn dữ liệu.
     * VD: vietnamese_recipe_dataset
     */
    @Column(name = "source_name", length = 100)
    String sourceName;

    /*
     * ID/key của record bên dataset ngoài nếu có.
     */
    @Column(name = "source_external_id", length = 255)
    String sourceExternalId;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    Instant updatedAt;
}
