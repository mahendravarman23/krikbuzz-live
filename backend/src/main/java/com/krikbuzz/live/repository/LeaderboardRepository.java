package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Leaderboard;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeaderboardRepository extends JpaRepository<Leaderboard, UUID> {
    Optional<Leaderboard> findByMatchIdAndUserId(String matchId, UUID userId);

    List<Leaderboard> findByMatchIdOrderByTotalPointsDescCorrectPredictionsDescUpdatedAtAsc(
            String matchId,
            Pageable pageable
    );

    @Query("""
            SELECT l FROM Leaderboard l
            JOIN FETCH l.user
            WHERE l.match.id = :matchId
            ORDER BY l.totalPoints DESC, l.correctPredictions DESC, l.user.id ASC
            """)
    List<Leaderboard> findRankedByMatchId(@Param("matchId") String matchId, Pageable pageable);
}
