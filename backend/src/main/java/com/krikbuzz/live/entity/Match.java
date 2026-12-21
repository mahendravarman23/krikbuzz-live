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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "matches")
public class Match {

    @Id
    @Column(name = "id", nullable = false, updatable = false, length = 64)
    private String id;

    @Column(name = "title", nullable = false, length = 160)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_a_id", nullable = false)
    private Team teamA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_b_id", nullable = false)
    private Team teamB;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private MatchStatus status;

    @Column(name = "current_cycle", nullable = false)
    private int currentCycle;

    @Column(name = "last_seq", nullable = false)
    private long lastSeq;

    @Column(name = "overs_per_innings", nullable = false)
    private int oversPerInnings;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Match() {
    }

    public Match(
            String id,
            String title,
            Team teamA,
            Team teamB,
            MatchStatus status,
            int currentCycle,
            long lastSeq,
            int oversPerInnings
    ) {
        this.id = id;
        this.title = title;
        this.teamA = teamA;
        this.teamB = teamB;
        this.status = status;
        this.currentCycle = currentCycle;
        this.lastSeq = lastSeq;
        this.oversPerInnings = oversPerInnings;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public Team getTeamA() {
        return teamA;
    }

    public Team getTeamB() {
        return teamB;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public int getCurrentCycle() {
        return currentCycle;
    }

    public long getLastSeq() {
        return lastSeq;
    }

    public int getOversPerInnings() {
        return oversPerInnings;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long allocateNextSeq() {
        this.lastSeq += 1;
        return this.lastSeq;
    }

    public void advanceCycle(int nextCycle) {
        this.currentCycle = nextCycle;
        this.status = MatchStatus.LIVE;
    }
}
