package com.krikbuzz.live.ball;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "balls",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_balls_match_seq", columnNames = {"match_id", "seq"})
        }
)
public class Ball {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false)
    private int cycle;

    @Column(nullable = false)
    private int innings;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "ball_number", nullable = false)
    private int ballNumber;

    @Column(nullable = false)
    private int runs;

    @Column(nullable = false)
    private int extras;

    @Enumerated(EnumType.STRING)
    @Column(name = "extra_type", nullable = false, length = 20)
    private ExtraType extraType;

    @Column(nullable = false)
    private boolean wicket;

    @Enumerated(EnumType.STRING)
    @Column(name = "dismissal_type", length = 20)
    private DismissalType dismissalType;

    @Column(name = "batter_name", length = 80)
    private String batterName;

    @Column(name = "bowler_name", length = 80)
    private String bowlerName;

    @Column(length = 500)
    private String commentary;

    @Column(name = "commentary_source", length = 20)
    private String commentarySource;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Ball() {
    }

    public Ball(
            String matchId,
            int seq,
            int innings,
            int overNumber,
            int ballNumber,
            int runs,
            int extras,
            ExtraType extraType,
            boolean wicket,
            DismissalType dismissalType
    ) {
        this(matchId, seq, 1, innings, overNumber, ballNumber, runs, extras, extraType, wicket, dismissalType, null, null);
    }

    public Ball(
            String matchId,
            int seq,
            int cycle,
            int innings,
            int overNumber,
            int ballNumber,
            int runs,
            int extras,
            ExtraType extraType,
            boolean wicket,
            DismissalType dismissalType,
            String batterName,
            String bowlerName
    ) {
        this.matchId = matchId;
        this.seq = seq;
        this.cycle = Math.max(1, cycle);
        this.innings = innings;
        this.overNumber = overNumber;
        this.ballNumber = ballNumber;
        this.runs = runs;
        this.extras = extras;
        this.extraType = extraType == null ? ExtraType.NONE : extraType;
        this.wicket = wicket;
        this.dismissalType = dismissalType;
        this.batterName = batterName;
        this.bowlerName = bowlerName;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public String getMatchId() {
        return matchId;
    }

    public int getSeq() {
        return seq;
    }

    public int getInnings() {
        return innings;
    }

    public int getOverNumber() {
        return overNumber;
    }

    public int getBallNumber() {
        return ballNumber;
    }

    public int getRuns() {
        return runs;
    }

    public int getExtras() {
        return extras;
    }

    public ExtraType getExtraType() {
        return extraType;
    }

    public boolean isWicket() {
        return wicket;
    }

    public DismissalType getDismissalType() {
        return dismissalType;
    }

    public int getCycle() {
        return cycle;
    }

    public String getBatterName() {
        return batterName;
    }

    public String getBowlerName() {
        return bowlerName;
    }

    public String getCommentary() {
        return commentary;
    }

    public void setCommentary(String commentary) {
        this.commentary = commentary;
    }

    public String getCommentarySource() {
        return commentarySource;
    }

    public void setCommentarySource(String commentarySource) {
        this.commentarySource = commentarySource;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isLegalBall() {
        return extraType != ExtraType.WIDE && extraType != ExtraType.NO_BALL;
    }
}
