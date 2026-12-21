package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Prediction;
import com.krikbuzz.live.entity.PredictionStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PredictionRepository extends JpaRepository<Prediction, UUID> {
    Optional<Prediction> findByUserIdAndInningsIdAndOverNumber(UUID userId, UUID inningsId, int overNumber);

    List<Prediction> findByInningsIdAndOverNumberAndStatus(
            UUID inningsId,
            int overNumber,
            PredictionStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT p FROM Prediction p
            JOIN FETCH p.user
            WHERE p.innings.id = :inningsId AND p.overNumber = :overNumber AND p.status = :status
            """)
    List<Prediction> findWithUserByInningsIdAndOverNumberAndStatus(
            @Param("inningsId") UUID inningsId,
            @Param("overNumber") int overNumber,
            @Param("status") PredictionStatus status
    );

    @Query("""
            SELECT p FROM Prediction p
            JOIN FETCH p.matchCycle
            JOIN FETCH p.innings
            WHERE p.match.id = :matchId AND p.user.id = :userId
            ORDER BY p.createdAt DESC
            """)
    List<Prediction> findRecentByMatchAndUser(
            @Param("matchId") String matchId,
            @Param("userId") UUID userId,
            Pageable pageable
    );

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Prediction p
            SET p.status = com.krikbuzz.live.entity.PredictionStatus.LOCKED,
                p.lockedAt = :lockedAt
            WHERE p.innings.id = :inningsId
              AND p.overNumber = :overNumber
              AND p.status = com.krikbuzz.live.entity.PredictionStatus.PENDING
            """)
    int lockPendingForOver(
            @Param("inningsId") UUID inningsId,
            @Param("overNumber") int overNumber,
            @Param("lockedAt") Instant lockedAt
    );

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Prediction p
            SET p.status = com.krikbuzz.live.entity.PredictionStatus.VOID
            WHERE p.innings.id = :inningsId
              AND p.status IN (
                  com.krikbuzz.live.entity.PredictionStatus.PENDING,
                  com.krikbuzz.live.entity.PredictionStatus.LOCKED
              )
            """)
    int voidUnscoredForInnings(@Param("inningsId") UUID inningsId);
}
