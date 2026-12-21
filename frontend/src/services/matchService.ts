import { apiGet, apiPost } from './apiClient';
import type { BallEvent, BallReplayResponse } from '../types/ball';
import type { MatchDetail, MatchSummary } from '../types/match';

export async function fetchMatches(signal?: AbortSignal): Promise<MatchSummary[]> {
  return apiGet<MatchSummary[]>('/api/matches', signal);
}

export async function fetchMatchDetail(
  matchId: string,
  signal?: AbortSignal,
): Promise<MatchDetail> {
  return apiGet<MatchDetail>(`/api/matches/${encodeURIComponent(matchId)}`, signal);
}

export async function fetchBallsSince(
  matchId: string,
  since: number,
  signal?: AbortSignal,
): Promise<BallReplayResponse> {
  const safeSince = Math.max(0, Math.floor(since));
  return apiGet<BallReplayResponse>(
    `/api/matches/${encodeURIComponent(matchId)}/balls?since=${safeSince}`,
    signal,
  );
}

export async function simulateNextBall(matchId: string): Promise<BallEvent> {
  return apiPost<BallEvent>(
    `/api/matches/${encodeURIComponent(matchId)}/simulate`,
    {},
  );
}
