package com.nqt.nutelyt_be.model.response;
import java.time.Instant;
import java.util.UUID;
public record AiMessageResponse(UUID id, String role, String content, AiResult ai, Instant createdAt) {}

