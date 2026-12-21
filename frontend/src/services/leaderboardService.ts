import { apiGet } from './apiClient';
import type { LeaderboardResponse } from '../types/leaderboard';

export async function fetchLeaderboard(
  matchId: string,
  signal?: AbortSignal,
): Promise<LeaderboardResponse> {
  return apiGet<LeaderboardResponse>(
    `/api/matches/${encodeURIComponent(matchId)}/leaderboard`,
    signal,
  );
}
