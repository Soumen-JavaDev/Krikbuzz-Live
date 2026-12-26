package com.krikbuzz.live.match;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "matches")
public class Match {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 180)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MatchStatus status;

    @Column(nullable = false)
    private int cycle;

    @Column(name = "current_innings", nullable = false)
    private int currentInnings;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Column(name = "total_wickets", nullable = false)
    private int totalWickets;

    @Column(name = "legal_balls", nullable = false)
    private int legalBalls;

    @Column(name = "first_innings_runs")
    private Integer firstInningsRuns;

    @Column(name = "first_innings_wickets")
    private Integer firstInningsWickets;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Match() {
    }

    public Match(String id, String name, MatchStatus status) {
        this.id = id;
        this.name = name;
        this.status = status;
        this.cycle = 1;
        this.currentInnings = 1;
        this.totalRuns = 0;
        this.totalWickets = 0;
        this.legalBalls = 0;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public void setStatus(MatchStatus status) {
        this.status = status;
    }

    public int getCycle() {
        return cycle;
    }

    public void setCycle(int cycle) {
        this.cycle = cycle;
    }

    public int getCurrentInnings() {
        return currentInnings;
    }

    public void setCurrentInnings(int currentInnings) {
        this.currentInnings = currentInnings;
    }

    public Integer getFirstInningsRuns() {
        return firstInningsRuns;
    }

    public void setFirstInningsRuns(Integer firstInningsRuns) {
        this.firstInningsRuns = firstInningsRuns;
    }

    public Integer getFirstInningsWickets() {
        return firstInningsWickets;
    }

    public void setFirstInningsWickets(Integer firstInningsWickets) {
        this.firstInningsWickets = firstInningsWickets;
    }

    public int getTotalRuns() {
        return totalRuns;
    }

    public void setTotalRuns(int totalRuns) {
        this.totalRuns = totalRuns;
    }

    public int getTotalWickets() {
        return totalWickets;
    }

    public void setTotalWickets(int totalWickets) {
        this.totalWickets = totalWickets;
    }

    public int getLegalBalls() {
        return legalBalls;
    }

    public void setLegalBalls(int legalBalls) {
        this.legalBalls = legalBalls;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
