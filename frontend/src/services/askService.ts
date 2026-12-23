import type { AskMatchResponse } from '../types/ask';
import { apiPost } from './apiClient';

export async function askMatchQuestion(
  matchId: string,
  question: string,
  _token?: string,
): Promise<AskMatchResponse> {
  return apiPost<AskMatchResponse>(
    `/api/matches/${encodeURIComponent(matchId)}/ask`,
    { question },
  );
}
