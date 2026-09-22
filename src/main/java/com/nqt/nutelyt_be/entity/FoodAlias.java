package com.nqt.nutelyt_be.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@Entity
@Table(
        name = "food_aliases",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_food_alias",
                        columnNames = {"food_id", "normalized_alias"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_food_alias_normalized",
                        columnList = "normalized_alias"
                )
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FoodAlias {
    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "food_id", nullable = false)
    Food food;

    @Column(nullable = false, length = 255)
    String alias;

    @Column(name = "normalized_alias", nullable = false, length = 255)
    String normalizedAlias;
}
