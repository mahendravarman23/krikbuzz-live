import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchBallsSince, fetchMatchDetail } from '../services/matchService';
import type { BallEvent } from '../types/ball';
import type { MatchDetail } from '../types/match';

export type MatchConnectionState =
  | 'loading'
  | 'live_polling'
  | 'reconnecting'
  | 'error';

export interface UseLiveMatchResult {
  match: MatchDetail | null;
  balls: BallEvent[];
  connectionState: MatchConnectionState;
  isStale: boolean;
  lastUpdatedAt: Date | null;
  errorMessage: string | null;
  refreshNow: () => Promise<void>;
}

const POLL_INTERVAL_MS = 2000;
const INITIAL_HISTORY_WINDOW = 60;
const MAX_RETAINED_BALLS = 120;

function mergeBalls(existing: BallEvent[], incoming: BallEvent[]): BallEvent[] {
  if (incoming.length === 0) {
    return existing;
  }
  const byKey = new Map<string, BallEvent>();
  for (const ball of existing) {
    byKey.set(`${ball.matchId}:${ball.seq}`, ball);
  }
  for (const ball of incoming) {
    byKey.set(`${ball.matchId}:${ball.seq}`, ball);
  }
  const sorted = Array.from(byKey.values()).sort((a, b) => a.seq - b.seq);
  if (sorted.length > MAX_RETAINED_BALLS) {
    return sorted.slice(sorted.length - MAX_RETAINED_BALLS);
  }
  return sorted;
}

function isValidMatchDetail(data: unknown): data is MatchDetail {
  if (!data || typeof data !== 'object') {
    return false;
  }
  const candidate = data as Partial<MatchDetail>;
  return (
    typeof candidate.id === 'string' &&
    typeof candidate.title === 'string' &&
    typeof candidate.currentCycle === 'number' &&
    typeof candidate.lastSeq === 'number' &&
    typeof candidate.oversPerInnings === 'number' &&
    candidate.teamA !== undefined &&
    candidate.teamB !== undefined
  );
}

/**
 * Interim REST polling hook for Phase 5.
 * Structured so Phase 6 can replace polling with native WebSocket delivery
 * without rewriting dashboard components.
 */
export function useLiveMatch(matchId: string): UseLiveMatchResult {
  const [match, setMatch] = useState<MatchDetail | null>(null);
  const [balls, setBalls] = useState<BallEvent[]>([]);
  const [connectionState, setConnectionState] =
    useState<MatchConnectionState>('loading');
  const [isStale, setIsStale] = useState<boolean>(false);
  const [lastUpdatedAt, setLastUpdatedAt] = useState<Date | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const mountedRef = useRef<boolean>(true);
  const inFlightRef = useRef<boolean>(false);
  const abortControllerRef = useRef<AbortController | null>(null);
  const timeoutRef = useRef<number | null>(null);
  const requestEpochRef = useRef<number>(0);

  // Separate cursors for scoreboard snapshot vs. confirmed ball history
  const snapshotLastSeqRef = useRef<number>(-1);
  const ballCursorRef = useRef<number | null>(null);
  const currentCycleRef = useRef<number | null>(null);
  const hasLoadedOnceRef = useRef<boolean>(false);

  const executePoll = useCallback(async () => {
    if (!mountedRef.current || inFlightRef.current) {
      return;
    }

    inFlightRef.current = true;
    const epoch = ++requestEpochRef.current;
    const controller = new AbortController();
    abortControllerRef.current = controller;

    try {
      const detail = await fetchMatchDetail(matchId, controller.signal);
      if (!mountedRef.current || epoch !== requestEpochRef.current) {
        return;
      }
      if (!isValidMatchDetail(detail)) {
        throw new Error('Received invalid match payload from backend.');
      }

      // Guard against stale/out-of-order snapshot responses
      const isNewerCycle =
        currentCycleRef.current !== null &&
        detail.currentCycle > currentCycleRef.current;
      const isStaleSnapshot =
        !isNewerCycle && detail.lastSeq < snapshotLastSeqRef.current;

      if (!isStaleSnapshot) {
        snapshotLastSeqRef.current = detail.lastSeq;
        currentCycleRef.current = detail.currentCycle;
        setMatch(detail);
      }

      // Determine safe replay cursor: bounded window on initial load, incremental thereafter
      const sinceCursor =
        ballCursorRef.current === null
          ? Math.max(0, detail.lastSeq - INITIAL_HISTORY_WINDOW)
          : ballCursorRef.current;

      const replay = await fetchBallsSince(
        matchId,
        sinceCursor,
        controller.signal,
      );
      if (!mountedRef.current || epoch !== requestEpochRef.current) {
        return;
      }

      const incoming = Array.isArray(replay?.balls) ? replay.balls : [];
      if (incoming.length > 0) {
        const maxReceivedSeq = incoming.reduce(
          (max, b) => (b.seq > max ? b.seq : max),
          sinceCursor,
        );
        ballCursorRef.current =
          ballCursorRef.current === null
            ? maxReceivedSeq
            : Math.max(ballCursorRef.current, maxReceivedSeq);
        setBalls((prev) => mergeBalls(prev, incoming));
      } else if (ballCursorRef.current === null) {
        ballCursorRef.current = sinceCursor;
      }

      hasLoadedOnceRef.current = true;
      setIsStale(false);
      setErrorMessage(null);
      setLastUpdatedAt(new Date());
      setConnectionState('live_polling');
    } catch (err) {
      if (controller.signal.aborted || !mountedRef.current) {
        return;
      }
      const message =
        err instanceof Error ? err.message : 'Unable to reach match server.';
      setErrorMessage(message);
      if (hasLoadedOnceRef.current) {
        setIsStale(true);
        setConnectionState('reconnecting');
      } else {
        setConnectionState('error');
      }
    } finally {
      if (abortControllerRef.current === controller) {
        abortControllerRef.current = null;
      }
      inFlightRef.current = false;
    }
  }, [matchId]);

  useEffect(() => {
    mountedRef.current = true;
    snapshotLastSeqRef.current = -1;
    ballCursorRef.current = null;
    currentCycleRef.current = null;
    hasLoadedOnceRef.current = false;
    setMatch(null);
    setBalls([]);
    setConnectionState('loading');
    setIsStale(false);
    setErrorMessage(null);

    let cancelled = false;

    async function loop() {
      await executePoll();
      if (!cancelled && mountedRef.current) {
        timeoutRef.current = window.setTimeout(() => {
          void loop();
        }, POLL_INTERVAL_MS);
      }
    }

    void loop();

    return () => {
      cancelled = true;
      mountedRef.current = false;
      if (timeoutRef.current !== null) {
        window.clearTimeout(timeoutRef.current);
        timeoutRef.current = null;
      }
      if (abortControllerRef.current) {
        abortControllerRef.current.abort();
        abortControllerRef.current = null;
      }
    };
  }, [executePoll]);

  const refreshNow = useCallback(async () => {
    await executePoll();
  }, [executePoll]);

  return {
    match,
    balls,
    connectionState,
    isStale,
    lastUpdatedAt,
    errorMessage,
    refreshNow,
  };
}
