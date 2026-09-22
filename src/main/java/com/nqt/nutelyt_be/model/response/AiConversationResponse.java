package com.nqt.nutelyt_be.model.response;
import java.time.Instant;
import java.util.UUID;
public record AiConversationResponse(UUID id, String title, Instant createdAt) {}

