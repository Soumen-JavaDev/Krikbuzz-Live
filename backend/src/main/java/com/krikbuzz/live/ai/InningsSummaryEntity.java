package com.krikbuzz.live.ai;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "innings_summaries")
public class InningsSummaryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(nullable = false)
    private int cycle;

    @Column(nullable = false)
    private int innings;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Column(name = "total_wickets", nullable = false)
    private int totalWickets;

    @Column(name = "legal_balls", nullable = false)
    private int legalBalls;

    @Column(name = "highlight_1", nullable = false, length = 400)
    private String highlight1;

    @Column(name = "highlight_2", nullable = false, length = 400)
    private String highlight2;

    @Column(name = "highlight_3", nullable = false, length = 400)
    private String highlight3;

    @Column(nullable = false, length = 20)
    private String source;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected InningsSummaryEntity() {
    }

    public InningsSummaryEntity(
            String matchId,
            int cycle,
            int innings,
            int totalRuns,
            int totalWickets,
            int legalBalls,
            String highlight1,
            String highlight2,
            String highlight3,
            String source
    ) {
        this.matchId = matchId;
        this.cycle = cycle;
        this.innings = innings;
        this.totalRuns = totalRuns;
        this.totalWickets = totalWickets;
        this.legalBalls = legalBalls;
        this.highlight1 = highlight1;
        this.highlight2 = highlight2;
        this.highlight3 = highlight3;
        this.source = source;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public UUID getId() { return id; }
    public String getMatchId() { return matchId; }
    public int getCycle() { return cycle; }
    public int getInnings() { return innings; }
    public int getTotalRuns() { return totalRuns; }
    public int getTotalWickets() { return totalWickets; }
    public int getLegalBalls() { return legalBalls; }
    public String getHighlight1() { return highlight1; }
    public String getHighlight2() { return highlight2; }
    public String getHighlight3() { return highlight3; }
    public String getSource() { return source; }
    public Instant getCreatedAt() { return createdAt; }
}
