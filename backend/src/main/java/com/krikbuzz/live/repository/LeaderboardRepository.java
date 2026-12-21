package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Leaderboard;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeaderboardRepository extends JpaRepository<Leaderboard, UUID> {
    Optional<Leaderboard> findByMatchIdAndUserId(String matchId, UUID userId);
    List<Leaderboard> findByMatchIdOrderByTotalPointsDescCorrectPredictionsDescUpdatedAtAsc(String matchId, Pageable pageable);
}
