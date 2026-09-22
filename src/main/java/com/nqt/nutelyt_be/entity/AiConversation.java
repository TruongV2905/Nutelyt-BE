package com.nqt.nutelyt_be.entity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;
@Entity
@Table(name = "ai_conversations")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AiConversation {
    @Id @GeneratedValue @UuidGenerator
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @Column(length = 150) private String title;
    @Enumerated(EnumType.STRING) @Column(length = 30)
    private com.nqt.nutelyt_be.constant.EatingContext eatingContext;
    private UUID lastAnalysisId;
    private UUID lastSuggestedRecipeId;
    @Column(columnDefinition = "LONGTEXT")
    private String pendingCardSnapshot;
    private UUID activeTurnId;
    @CreationTimestamp @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
