import { RefreshCw, WifiOff } from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { ChatPanel } from '../components/chat/ChatPanel';
import { AskMatchPanel } from '../components/match/AskMatchPanel';
import { BallByBallFeed } from '../components/match/BallByBallFeed';
import { BattingScorecard } from '../components/match/BattingScorecard';
import { BowlingScorecard } from '../components/match/BowlingScorecard';
import { InningsSummariesPanel } from '../components/match/InningsSummariesPanel';
import { LiveScoreboard } from '../components/match/LiveScoreboard';
import { MatchResult } from '../components/match/MatchResult';
import { MatchSectionNav } from '../components/match/MatchSectionNav';
import { MatchSidebar } from '../components/match/MatchSidebar';
import { Leaderboard } from '../components/predictions/Leaderboard';
import { PredictionCard } from '../components/predictions/PredictionCard';
import { PredictionHistory } from '../components/predictions/PredictionHistory';
import { useLiveConnection } from '../context/LiveConnectionContext';
import { useLeaderboard } from '../hooks/useLeaderboard';
import { useLiveMatch } from '../hooks/useLiveMatch';
import { useMatchChat } from '../hooks/useMatchChat';
import { usePredictions } from '../hooks/usePredictions';
import { apiGet } from '../services/apiClient';
import type { AiInningsSummary } from '../types/summary';

export function MatchCentrePage() {
  const {
    messages: chatMessages,
    isLoading: isChatLoading,
    isSending: isChatSending,
    loadError: chatLoadError,
    sendError: chatSendError,
    sendMessage: sendChatMessage,
    appendLiveMessage,
    refreshHistory: refreshChatHistory,
  } = useMatchChat('demo');

  const [summaries, setSummaries] = useState<AiInningsSummary[]>([]);

  const handleLiveSummary = useCallback((incoming: AiInningsSummary) => {
    setSummaries((prev) => {
      const filtered = prev.filter((s) => s.id !== incoming.id);
      return [incoming, ...filtered].slice(0, 6);
    });
  }, []);

  useEffect(() => {
    let active = true;
    void apiGet<{ summaries: AiInningsSummary[] }>('/api/matches/demo/summaries')
      .then((res) => {
        if (active && Array.isArray(res?.summaries)) {
          setSummaries(res.summaries);
        }
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  const {
    match,
    balls,
    connectionState,
    isStale,
    lastUpdatedAt,
    errorMessage,
    refreshNow,
  } = useLiveMatch('demo', appendLiveMessage, handleLiveSummary);

  const prevConnectionRef = useRef(connectionState);
  useEffect(() => {
    if (prevConnectionRef.current !== 'live' && connectionState === 'live') {
      void refreshChatHistory();
    }
    prevConnectionRef.current = connectionState;
  }, [connectionState, refreshChatHistory]);

  const {
    data: predictionState,
    predictions,
    isSubmitting,
    submitError,
    submit: submitPrediction,
    refresh: refreshPredictions,
  } = usePredictions('demo');

  const {
    entries: leaderboardEntries,
    currentUserEntry,
    isLoading: isLeaderboardLoading,
    error: leaderboardError,
    refresh: refreshLeaderboard,
  } = useLeaderboard('demo');

  const { setStatusInfo } = useLiveConnection();

  const handleRetryAll = useCallback(() => {
    void refreshNow();
    void refreshLeaderboard();
    void refreshPredictions();
  }, [refreshNow, refreshLeaderboard, refreshPredictions]);

  useEffect(() => {
    setStatusInfo({
      connectionState,
      isStale,
      lastUpdatedAt,
      errorMessage,
      onRetry: handleRetryAll,
    });
  }, [connectionState, isStale, lastUpdatedAt, errorMessage, handleRetryAll, setStatusInfo]);

  useEffect(() => {
    return () => {
      setStatusInfo(null);
    };
  }, [setStatusInfo]);

  const lastHandledSeqRef = useRef<number>(-1);
  const lastOverKeyRef = useRef<string | null>(null);

  useEffect(() => {
    document.title = 'Krikbuzz Live — Match Centre';
  }, []);

  useEffect(() => {
    const latest = balls.length > 0 ? balls[balls.length - 1] : null;
    if (!latest || latest.seq <= lastHandledSeqRef.current) {
      return;
    }
    lastHandledSeqRef.current = latest.seq;

    const overKey = `${latest.cycle}:${latest.innings}:${latest.over}`;
    const overChanged = lastOverKeyRef.current !== overKey;
    lastOverKeyRef.current = overKey;

    if (latest.leaderboardChanged) {
      void refreshLeaderboard();
      void refreshPredictions();
    } else if (overChanged || (latest.isLegal && latest.legalBallsAfter % 6 === 0)) {
      void refreshPredictions();
    }
  }, [balls, refreshLeaderboard, refreshPredictions]);

  return (
    <div id="match-centre-top" className="space-y-4 scroll-mt-20">
      {(connectionState === 'offline' ||
        connectionState === 'reconnecting' ||
        isStale ||
        (connectionState === 'error' && Boolean(match))) && (
        <div
          role="status"
          aria-live="polite"
          className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-amber-300 bg-amber-50 px-3.5 py-2 text-xs font-medium text-amber-900 md:hidden"
        >
          <div className="flex items-center gap-2">
            <WifiOff className="h-3.5 w-3.5 shrink-0 text-amber-700" aria-hidden="true" />
            <span>
              {connectionState === 'offline'
                ? `OFFLINE — Cached scorecard (not live)${lastUpdatedAt ? ` · Last updated ${lastUpdatedAt.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' })}` : ''}`
                : connectionState === 'reconnecting' || isStale
                  ? 'Reconnecting...'
                  : errorMessage ?? 'Connection interrupted'}
            </span>
          </div>
          <button
            type="button"
            onClick={handleRetryAll}
            className="inline-flex min-h-[30px] items-center gap-1 rounded-lg border border-amber-300 bg-white px-2.5 py-1 text-xs font-semibold text-amber-900"
          >
            <RefreshCw className="h-3 w-3" aria-hidden="true" />
            <span>Retry</span>
          </button>
        </div>
      )}

      {connectionState === 'connecting' && !match && (
        <div
          aria-label="Loading match centre"
          className="space-y-4 animate-pulse"
        >
          <div className="h-56 rounded-2xl border border-[#DCE2D8] bg-white" />
          <div className="h-64 rounded-2xl border border-[#DCE2D8] bg-white" />
        </div>
      )}

      {connectionState === 'error' && !match && (
        <section
          role="alert"
          className="rounded-2xl border border-rose-200 bg-white p-6 text-center space-y-4 shadow-xs"
        >
          <h1 className="text-lg font-bold text-[#17221C]">
            Match data unavailable
          </h1>
          <p className="text-sm text-rose-700">
            {errorMessage ?? 'Unable to connect to the backend match service.'}
          </p>
          <button
            type="button"
            onClick={() => {
              void refreshNow();
            }}
            className="inline-flex items-center gap-2 rounded-xl bg-[#155F43] px-4 py-2 text-sm font-semibold text-white transition hover:bg-[#114D36] focus:outline-none focus:ring-2 focus:ring-[#155F43]"
          >
            <RefreshCw className="h-4 w-4" aria-hidden="true" />
            <span>Retry connection</span>
          </button>
        </section>
      )}

      {match && (
        <div className="flex flex-col gap-4 lg:flex-row lg:items-start">
          <MatchSidebar />

          <div className="min-w-0 flex-1 space-y-4">
            <MatchResult
              lastCycleResult={match.lastCycleResult}
              currentCycle={match.currentCycle}
            />

            <LiveScoreboard
              match={match}
              balls={balls}
              isStale={isStale}
              onSimulated={
                connectionState === 'live'
                  ? async () => {}
                  : refreshNow
              }
            />

            <MatchSectionNav />

            <div className="grid grid-cols-1 gap-4 xl:grid-cols-12">
              <div className="space-y-4 xl:col-span-7">
                <div id="scorecard" className="space-y-4 scroll-mt-24">
                  <BattingScorecard battingStats={match.battingStats} />
                  <BowlingScorecard bowlingStats={match.bowlingStats} />
                  <InningsSummariesPanel summaries={summaries} />
                </div>
                <div id="commentary" className="scroll-mt-24">
                  <BallByBallFeed balls={balls} />
                </div>
              </div>

              <div className="space-y-4 xl:col-span-5">
                <div id="predictions" className="space-y-4 scroll-mt-24">
                  <PredictionCard
                    match={match}
                    predictionState={predictionState}
                    predictions={predictions}
                    isSubmitting={isSubmitting}
                    submitError={submitError}
                    onSubmit={submitPrediction}
                  />
                  <PredictionHistory predictions={predictions} />
                </div>
                <div id="ask-match" className="scroll-mt-24">
                  <AskMatchPanel matchId="demo" />
                </div>
                <div id="leaderboard" className="scroll-mt-24">
                  <Leaderboard
                    entries={leaderboardEntries}
                    currentUserEntry={currentUserEntry}
                    isLoading={isLeaderboardLoading}
                    error={leaderboardError}
                    onRetry={() => {
                      void refreshLeaderboard();
                    }}
                  />
                </div>
                <div id="fan-chat" className="scroll-mt-24">
                  <ChatPanel
                    messages={chatMessages}
                    isLoading={isChatLoading}
                    isSending={isChatSending}
                    loadError={chatLoadError}
                    sendError={chatSendError}
                    connectionState={connectionState}
                    onSend={sendChatMessage}
                    onRetry={() => {
                      void refreshChatHistory();
                    }}
                  />
                </div>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
