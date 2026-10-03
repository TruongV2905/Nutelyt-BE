package com.nqt.nutelyt_be.model.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EatingOutRecognitionResponse(UUID draftId, String dishName,
        List<Item> items, Instant expiresAt) {

    public record Item(String position, List<Candidate> candidates) {
    }

    public record Candidate(long classId, String name, BigDecimal probability) {
    }
}
