import { useCallback, useEffect, useState } from 'react';
import { fetchLeaderboard } from '../services/leaderboardService';
import type { LeaderboardEntry } from '../types/leaderboard';

export interface UseLeaderboardResult {
  entries: LeaderboardEntry[];
  currentUserEntry: LeaderboardEntry | null;
  isLoading: boolean;
  error: string | null;
  refresh: () => Promise<void>;
}

export function useLeaderboard(matchId: string): UseLeaderboardResult {
  const [entries, setEntries] = useState<LeaderboardEntry[]>([]);
  const [currentUserEntry, setCurrentUserEntry] =
    useState<LeaderboardEntry | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setError(null);
    try {
      const response = await fetchLeaderboard(matchId);
      setEntries(Array.isArray(response?.leaderboard) ? response.leaderboard : []);
      setCurrentUserEntry(response?.currentUserEntry ?? null);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Unable to load leaderboard.',
      );
    } finally {
      setIsLoading(false);
    }
  }, [matchId]);

  useEffect(() => {
    setIsLoading(true);
    void refresh();
  }, [refresh]);

  return {
    entries,
    currentUserEntry,
    isLoading,
    error,
    refresh,
  };
}
