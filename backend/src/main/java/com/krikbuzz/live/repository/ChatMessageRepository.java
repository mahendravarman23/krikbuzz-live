package com.krikbuzz.live.repository;

import com.krikbuzz.live.entity.ChatMessage;
import com.krikbuzz.live.entity.ModerationStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {
    List<ChatMessage> findByMatchIdAndModerationStatusOrderByCreatedAtDesc(
            String matchId,
            ModerationStatus moderationStatus,
            Pageable pageable
    );

    @Query("""
            SELECT c FROM ChatMessage c
            JOIN FETCH c.user
            WHERE c.match.id = :matchId
              AND c.moderationStatus = com.krikbuzz.live.entity.ModerationStatus.APPROVED
            ORDER BY c.createdAt DESC, c.id DESC
            """)
    List<ChatMessage> findRecentApprovedByMatchId(@Param("matchId") String matchId, Pageable pageable);
}
