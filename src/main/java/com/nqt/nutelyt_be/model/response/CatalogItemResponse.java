package com.nqt.nutelyt_be.model.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@JsonInclude(JsonInclude.Include.NON_NULL)
public abstract class CatalogItemResponse {
    UUID id;
    String code;
    String name;
    String description;
    String iconName;
    String iconFamily;
    Integer displayOrder;
    String color;
    Boolean isActive;
}
