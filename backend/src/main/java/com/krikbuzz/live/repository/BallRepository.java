package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.CommentaryStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface BallRepository extends JpaRepository<Ball, UUID> {
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, long sinceSeq, Pageable pageable);
    List<Ball> findByInningsIdAndOverNumberOrderBySeqAsc(UUID inningsId, int overNumber, Pageable pageable);

    @Query("""
            SELECT b FROM Ball b
            JOIN FETCH b.match
            JOIN FETCH b.matchCycle
            JOIN FETCH b.innings
            JOIN FETCH b.batter
            JOIN FETCH b.bowler
            WHERE b.match.id = :matchId AND b.seq > :sinceSeq AND b.seq <= :maxSeq
            ORDER BY b.seq ASC
            """)
    List<Ball> findReplayBallsRange(
            @Param("matchId") String matchId,
            @Param("sinceSeq") long sinceSeq,
            @Param("maxSeq") long maxSeq,
            Pageable pageable
    );

    @Query("""
            SELECT b FROM Ball b
            JOIN FETCH b.match
            JOIN FETCH b.matchCycle
            JOIN FETCH b.innings
            JOIN FETCH b.batter
            JOIN FETCH b.bowler
            WHERE b.match.id = :matchId AND b.seq > :sinceSeq
            ORDER BY b.seq ASC
            """)
    List<Ball> findReplayBalls(@Param("matchId") String matchId, @Param("sinceSeq") long sinceSeq);

    @Query("""
            SELECT b FROM Ball b
            JOIN FETCH b.batter
            JOIN FETCH b.bowler
            LEFT JOIN FETCH b.dismissedPlayer
            WHERE b.innings.id = :inningsId
            ORDER BY b.seq ASC
            """)
    List<Ball> findByInningsIdWithPlayersOrderBySeqAsc(@Param("inningsId") UUID inningsId);

    @Query("""
            SELECT b.id FROM Ball b
            WHERE b.commentaryStatus = com.krikbuzz.live.entity.CommentaryStatus.PENDING
              AND (b.commentaryClaimedAt IS NULL OR b.commentaryClaimedAt < :leaseCutoff)
            ORDER BY b.seq DESC
            """)
    List<UUID> findPendingIdsForClaim(@Param("leaseCutoff") Instant leaseCutoff, Pageable pageable);

    @Modifying
    @Query("""
            UPDATE Ball b
            SET b.commentaryClaimedAt = :claimedAt
            WHERE b.id IN :ids
              AND b.commentaryStatus = com.krikbuzz.live.entity.CommentaryStatus.PENDING
              AND (b.commentaryClaimedAt IS NULL OR b.commentaryClaimedAt < :leaseCutoff)
            """)
    int claimPendingBalls(
            @Param("ids") List<UUID> ids,
            @Param("claimedAt") Instant claimedAt,
            @Param("leaseCutoff") Instant leaseCutoff
    );

    @Query("""
            SELECT b FROM Ball b
            JOIN FETCH b.match
            JOIN FETCH b.matchCycle
            JOIN FETCH b.innings
            JOIN FETCH b.batter
            JOIN FETCH b.bowler
            LEFT JOIN FETCH b.dismissedPlayer
            WHERE b.id IN :ids
              AND b.commentaryStatus = com.krikbuzz.live.entity.CommentaryStatus.PENDING
            ORDER BY b.seq ASC
            """)
    List<Ball> findBallsForCommentaryByIds(@Param("ids") List<UUID> ids);

    @Modifying
    @Query("""
            UPDATE Ball b
            SET b.commentary = :commentary,
                b.commentaryStatus = com.krikbuzz.live.entity.CommentaryStatus.READY,
                b.commentaryUpdatedAt = :updatedAt,
                b.commentaryClaimedAt = NULL
            WHERE b.id = :id
              AND b.commentaryStatus = com.krikbuzz.live.entity.CommentaryStatus.PENDING
            """)
    int markCommentaryReady(
            @Param("id") UUID id,
            @Param("commentary") String commentary,
            @Param("updatedAt") Instant updatedAt
    );

    @Modifying
    @Query("""
            UPDATE Ball b
            SET b.commentaryAttempts = b.commentaryAttempts + 1,
                b.commentaryStatus = CASE
                    WHEN b.commentaryAttempts + 1 >= :maxAttempts THEN com.krikbuzz.live.entity.CommentaryStatus.FAILED
                    ELSE com.krikbuzz.live.entity.CommentaryStatus.PENDING
                END,
                b.commentaryUpdatedAt = :updatedAt,
                b.commentaryClaimedAt = NULL
            WHERE b.id = :id
              AND b.commentaryStatus = com.krikbuzz.live.entity.CommentaryStatus.PENDING
            """)
    int recordCommentaryFailure(
            @Param("id") UUID id,
            @Param("maxAttempts") int maxAttempts,
            @Param("updatedAt") Instant updatedAt
    );

    long countByCommentaryStatus(CommentaryStatus status);
}
