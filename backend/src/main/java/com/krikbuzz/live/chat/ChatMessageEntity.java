package com.krikbuzz.live.chat;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "chat_messages")
public class ChatMessageEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 500)
    private String text;

    @Column(name = "moderation_status", nullable = false, length = 20)
    private String moderationStatus;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ChatMessageEntity() {
    }

    public ChatMessageEntity(String matchId, UUID userId, String text) {
        this.matchId = matchId;
        this.userId = userId;
        this.text = text;
        this.moderationStatus = "APPROVED";
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getMatchId() { return matchId; }
    public UUID getUserId() { return userId; }
    public String getText() { return text; }
    public String getModerationStatus() { return moderationStatus; }
    public Instant getCreatedAt() { return createdAt; }
}
