package com.nqt.nutelyt_be.model.response;

import java.util.UUID;

public record NutrientResponse(UUID id, String code, String name, String unit, String description) {}
