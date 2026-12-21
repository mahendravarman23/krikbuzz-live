import type { BallEvent } from '../types/ball';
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
