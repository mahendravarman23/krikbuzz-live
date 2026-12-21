package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.MatchCycle;
import com.krikbuzz.live.entity.MatchCycleStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MatchCycleRepository extends JpaRepository<MatchCycle, UUID> {
    Optional<MatchCycle> findByMatchIdAndCycleNumber(String matchId, int cycleNumber);
    Optional<MatchCycle> findFirstByMatchIdAndStatusOrderByCycleNumberDesc(String matchId, MatchCycleStatus status);
}
