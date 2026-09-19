package com.nqt.nutelyt_be.entity;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@MappedSuperclass
@SuperBuilder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public abstract class CatalogItem {
    @Id
    @GeneratedValue
    @UuidGenerator
    UUID id;

    @Column(nullable = false, unique = true, length = 50)
    String code;

    @Column(nullable = false, length = 100)
    String name;

    @Column(length = 500)
    String description;

    @Column(name = "icon_name", length = 100)
    String iconName;

    @Column(name = "icon_family", length = 50)
    String iconFamily;

    @Column(name = "display_order")
    Integer displayOrder;

    @Column(length = 7)
    String color;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    Boolean isActive = true;
}
