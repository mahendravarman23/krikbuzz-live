package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, String> {
    List<Match> findByStatusOrderByCreatedAtDesc(MatchStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Match m WHERE m.id = :id")
    Optional<Match> findByIdForUpdate(@Param("id") String id);

    @Query("SELECT m FROM Match m JOIN FETCH m.teamA JOIN FETCH m.teamB ORDER BY m.createdAt DESC")
    List<Match> findAllWithTeams(Pageable pageable);

    @Query("SELECT m FROM Match m JOIN FETCH m.teamA JOIN FETCH m.teamB WHERE m.id = :id")
    Optional<Match> findByIdWithTeams(@Param("id") String id);
}
