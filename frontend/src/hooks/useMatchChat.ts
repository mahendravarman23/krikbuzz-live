import { useCallback, useEffect, useState } from 'react';
import { ApiError } from '../services/apiClient';
import { fetchChatHistory, postChatMessage } from '../services/chatService';
import type { ChatMessageEvent } from '../types/chat';

const MAX_RETAINED_MESSAGES = 100;

function mergeChatMessages(
  existing: ChatMessageEvent[],
  incoming: ChatMessageEvent[],
): ChatMessageEvent[] {
  if (incoming.length === 0) {
    return existing;
  }
  const byId = new Map<string, ChatMessageEvent>();
  for (const msg of existing) {
    byId.set(msg.id, msg);
  }
  for (const msg of incoming) {
    byId.set(msg.id, msg);
  }
  const sorted = Array.from(byId.values()).sort((a, b) =>
    a.createdAt.localeCompare(b.createdAt) || a.id.localeCompare(b.id),
  );
  if (sorted.length > MAX_RETAINED_MESSAGES) {
    return sorted.slice(sorted.length - MAX_RETAINED_MESSAGES);
  }
  return sorted;
}

export interface UseMatchChatResult {
  messages: ChatMessageEvent[];
  isLoading: boolean;
  isSending: boolean;
  loadError: string | null;
  sendError: string | null;
  sendMessage: (text: string) => Promise<boolean>;
  appendLiveMessage: (msg: ChatMessageEvent) => void;
  refreshHistory: () => Promise<void>;
}

export function useMatchChat(matchId: string): UseMatchChatResult {
  const [messages, setMessages] = useState<ChatMessageEvent[]>([]);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isSending, setIsSending] = useState<boolean>(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [sendError, setSendError] = useState<string | null>(null);

  const refreshHistory = useCallback(async () => {
    setLoadError(null);
    try {
      const response = await fetchChatHistory(matchId, 50);
      const list = Array.isArray(response?.messages) ? response.messages : [];
      setMessages((prev) => mergeChatMessages(prev, list));
    } catch (err) {
      setLoadError(
        err instanceof Error ? err.message : 'Unable to load chat history.',
      );
    } finally {
      setIsLoading(false);
    }
  }, [matchId]);

  useEffect(() => {
    setIsLoading(true);
    void refreshHistory();
  }, [refreshHistory]);

  const appendLiveMessage = useCallback(
    (msg: ChatMessageEvent) => {
      if (msg.matchId !== matchId) {
        return;
      }
      setMessages((prev) => mergeChatMessages(prev, [msg]));
    },
    [matchId],
  );

  const sendMessage = useCallback(
    async (rawText: string): Promise<boolean> => {
      if (isSending) {
        return false;
      }
      const trimmed = rawText.trim();
      if (!trimmed) {
        setSendError('Please enter a message before sending.');
        return false;
      }

      setIsSending(true);
      setSendError(null);
      try {
        const created = await postChatMessage(matchId, trimmed);
        setMessages((prev) => mergeChatMessages(prev, [created]));
        return true;
      } catch (err) {
        if (err instanceof ApiError) {
          if (err.status === 422) {
            setSendError(
              'Message blocked by community moderation. Keep chat respectful.',
            );
          } else if (err.status === 429) {
            setSendError(
              'Rate limit reached (max 5 messages per 10 seconds). Please wait a moment.',
            );
          } else if (err.status === 503) {
            setSendError(
              'Moderation service is temporarily unavailable. Please retry.',
            );
          } else {
            setSendError(err.message);
          }
        } else {
          setSendError(
            err instanceof Error ? err.message : 'Failed to send message.',
          );
        }
        return false;
      } finally {
        setIsSending(false);
      }
    },
    [matchId, isSending],
  );

  return {
    messages,
    isLoading,
    isSending,
    loadError,
    sendError,
    sendMessage,
    appendLiveMessage,
    refreshHistory,
  };
}
