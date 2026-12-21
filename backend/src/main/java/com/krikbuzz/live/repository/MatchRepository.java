package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MatchRepository extends JpaRepository<Match, String> {
    List<Match> findByStatusOrderByCreatedAtDesc(MatchStatus status, Pageable pageable);
}
