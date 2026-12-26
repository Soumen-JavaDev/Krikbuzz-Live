package com.krikbuzz.live.prediction;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "predictions")
public class Prediction {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private int cycle;

    @Column(nullable = false)
    private int innings;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PredictionBucket bucket;

    @Column(nullable = false)
    private int points;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PredictionStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Prediction() {
    }

    public Prediction(String matchId, UUID userId, int innings, int overNumber, PredictionBucket bucket) {
        this(matchId, userId, 1, innings, overNumber, bucket);
    }

    public Prediction(String matchId, UUID userId, int cycle, int innings, int overNumber, PredictionBucket bucket) {
        this.matchId = matchId;
        this.userId = userId;
        this.cycle = Math.max(1, cycle);
        this.innings = innings;
        this.overNumber = overNumber;
        this.bucket = bucket;
        this.points = 0;
        this.status = PredictionStatus.PENDING;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getMatchId() { return matchId; }
    public UUID getUserId() { return userId; }
    public int getCycle() { return cycle; }
    public int getInnings() { return innings; }
    public int getOverNumber() { return overNumber; }
    public PredictionBucket getBucket() { return bucket; }
    public int getPoints() { return points; }
    public PredictionStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setPoints(int points) { this.points = points; }
    public void setStatus(PredictionStatus status) { this.status = status; }
}
