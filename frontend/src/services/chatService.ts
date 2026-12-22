import { apiGet, apiPost } from './apiClient';
import type { ChatHistoryResponse, ChatMessageEvent } from '../types/chat';

export async function fetchChatHistory(
  matchId: string,
  limit = 50,
  signal?: AbortSignal,
): Promise<ChatHistoryResponse> {
  return apiGet<ChatHistoryResponse>(
    `/api/matches/${encodeURIComponent(matchId)}/chat?limit=${limit}`,
    signal,
  );
}

export async function postChatMessage(
  matchId: string,
  text: string,
): Promise<ChatMessageEvent> {
  return apiPost<ChatMessageEvent>(
    `/api/matches/${encodeURIComponent(matchId)}/chat`,
    { text },
  );
}
