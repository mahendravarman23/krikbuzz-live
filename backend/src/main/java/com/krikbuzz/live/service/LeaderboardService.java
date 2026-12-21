package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.LeaderboardEntryResponse;
import com.krikbuzz.live.dto.LeaderboardResponse;
import com.krikbuzz.live.entity.Leaderboard;
import com.krikbuzz.live.exception.ResourceNotFoundException;
import com.krikbuzz.live.repository.LeaderboardRepository;
import com.krikbuzz.live.repository.MatchRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Public bounded leaderboard query service.
 */
@Service
public class LeaderboardService {

    public static final int DEFAULT_TOP_LIMIT = 25;

    private final MatchRepository matchRepository;
    private final LeaderboardRepository leaderboardRepository;

    public LeaderboardService(
            MatchRepository matchRepository,
            LeaderboardRepository leaderboardRepository
    ) {
        this.matchRepository = matchRepository;
        this.leaderboardRepository = leaderboardRepository;
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getLeaderboard(String matchId, UUID currentUserId) {
        if (!matchRepository.existsById(matchId)) {
            throw new ResourceNotFoundException("Match not found: " + matchId);
        }

        List<Leaderboard> topEntries = leaderboardRepository.findRankedByMatchId(
                matchId,
                PageRequest.of(0, DEFAULT_TOP_LIMIT)
        );

        List<LeaderboardEntryResponse> ranked = new ArrayList<>(topEntries.size());
        LeaderboardEntryResponse currentUserEntry = null;

        for (int i = 0; i < topEntries.size(); i++) {
            Leaderboard l = topEntries.get(i);
            LeaderboardEntryResponse entry = new LeaderboardEntryResponse(
                    i + 1,
                    l.getUser().getId(),
                    l.getUser().getName(),
                    l.getTotalPoints(),
                    l.getPredictionsCount(),
                    l.getCorrectPredictions()
            );
            ranked.add(entry);
            if (currentUserId != null && l.getUser().getId().equals(currentUserId)) {
                currentUserEntry = entry;
            }
        }

        if (currentUserId != null && currentUserEntry == null) {
            currentUserEntry = leaderboardRepository.findByMatchIdAndUserId(matchId, currentUserId)
                    .map(l -> new LeaderboardEntryResponse(
                            0,
                            l.getUser().getId(),
                            l.getUser().getName(),
                            l.getTotalPoints(),
                            l.getPredictionsCount(),
                            l.getCorrectPredictions()
                    ))
                    .orElse(null);
        }

        return new LeaderboardResponse(matchId, DEFAULT_TOP_LIMIT, ranked, currentUserEntry);
    }
}
