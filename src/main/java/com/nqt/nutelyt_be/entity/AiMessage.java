package com.nqt.nutelyt_be.entity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;
@Entity
@Table(name = "ai_messages")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AiMessage {
    @Id @GeneratedValue @UuidGenerator
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private AiConversation conversation;
    @Column(nullable = false, length = 20) private String role;
    @Column(nullable = false, columnDefinition = "TEXT") private String content;
    @Column(columnDefinition = "LONGTEXT") private String aiSnapshot;
    @CreationTimestamp @Column(nullable = false, updatable = false)
    private Instant createdAt;
}

