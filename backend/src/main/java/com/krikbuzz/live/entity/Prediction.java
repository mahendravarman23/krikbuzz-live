package com.krikbuzz.live.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "predictions")
public class Prediction {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_cycle_id", nullable = false)
    private MatchCycle matchCycle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "innings_id", nullable = false)
    private Innings innings;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "bucket", nullable = false, length = 10)
    private PredictionBucket bucket;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PredictionStatus status;

    @Column(name = "actual_runs")
    private Integer actualRuns;

    @Column(name = "awarded_points")
    private Integer awardedPoints;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "locked_at")
    private Instant lockedAt;

    @Column(name = "scored_at")
    private Instant scoredAt;

    protected Prediction() {
    }

    public Prediction(
            UUID id,
            User user,
            Match match,
            MatchCycle matchCycle,
            Innings innings,
            int overNumber,
            PredictionBucket bucket
    ) {
        this.id = id;
        this.user = user;
        this.match = match;
        this.matchCycle = matchCycle;
        this.innings = innings;
        this.overNumber = overNumber;
        this.bucket = bucket;
        this.status = PredictionStatus.PENDING;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.status == null) {
            this.status = PredictionStatus.PENDING;
        }
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Match getMatch() {
        return match;
    }

    public MatchCycle getMatchCycle() {
        return matchCycle;
    }

    public Innings getInnings() {
        return innings;
    }

    public int getOverNumber() {
        return overNumber;
    }

    public PredictionBucket getBucket() {
        return bucket;
    }

    public PredictionStatus getStatus() {
        return status;
    }

    public Integer getActualRuns() {
        return actualRuns;
    }

    public Integer getAwardedPoints() {
        return awardedPoints;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLockedAt() {
        return lockedAt;
    }

    public Instant getScoredAt() {
        return scoredAt;
    }

    public void markScored(int actualRuns, int awardedPoints, Instant scoredAt) {
        if (this.status != PredictionStatus.LOCKED) {
            throw new IllegalStateException("Only LOCKED predictions can be scored");
        }
        this.actualRuns = actualRuns;
        this.awardedPoints = awardedPoints;
        this.status = PredictionStatus.SCORED;
        this.scoredAt = scoredAt;
    }
}
