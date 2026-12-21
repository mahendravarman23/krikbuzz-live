package com.krikbuzz.live.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "leaderboard")
public class Leaderboard {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(name = "total_points", nullable = false)
    private int totalPoints;

    @Column(name = "predictions_count", nullable = false)
    private int predictionsCount;

    @Column(name = "correct_predictions", nullable = false)
    private int correctPredictions;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Leaderboard() {
    }

    public Leaderboard(UUID id, User user, Match match) {
        this.id = id;
        this.user = user;
        this.match = match;
        this.totalPoints = 0;
        this.predictionsCount = 0;
        this.correctPredictions = 0;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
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

    public int getTotalPoints() {
        return totalPoints;
    }

    public int getPredictionsCount() {
        return predictionsCount;
    }

    public int getCorrectPredictions() {
        return correctPredictions;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void recordScoredPrediction(int points) {
        this.totalPoints += points;
        this.predictionsCount += 1;
        if (points == 10) {
            this.correctPredictions += 1;
        }
    }
}
