package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Innings;
import com.krikbuzz.live.entity.InningsStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InningsRepository extends JpaRepository<Innings, UUID> {
    Optional<Innings> findByMatchCycleIdAndInningsNumber(UUID matchCycleId, int inningsNumber);

    Optional<Innings> findFirstByMatchCycleIdAndStatusOrderByInningsNumberAsc(
            UUID matchCycleId,
            InningsStatus status
    );

    @Query("""
            SELECT i FROM Innings i
            JOIN FETCH i.battingTeam
            JOIN FETCH i.bowlingTeam
            LEFT JOIN FETCH i.striker
            LEFT JOIN FETCH i.nonStriker
            LEFT JOIN FETCH i.currentBowler
            WHERE i.matchCycle.id = :cycleId
            ORDER BY i.inningsNumber ASC
            """)
    List<Innings> findByMatchCycleIdWithDetailsOrderByInningsNumberAsc(@Param("cycleId") UUID cycleId);
}
