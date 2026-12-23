import type { BallEvent, CommentaryUpdateEvent } from '../types/ball';
import type { ChatMessageEvent } from '../types/chat';
import type { AiInningsSummary } from '../types/summary';
import { getWsBaseUrl } from '../utils/env';

/**
 * Builds the native WebSocket URL: /ws?matchId=<id>&since=<seq>.
 */
export function buildMatchWebSocketUrl(matchId: string, since: number): string {
  const safeSince = Math.max(0, Math.floor(since));
  return `${getWsBaseUrl()}/ws?matchId=${encodeURIComponent(matchId)}&since=${safeSince}`;
}

/**
 * Parses and validates an incoming WebSocket ball JSON frame.
 */
export function parseBallMessage(raw: string): BallEvent | null {
  try {
    const parsed = JSON.parse(raw) as Partial<BallEvent>;
    if (
      parsed &&
      parsed.type === 'ball' &&
      typeof parsed.matchId === 'string' &&
      typeof parsed.seq === 'number' &&
      Number.isInteger(parsed.seq)
    ) {
      return parsed as BallEvent;
    }
    return null;
  } catch {
    return null;
  }
}

/**
 * Parses and validates an incoming WebSocket chat JSON frame.
 */
export function parseChatMessage(raw: string): ChatMessageEvent | null {
  try {
    const parsed = JSON.parse(raw) as Partial<ChatMessageEvent>;
    if (
      parsed &&
      parsed.type === 'chat' &&
      typeof parsed.id === 'string' &&
      typeof parsed.matchId === 'string' &&
      typeof parsed.text === 'string'
    ) {
      return parsed as ChatMessageEvent;
    }
    return null;
  } catch {
    return null;
  }
}

/**
 * Parses and validates an incoming WebSocket AI commentary update frame.
 */
export function parseCommentaryMessage(raw: string): CommentaryUpdateEvent | null {
  try {
    const parsed = JSON.parse(raw) as Partial<CommentaryUpdateEvent>;
    if (
      parsed &&
      parsed.type === 'commentary' &&
      typeof parsed.matchId === 'string' &&
      typeof parsed.ballSeq === 'number' &&
      Number.isInteger(parsed.ballSeq) &&
      typeof parsed.commentary === 'string'
    ) {
      return parsed as CommentaryUpdateEvent;
    }
    return null;
  } catch {
    return null;
  }
}

/**
 * Parses and validates an incoming WebSocket AI innings summary frame.
 */
export function parseInningsSummaryMessage(raw: string): AiInningsSummary | null {
  try {
    const parsed = JSON.parse(raw) as Partial<AiInningsSummary>;
    if (
      parsed &&
      parsed.type === 'innings_summary' &&
      typeof parsed.id === 'string' &&
      typeof parsed.matchId === 'string' &&
      Array.isArray(parsed.highlights)
    ) {
      return parsed as AiInningsSummary;
    }
    return null;
  } catch {
    return null;
  }
}
