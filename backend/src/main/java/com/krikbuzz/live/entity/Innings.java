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
@Table(name = "innings")
public class Innings {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_cycle_id", nullable = false)
    private MatchCycle matchCycle;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batting_team_id", nullable = false)
    private Team battingTeam;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bowling_team_id", nullable = false)
    private Team bowlingTeam;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Column(name = "wickets", nullable = false)
    private int wickets;

    @Column(name = "legal_balls", nullable = false)
    private int legalBalls;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "striker_id")
    private Player striker;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "non_striker_id")
    private Player nonStriker;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_bowler_id")
    private Player currentBowler;

    @Column(name = "target_runs")
    private Integer targetRuns;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private InningsStatus status;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "next_batter_index", nullable = false)
    private int nextBatterIndex = 2;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "previous_bowler_id")
    private Player previousBowler;

    @Column(name = "current_over_deliveries", nullable = false)
    private int currentOverDeliveries = 0;

    protected Innings() {
    }

    public Innings(
            UUID id,
            MatchCycle matchCycle,
            int inningsNumber,
            Team battingTeam,
            Team bowlingTeam,
            InningsStatus status
    ) {
        this.id = id;
        this.matchCycle = matchCycle;
        this.inningsNumber = inningsNumber;
        this.battingTeam = battingTeam;
        this.bowlingTeam = bowlingTeam;
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
    }

    /**
     * Derives cricket overs notation (e.g. "3.4") strictly from integer legal balls.
     */
    public String getOversDisplay() {
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    /**
     * Derives run rate per over from total runs and legal balls.
     */
    public double getRunRate() {
        if (legalBalls == 0) {
            return 0.0;
        }
        return (totalRuns * 6.0) / legalBalls;
    }

    public UUID getId() {
        return id;
    }

    public MatchCycle getMatchCycle() {
        return matchCycle;
    }

    public int getInningsNumber() {
        return inningsNumber;
    }

    public Team getBattingTeam() {
        return battingTeam;
    }

    public Team getBowlingTeam() {
        return bowlingTeam;
    }

    public int getTotalRuns() {
        return totalRuns;
    }

    public int getWickets() {
        return wickets;
    }

    public int getLegalBalls() {
        return legalBalls;
    }

    public Player getStriker() {
        return striker;
    }

    public Player getNonStriker() {
        return nonStriker;
    }

    public Player getCurrentBowler() {
        return currentBowler;
    }

    public Integer getTargetRuns() {
        return targetRuns;
    }

    public InningsStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public int getNextBatterIndex() {
        return nextBatterIndex;
    }

    public Player getPreviousBowler() {
        return previousBowler;
    }

    public int getCurrentOverDeliveries() {
        return currentOverDeliveries;
    }

    public void initializeOpeners(Player striker, Player nonStriker, Player bowler, Integer targetRuns, Instant startedAt) {
        this.striker = striker;
        this.nonStriker = nonStriker;
        this.currentBowler = bowler;
        this.targetRuns = targetRuns;
        this.nextBatterIndex = 2;
        this.currentOverDeliveries = 0;
        this.startedAt = startedAt;
        this.status = InningsStatus.IN_PROGRESS;
    }

    public void applyDeliveryState(
            int totalRunsAfter,
            int wicketsAfter,
            int legalBallsAfter,
            Player striker,
            Player nonStriker,
            Player currentBowler,
            Player previousBowler,
            int nextBatterIndex,
            int currentOverDeliveries
    ) {
        this.totalRuns = totalRunsAfter;
        this.wickets = wicketsAfter;
        this.legalBalls = legalBallsAfter;
        this.striker = striker;
        this.nonStriker = nonStriker;
        this.currentBowler = currentBowler;
        this.previousBowler = previousBowler;
        this.nextBatterIndex = nextBatterIndex;
        this.currentOverDeliveries = currentOverDeliveries;
    }

    public void complete(Instant completedAt) {
        this.status = InningsStatus.COMPLETED;
        this.completedAt = completedAt;
    }
}
