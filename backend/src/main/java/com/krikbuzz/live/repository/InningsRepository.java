package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Innings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface InningsRepository extends JpaRepository<Innings, UUID> {
    Optional<Innings> findByMatchCycleIdAndInningsNumber(UUID matchCycleId, int inningsNumber);
}
