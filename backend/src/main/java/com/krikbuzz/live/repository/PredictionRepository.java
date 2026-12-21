package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Prediction;
import com.krikbuzz.live.entity.PredictionStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PredictionRepository extends JpaRepository<Prediction, UUID> {
    Optional<Prediction> findByUserIdAndInningsIdAndOverNumber(UUID userId, UUID inningsId, int overNumber);
    List<Prediction> findByInningsIdAndOverNumberAndStatus(UUID inningsId, int overNumber, PredictionStatus status, Pageable pageable);
}
