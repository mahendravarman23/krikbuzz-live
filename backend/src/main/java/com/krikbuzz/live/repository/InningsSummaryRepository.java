package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.InningsSummary;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InningsSummaryRepository extends JpaRepository<InningsSummary, UUID> {
    Optional<InningsSummary> findByInningsId(UUID inningsId);

    List<InningsSummary> findByMatchIdOrderByCycleNumberDescInningsNumberDesc(String matchId, Pageable pageable);
}
