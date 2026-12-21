package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Player;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PlayerRepository extends JpaRepository<Player, UUID> {
    List<Player> findByTeamIdOrderByNameAsc(UUID teamId, Pageable pageable);
    List<Player> findByTeamIdOrderByIdAsc(UUID teamId);
    long countByTeamId(UUID teamId);
}
