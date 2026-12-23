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
import java.util.UUID;

@Entity
@Table(name = "innings_summaries")
public class InningsSummary {

    public enum SummarySource {
        AI,
        FALLBACK
    }

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false, updatable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_cycle_id", nullable = false, updatable = false)
    private MatchCycle matchCycle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "innings_id", nullable = false, updatable = false)
    private Innings innings;

    @Column(name = "cycle_number", nullable = false, updatable = false)
    private int cycleNumber;

    @Column(name = "innings_number", nullable = false, updatable = false)
    private int inningsNumber;

    @Column(name = "batting_team_short", nullable = false, length = 16)
    private String battingTeamShort;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Column(name = "wickets", nullable = false)
    private int wickets;

    @Column(name = "overs_display", nullable = false, length = 16)
    private String oversDisplay;

    @Column(name = "highlights_json", nullable = false, columnDefinition = "TEXT")
    private String highlightsJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private SummarySource source;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CommentaryStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InningsSummary() {
    }

    public InningsSummary(
            UUID id,
            Match match,
            MatchCycle matchCycle,
            Innings innings,
            int cycleNumber,
            int inningsNumber,
            String battingTeamShort,
            int totalRuns,
            int wickets,
            String oversDisplay,
            String highlightsJson,
            SummarySource source,
            CommentaryStatus status
    ) {
        this.id = id;
        this.match = match;
        this.matchCycle = matchCycle;
        this.innings = innings;
        this.cycleNumber = cycleNumber;
        this.inningsNumber = inningsNumber;
        this.battingTeamShort = battingTeamShort;
        this.totalRuns = totalRuns;
        this.wickets = wickets;
        this.oversDisplay = oversDisplay;
        this.highlightsJson = highlightsJson;
        this.source = source;
        this.status = status;
        this.attempts = 1;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public int getCycleNumber() { return cycleNumber; }
    public int getInningsNumber() { return inningsNumber; }
    public String getBattingTeamShort() { return battingTeamShort; }
    public int getTotalRuns() { return totalRuns; }
    public int getWickets() { return wickets; }
    public String getOversDisplay() { return oversDisplay; }
    public String getHighlightsJson() { return highlightsJson; }
    public SummarySource getSource() { return source; }
    public CommentaryStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
