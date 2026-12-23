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
@Table(name = "balls")
public class Ball {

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

    @Column(name = "seq", nullable = false, updatable = false)
    private long seq;

    @Column(name = "over_number", nullable = false, updatable = false)
    private int overNumber;

    @Column(name = "delivery_number", nullable = false, updatable = false)
    private int deliveryNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batter_id", nullable = false, updatable = false)
    private Player batter;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "non_striker_id", nullable = false, updatable = false)
    private Player nonStriker;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bowler_id", nullable = false, updatable = false)
    private Player bowler;

    @Column(name = "batter_runs", nullable = false, updatable = false)
    private int batterRuns;

    @Column(name = "extra_runs", nullable = false, updatable = false)
    private int extraRuns;

    @Enumerated(EnumType.STRING)
    @Column(name = "extra_type", nullable = false, updatable = false, length = 20)
    private ExtraType extraType;

    @Column(name = "total_runs", nullable = false, updatable = false)
    private int totalRuns;

    @Column(name = "is_legal", nullable = false, updatable = false)
    private boolean legal;

    @Column(name = "is_wicket", nullable = false, updatable = false)
    private boolean wicket;

    @Enumerated(EnumType.STRING)
    @Column(name = "wicket_type", updatable = false, length = 30)
    private WicketType wicketType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dismissed_player_id", updatable = false)
    private Player dismissedPlayer;

    @Column(name = "score_after", nullable = false, updatable = false)
    private int scoreAfter;

    @Column(name = "wickets_after", nullable = false, updatable = false)
    private int wicketsAfter;

    @Column(name = "legal_balls_after", nullable = false, updatable = false)
    private int legalBallsAfter;

    @Column(name = "commentary", columnDefinition = "TEXT")
    private String commentary;

    @Enumerated(EnumType.STRING)
    @Column(name = "commentary_status", nullable = false, length = 20)
    private CommentaryStatus commentaryStatus;

    @Column(name = "commentary_attempts", nullable = false)
    private int commentaryAttempts;

    @Column(name = "commentary_claimed_at")
    private Instant commentaryClaimedAt;

    @Column(name = "commentary_updated_at")
    private Instant commentaryUpdatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Ball() {
    }

    public Ball(
            UUID id,
            Match match,
            MatchCycle matchCycle,
            Innings innings,
            long seq,
            int overNumber,
            int deliveryNumber,
            Player batter,
            Player nonStriker,
            Player bowler,
            int batterRuns,
            int extraRuns,
            ExtraType extraType,
            int totalRuns,
            boolean legal,
            boolean wicket,
            WicketType wicketType,
            Player dismissedPlayer,
            int scoreAfter,
            int wicketsAfter,
            int legalBallsAfter,
            CommentaryStatus commentaryStatus
    ) {
        this.id = id;
        this.match = match;
        this.matchCycle = matchCycle;
        this.innings = innings;
        this.seq = seq;
        this.overNumber = overNumber;
        this.deliveryNumber = deliveryNumber;
        this.batter = batter;
        this.nonStriker = nonStriker;
        this.bowler = bowler;
        this.batterRuns = batterRuns;
        this.extraRuns = extraRuns;
        this.extraType = extraType;
        this.totalRuns = totalRuns;
        this.legal = legal;
        this.wicket = wicket;
        this.wicketType = wicketType;
        this.dismissedPlayer = dismissedPlayer;
        this.scoreAfter = scoreAfter;
        this.wicketsAfter = wicketsAfter;
        this.legalBallsAfter = legalBallsAfter;
        this.commentaryStatus = commentaryStatus;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.commentaryStatus == null) {
            this.commentaryStatus = CommentaryStatus.PENDING;
        }
    }

    /**
     * Approved asynchronous commentary update. Delivery outcome fields remain immutable.
     */
    public void updateCommentary(String commentary, CommentaryStatus status) {
        this.commentary = commentary;
        this.commentaryStatus = status;
        this.commentaryUpdatedAt = Instant.now();
        this.commentaryClaimedAt = null;
    }

    public int getCommentaryAttempts() {
        return commentaryAttempts;
    }

    public Instant getCommentaryClaimedAt() {
        return commentaryClaimedAt;
    }

    public Instant getCommentaryUpdatedAt() {
        return commentaryUpdatedAt;
    }

    public UUID getId() {
        return id;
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

    public long getSeq() {
        return seq;
    }

    public int getOverNumber() {
        return overNumber;
    }

    public int getDeliveryNumber() {
        return deliveryNumber;
    }

    public Player getBatter() {
        return batter;
    }

    public Player getNonStriker() {
        return nonStriker;
    }

    public Player getBowler() {
        return bowler;
    }

    public int getBatterRuns() {
        return batterRuns;
    }

    public int getExtraRuns() {
        return extraRuns;
    }

    public ExtraType getExtraType() {
        return extraType;
    }

    public int getTotalRuns() {
        return totalRuns;
    }

    public boolean isLegal() {
        return legal;
    }

    public boolean isWicket() {
        return wicket;
    }

    public WicketType getWicketType() {
        return wicketType;
    }

    public Player getDismissedPlayer() {
        return dismissedPlayer;
    }

    public int getScoreAfter() {
        return scoreAfter;
    }

    public int getWicketsAfter() {
        return wicketsAfter;
    }

    public int getLegalBallsAfter() {
        return legalBallsAfter;
    }

    public String getCommentary() {
        return commentary;
    }

    public CommentaryStatus getCommentaryStatus() {
        return commentaryStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
