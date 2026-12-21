package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Ball;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
