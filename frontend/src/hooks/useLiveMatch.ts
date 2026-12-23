import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchBallsSince, fetchMatchDetail } from '../services/matchService';
import type { BallEvent, CommentaryUpdateEvent } from '../types/ball';
import type { ChatMessageEvent } from '../types/chat';
import type { MatchDetail } from '../types/match';
import type { AiInningsSummary } from '../types/summary';
import {
  buildMatchWebSocketUrl,
  parseBallMessage,
  parseChatMessage,
  parseCommentaryMessage,
  parseInningsSummaryMessage,
} from '../websocket/matchSocket';

export type MatchConnectionState =
  | 'connecting'
  | 'synchronizing'
  | 'live'
  | 'reconnecting'
  | 'offline'
  | 'error';

export interface UseLiveMatchResult {
  match: MatchDetail | null;
  balls: BallEvent[];
  connectionState: MatchConnectionState;
  isStale: boolean;
  isFallbackPolling: boolean;
  lastUpdatedAt: Date | null;
  errorMessage: string | null;
  refreshNow: () => Promise<void>;
}

const INITIAL_HISTORY_WINDOW = 60;
const MAX_RETAINED_BALLS = 120;
const BASE_RECONNECT_DELAY_MS = 1000;
const MAX_RECONNECT_DELAY_MS = 15000;
const FALLBACK_POLL_INTERVAL_MS = 4000;
const OFFLINE_SCORECARD_KEY_PREFIX = 'krikbuzz_offline_scorecard_';

function saveOfflineScorecard(matchId: string, detail: MatchDetail): void {
  try {
    localStorage.setItem(
      `${OFFLINE_SCORECARD_KEY_PREFIX}${matchId}`,
      JSON.stringify({ match: detail, cachedAt: new Date().toISOString() }),
    );
  } catch {
    // Ignore storage quota errors
  }
}

function loadOfflineScorecard(
  matchId: string,
): { match: MatchDetail; cachedAt: Date } | null {
  try {
    const raw = localStorage.getItem(`${OFFLINE_SCORECARD_KEY_PREFIX}${matchId}`);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as { match?: MatchDetail; cachedAt?: string };
    if (!parsed?.match || !isValidMatchDetail(parsed.match)) return null;
    return {
      match: parsed.match,
      cachedAt: parsed.cachedAt ? new Date(parsed.cachedAt) : new Date(),
    };
  } catch {
    return null;
  }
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
    Array.isArray(candidate.battingStats) &&
    Array.isArray(candidate.bowlingStats)
  );
}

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

function applyBallToMatchSnapshot(
  prev: MatchDetail | null,
  ball: BallEvent,
): MatchDetail | null {
  if (!prev || ball.matchId !== prev.id) {
    return prev;
  }
  if (ball.seq <= prev.lastSeq && ball.cycle === prev.currentCycle) {
    return prev;
  }
  const innings = prev.currentInnings;
  if (
    !innings ||
    ball.cycle !== prev.currentCycle ||
    ball.innings !== innings.inningsNumber
  ) {
    return {
      ...prev,
      lastSeq: Math.max(prev.lastSeq, ball.seq),
    };
  }

  return {
    ...prev,
    lastSeq: Math.max(prev.lastSeq, ball.seq),
    currentInnings: {
      ...innings,
      totalRuns: ball.scoreAfter,
      wickets: ball.wicketsAfter,
      legalBalls: ball.legalBallsAfter,
      overs: ball.overs,
      runRate: ball.runRate,
    },
  };
}

function computeReconnectDelayMs(attempt: number): number {
  const exponential = Math.min(
    MAX_RECONNECT_DELAY_MS,
    BASE_RECONNECT_DELAY_MS * Math.pow(2, Math.min(attempt, 4)),
  );
  const jitter = Math.floor(Math.random() * 400);
  return exponential + jitter;
}

/**
 * Native WebSocket live match hook with REST initial snapshot,
 * contiguous sequence tracking, exponential-backoff reconnect, and degraded REST fallback.
 */
export function useLiveMatch(
  matchId: string,
  onChatMessage?: (msg: ChatMessageEvent) => void,
  onInningsSummary?: (summary: AiInningsSummary) => void,
): UseLiveMatchResult {
  const [match, setMatch] = useState<MatchDetail | null>(null);
  const [balls, setBalls] = useState<BallEvent[]>([]);
  const [connectionState, setConnectionState] =
    useState<MatchConnectionState>('connecting');
  const [isStale, setIsStale] = useState<boolean>(false);
  const [isFallbackPolling, setIsFallbackPolling] = useState<boolean>(false);
  const [lastUpdatedAt, setLastUpdatedAt] = useState<Date | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const mountedRef = useRef<boolean>(true);
  const socketRef = useRef<WebSocket | null>(null);
  const reconnectTimerRef = useRef<number | null>(null);
  const fallbackTimerRef = useRef<number | null>(null);
  const abortControllerRef = useRef<AbortController | null>(null);
  const resyncInFlightRef = useRef<boolean>(false);

  const snapshotLastSeqRef = useRef<number>(-1);
  const pendingCommentaryRef = useRef<Map<number, CommentaryUpdateEvent>>(new Map());
  const lastContiguousSeqRef = useRef<number>(0);
  const currentCycleRef = useRef<number | null>(null);
  const currentInningsRef = useRef<number | null>(null);
  const seenSeqsRef = useRef<Set<number>>(new Set());
  const reconnectAttemptRef = useRef<number>(0);
  const hasLoadedOnceRef = useRef<boolean>(false);
  const onChatMessageRef = useRef(onChatMessage);
  onChatMessageRef.current = onChatMessage;

  const clearTimers = useCallback(() => {
    if (reconnectTimerRef.current !== null) {
      window.clearTimeout(reconnectTimerRef.current);
      reconnectTimerRef.current = null;
    }
    if (fallbackTimerRef.current !== null) {
      window.clearInterval(fallbackTimerRef.current);
      fallbackTimerRef.current = null;
    }
    setIsFallbackPolling(false);
  }, []);

  const closeActiveSocket = useCallback(() => {
    const ws = socketRef.current;
    if (ws) {
      socketRef.current = null;
      ws.onopen = null;
      ws.onmessage = null;
      ws.onerror = null;
      ws.onclose = null;
      if (
        ws.readyState === WebSocket.OPEN ||
        ws.readyState === WebSocket.CONNECTING
      ) {
        ws.close();
      }
    }
  }, []);

  const syncSnapshot = useCallback(async () => {
    if (!mountedRef.current || resyncInFlightRef.current) {
      return;
    }
    resyncInFlightRef.current = true;
    const controller = new AbortController();
    abortControllerRef.current = controller;

    try {
      const detail = await fetchMatchDetail(matchId, controller.signal);
      if (!mountedRef.current) {
        return;
      }
      if (!isValidMatchDetail(detail)) {
        throw new Error('Received invalid match payload from backend.');
      }

      const isNewerCycle =
        currentCycleRef.current !== null &&
        detail.currentCycle > currentCycleRef.current;
      const isStaleSnapshot =
        !isNewerCycle && detail.lastSeq < snapshotLastSeqRef.current;

      if (!isStaleSnapshot) {
        snapshotLastSeqRef.current = detail.lastSeq;
        currentCycleRef.current = detail.currentCycle;
        currentInningsRef.current = detail.currentInnings?.inningsNumber ?? null;
        setMatch(detail);
      }
      setLastUpdatedAt(new Date());
    } catch {
      // Ignore transient resync failure; primary socket or reconnect handles recovery
    } finally {
      if (abortControllerRef.current === controller) {
        abortControllerRef.current = null;
      }
      resyncInFlightRef.current = false;
    }
  }, [matchId]);

  const startFallbackPolling = useCallback(() => {
    if (fallbackTimerRef.current !== null || !mountedRef.current) {
      return;
    }
    setIsFallbackPolling(true);
    fallbackTimerRef.current = window.setInterval(async () => {
      if (!mountedRef.current || socketRef.current?.readyState === WebSocket.OPEN) {
        return;
      }
      try {
        const detail = await fetchMatchDetail(matchId);
        const replay = await fetchBallsSince(matchId, lastContiguousSeqRef.current);
        if (!mountedRef.current) {
          return;
        }
        const incoming = Array.isArray(replay?.balls) ? replay.balls : [];
        if (incoming.length > 0) {
          for (const b of incoming) {
            seenSeqsRef.current.add(b.seq);
            if (b.seq > lastContiguousSeqRef.current) {
              lastContiguousSeqRef.current = b.seq;
            }
          }
          setBalls((prev) => mergeBalls(prev, incoming));
        }
        snapshotLastSeqRef.current = Math.max(snapshotLastSeqRef.current, detail.lastSeq);
        currentCycleRef.current = detail.currentCycle;
        currentInningsRef.current = detail.currentInnings?.inningsNumber ?? null;
        setMatch(detail);
        setLastUpdatedAt(new Date());
      } catch {
        // Keep last valid state
      }
    }, FALLBACK_POLL_INTERVAL_MS);
  }, [matchId]);

  const connectSocket = useCallback(
    (sinceSeq: number) => {
      if (!mountedRef.current) {
        return;
      }
      if (
        socketRef.current &&
        (socketRef.current.readyState === WebSocket.OPEN ||
          socketRef.current.readyState === WebSocket.CONNECTING)
      ) {
        return;
      }

      if (typeof navigator !== 'undefined' && navigator.onLine === false) {
        setConnectionState('offline');
        setIsStale(hasLoadedOnceRef.current);
        return;
      }

      setConnectionState(
        hasLoadedOnceRef.current ? 'synchronizing' : 'connecting',
      );

      const url = buildMatchWebSocketUrl(matchId, sinceSeq);
      const ws = new WebSocket(url);
      socketRef.current = ws;

      ws.onopen = () => {
        if (!mountedRef.current || socketRef.current !== ws) {
          return;
        }
        reconnectAttemptRef.current = 0;
        clearTimers();
        setIsStale(false);
        setErrorMessage(null);
        setConnectionState('live');
        setLastUpdatedAt(new Date());
      };

      ws.onmessage = (event) => {
        if (!mountedRef.current || socketRef.current !== ws) {
          return;
        }
        const raw = String(event.data);
        const chatMsg = parseChatMessage(raw);
        if (chatMsg) {
          if (chatMsg.matchId === matchId) {
            onChatMessageRef.current?.(chatMsg);
          }
          return;
        }

        const commentaryMsg = parseCommentaryMessage(raw);
        if (commentaryMsg) {
          if (commentaryMsg.matchId === matchId) {
            setBalls((prev) => {
              const exists = prev.some(
                (b) => b.matchId === commentaryMsg.matchId && b.seq === commentaryMsg.ballSeq,
              );
              if (!exists) {
                pendingCommentaryRef.current.set(commentaryMsg.ballSeq, commentaryMsg);
                return prev;
              }
              pendingCommentaryRef.current.delete(commentaryMsg.ballSeq);
              return prev.map((b) =>
                b.matchId === commentaryMsg.matchId && b.seq === commentaryMsg.ballSeq
                  ? {
                      ...b,
                      commentary: commentaryMsg.commentary,
                      commentaryStatus: commentaryMsg.status,
                    }
                  : b,
              );
            });
          }
          return;
        }

        const summaryMsg = parseInningsSummaryMessage(raw);
        if (summaryMsg) {
          if (summaryMsg.matchId === matchId) {
            onInningsSummary?.(summaryMsg);
          }
          return;
        }

        const ball = parseBallMessage(raw);
        if (!ball || ball.matchId !== matchId) {
          return;
        }

        const bufferedCommentary = pendingCommentaryRef.current.get(ball.seq);
        const enrichedBall = bufferedCommentary
          ? {
              ...ball,
              commentary: bufferedCommentary.commentary,
              commentaryStatus: bufferedCommentary.status,
            }
          : ball;
        if (bufferedCommentary) {
          pendingCommentaryRef.current.delete(ball.seq);
        }

        // Deduplicate repeated sequences
        if (
          ball.seq <= lastContiguousSeqRef.current ||
          seenSeqsRef.current.has(ball.seq)
        ) {
          // Allow commentary enrichment updates without duplicating
          setBalls((prev) => mergeBalls(prev, [ball]));
          return;
        }

        // Detect unexpected sequence gap and recover via replay
        if (
          lastContiguousSeqRef.current > 0 &&
          ball.seq > lastContiguousSeqRef.current + 1
        ) {
          const gapCursor = lastContiguousSeqRef.current;
          void fetchBallsSince(matchId, gapCursor).then((replay) => {
            if (!mountedRef.current) {
              return;
            }
            const recovered = Array.isArray(replay?.balls) ? replay.balls : [];
            for (const item of recovered) {
              seenSeqsRef.current.add(item.seq);
              if (item.seq === lastContiguousSeqRef.current + 1) {
                lastContiguousSeqRef.current = item.seq;
              }
            }
            setBalls((prev) => mergeBalls(prev, recovered));
            void syncSnapshot();
          });
          return;
        }

        seenSeqsRef.current.add(enrichedBall.seq);
        lastContiguousSeqRef.current = enrichedBall.seq;
        setBalls((prev) => mergeBalls(prev, [enrichedBall]));
        setLastUpdatedAt(new Date());

        const cycleChanged =
          currentCycleRef.current !== null &&
          ball.cycle !== currentCycleRef.current;
        const inningsChanged =
          currentInningsRef.current !== null &&
          ball.innings !== currentInningsRef.current;

        setMatch((prev) => applyBallToMatchSnapshot(prev, ball));

        // Sync full player stats / cycle results when cycle, innings, wicket, or over boundary occurs
        if (
          cycleChanged ||
          inningsChanged ||
          ball.isWicket ||
          (ball.isLegal && ball.legalBallsAfter % 6 === 0) ||
          ball.seq === 1
        ) {
          void syncSnapshot();
        }
      };

      ws.onerror = () => {
        // onclose always follows onerror in browsers; handled there
      };

      ws.onclose = () => {
        if (!mountedRef.current || socketRef.current !== ws) {
          return;
        }
        socketRef.current = null;
        if (typeof navigator !== 'undefined' && navigator.onLine === false) {
          setConnectionState('offline');
          setIsStale(hasLoadedOnceRef.current);
          return;
        }

        setIsStale(hasLoadedOnceRef.current);
        setConnectionState('reconnecting');
        startFallbackPolling();

        const delay = computeReconnectDelayMs(reconnectAttemptRef.current++);
        reconnectTimerRef.current = window.setTimeout(() => {
          reconnectTimerRef.current = null;
          connectSocket(lastContiguousSeqRef.current);
        }, delay);
      };
    },
    [matchId, clearTimers, startFallbackPolling, syncSnapshot],
  );

  const initializeAndConnect = useCallback(async () => {
    if (!mountedRef.current) {
      return;
    }
    clearTimers();
    closeActiveSocket();
    setConnectionState(hasLoadedOnceRef.current ? 'synchronizing' : 'connecting');
    setErrorMessage(null);

    const controller = new AbortController();
    abortControllerRef.current = controller;

    const isOfflineNow =
      typeof navigator !== 'undefined' && navigator.onLine === false;
    if (isOfflineNow) {
      const cached = loadOfflineScorecard(matchId);
      if (cached) {
        snapshotLastSeqRef.current = cached.match.lastSeq;
        currentCycleRef.current = cached.match.currentCycle;
        currentInningsRef.current = cached.match.currentInnings?.inningsNumber ?? null;
        lastContiguousSeqRef.current = cached.match.lastSeq;
        setMatch(cached.match);
        setLastUpdatedAt(cached.cachedAt);
        setIsStale(true);
        setConnectionState('offline');
        return;
      }
      setConnectionState('offline');
      setErrorMessage('You are offline and no cached scorecard is available.');
      return;
    }

    try {
      const detail = await fetchMatchDetail(matchId, controller.signal);
      if (!mountedRef.current) {
        return;
      }
      if (!isValidMatchDetail(detail)) {
        throw new Error('Received invalid match payload from backend.');
      }

      const sinceWindow = Math.max(0, detail.lastSeq - INITIAL_HISTORY_WINDOW);
      let initialBalls: BallEvent[] = [];
      try {
        const replay = await fetchBallsSince(
          matchId,
          sinceWindow,
          controller.signal,
        );
        if (!mountedRef.current) {
          return;
        }
        initialBalls = Array.isArray(replay?.balls) ? replay.balls : [];
      } catch {
        if (controller.signal.aborted || !mountedRef.current) {
          return;
        }
      }
      seenSeqsRef.current = new Set(initialBalls.map((b) => b.seq));
      const contiguousCursor =
        initialBalls.length > 0
          ? initialBalls[initialBalls.length - 1].seq
          : detail.lastSeq;

      snapshotLastSeqRef.current = detail.lastSeq;
      currentCycleRef.current = detail.currentCycle;
      currentInningsRef.current = detail.currentInnings?.inningsNumber ?? null;
      lastContiguousSeqRef.current = contiguousCursor;
      hasLoadedOnceRef.current = true;

      setMatch(detail);
      saveOfflineScorecard(matchId, detail);
      setBalls(mergeBalls([], initialBalls));
      setLastUpdatedAt(new Date());
      setIsStale(false);

      connectSocket(contiguousCursor);
    } catch (err) {
      if (controller.signal.aborted || !mountedRef.current) {
        return;
      }
      const message =
        err instanceof Error ? err.message : 'Unable to connect to match server.';
      setErrorMessage(message);
      const isOffline =
        typeof navigator !== 'undefined' && navigator.onLine === false;
      const cached = isOffline ? loadOfflineScorecard(matchId) : null;
      if (cached) {
        setMatch(cached.match);
        setLastUpdatedAt(cached.cachedAt);
        setIsStale(true);
        setConnectionState('offline');
      } else if (hasLoadedOnceRef.current) {
        setIsStale(true);
        setConnectionState(isOffline ? 'offline' : 'reconnecting');
      } else {
        setConnectionState(isOffline ? 'offline' : 'error');
      }
    } finally {
      if (abortControllerRef.current === controller) {
        abortControllerRef.current = null;
      }
    }
  }, [matchId, clearTimers, closeActiveSocket, connectSocket]);

  useEffect(() => {
    mountedRef.current = true;
    snapshotLastSeqRef.current = -1;
    lastContiguousSeqRef.current = 0;
    currentCycleRef.current = null;
    currentInningsRef.current = null;
    seenSeqsRef.current.clear();
    reconnectAttemptRef.current = 0;
    hasLoadedOnceRef.current = false;

    void initializeAndConnect();

    const handleOnline = () => {
      if (!mountedRef.current) return;
      reconnectAttemptRef.current = 0;
      clearTimers();
      if (!hasLoadedOnceRef.current) {
        void initializeAndConnect();
      } else {
        void syncSnapshot();
        connectSocket(lastContiguousSeqRef.current);
      }
    };

    const handleOffline = () => {
      if (!mountedRef.current) return;
      clearTimers();
      closeActiveSocket();
      setConnectionState('offline');
      setIsStale(hasLoadedOnceRef.current);
    };

    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);

    return () => {
      mountedRef.current = false;
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
      clearTimers();
      closeActiveSocket();
      if (abortControllerRef.current) {
        abortControllerRef.current.abort();
        abortControllerRef.current = null;
      }
    };
  }, [initializeAndConnect, clearTimers, closeActiveSocket, connectSocket]);

  const refreshNow = useCallback(async () => {
    await initializeAndConnect();
  }, [initializeAndConnect]);

  return {
    match,
    balls,
    connectionState,
    isStale,
    isFallbackPolling,
    lastUpdatedAt,
    errorMessage,
    refreshNow,
  };
}
