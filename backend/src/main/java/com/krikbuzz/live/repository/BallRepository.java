package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Ball;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BallRepository extends JpaRepository<Ball, UUID> {
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, long sinceSeq, Pageable pageable);
    List<Ball> findByInningsIdAndOverNumberOrderBySeqAsc(UUID inningsId, int overNumber, Pageable pageable);
}
