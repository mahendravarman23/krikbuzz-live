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
@Table(name = "match_cycles")
public class MatchCycle {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(name = "cycle_number", nullable = false)
    private int cycleNumber;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private MatchCycleStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "winner_team_id")
    private Team winnerTeam;

    @Column(name = "result_summary", length = 200)
    private String resultSummary;

    protected MatchCycle() {
    }

    public MatchCycle(UUID id, Match match, int cycleNumber, MatchCycleStatus status) {
        this.id = id;
        this.match = match;
        this.cycleNumber = cycleNumber;
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.startedAt == null) {
            this.startedAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public Match getMatch() {
        return match;
    }

    public int getCycleNumber() {
        return cycleNumber;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public MatchCycleStatus getStatus() {
        return status;
    }

    public Team getWinnerTeam() {
        return winnerTeam;
    }

    public String getResultSummary() {
        return resultSummary;
    }

    public void complete(Team winnerTeam, String resultSummary, Instant completedAt) {
        this.winnerTeam = winnerTeam;
        this.resultSummary = resultSummary;
        this.status = MatchCycleStatus.COMPLETED;
        this.completedAt = completedAt;
    }
}
