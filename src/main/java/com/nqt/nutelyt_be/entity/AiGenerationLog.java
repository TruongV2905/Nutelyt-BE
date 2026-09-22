package com.nqt.nutelyt_be.entity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;
@Entity
@Table(name = "ai_generation_logs")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AiGenerationLog {
    @Id @GeneratedValue @UuidGenerator
    private UUID id;
    private UUID userId;
    private UUID requestId;
    @Column(length = 50) private String feature;
    @Column(length = 50) private String provider;
    @Column(length = 100) private String model;
    @Column(length = 100) private String promptVersion;
    @Column(length = 30) private String status;
    private long latencyMs;
    private Integer tokenCount;
    @Column(length = 50) private String failureCode;
    @CreationTimestamp @Column(nullable = false, updatable = false)
    private Instant createdAt;
}

