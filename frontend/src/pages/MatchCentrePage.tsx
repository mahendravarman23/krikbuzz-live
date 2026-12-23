import { RefreshCw } from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { ChatPanel } from '../components/chat/ChatPanel';
import { AskMatchPanel } from '../components/match/AskMatchPanel';
import { BallByBallFeed } from '../components/match/BallByBallFeed';
import { BattingScorecard } from '../components/match/BattingScorecard';
import { BowlingScorecard } from '../components/match/BowlingScorecard';
import { ConnectionStatus } from '../components/match/ConnectionStatus';
import { InningsSummariesPanel } from '../components/match/InningsSummariesPanel';
import { LiveScoreboard } from '../components/match/LiveScoreboard';
import { MatchHeader } from '../components/match/MatchHeader';
import { MatchResult } from '../components/match/MatchResult';
import { MatchSectionNav } from '../components/match/MatchSectionNav';
import { RecentDeliveries } from '../components/match/RecentDeliveries';
import { Leaderboard } from '../components/predictions/Leaderboard';
import { PredictionCard } from '../components/predictions/PredictionCard';
import { PredictionHistory } from '../components/predictions/PredictionHistory';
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
    <div className="space-y-5">
      <ConnectionStatus
        connectionState={connectionState}
        isStale={isStale}
        lastUpdatedAt={lastUpdatedAt}
        errorMessage={errorMessage}
        onRetry={() => {
          void refreshNow();
          void refreshLeaderboard();
          void refreshPredictions();
        }}
      />

      {connectionState === 'connecting' && !match && (
        <div
          aria-label="Loading match centre"
          className="space-y-4 animate-pulse"
        >
          <div className="h-14 rounded-2xl border border-slate-800 bg-[#0b1324]" />
          <div className="h-36 rounded-2xl border border-slate-800 bg-[#0b1324]" />
          <div className="h-64 rounded-2xl border border-slate-800 bg-[#0b1324]" />
        </div>
      )}

      {connectionState === 'error' && !match && (
        <section
          role="alert"
          className="rounded-2xl border border-rose-500/40 bg-[#0b1324] p-6 text-center space-y-4"
        >
          <h1 className="text-lg font-bold text-white">
            Match data unavailable
          </h1>
          <p className="text-sm text-rose-200">
            {errorMessage ?? 'Unable to connect to the backend match service.'}
          </p>
          <button
            type="button"
            onClick={() => {
              void refreshNow();
            }}
            className="inline-flex items-center gap-2 rounded-lg bg-teal-500 px-4 py-2 text-sm font-semibold text-slate-950 transition hover:bg-teal-400 focus:outline-none focus:ring-2 focus:ring-teal-300"
          >
            <RefreshCw className="h-4 w-4" aria-hidden="true" />
            <span>Retry connection</span>
          </button>
        </section>
      )}

      {match && (
        <>
          <MatchHeader
            match={match}
            isStale={isStale}
            onSimulated={
              connectionState === 'live'
                ? async () => {}
                : refreshNow
            }
          />

          <MatchResult
            lastCycleResult={match.lastCycleResult}
            currentCycle={match.currentCycle}
          />

          <LiveScoreboard match={match} />

          <RecentDeliveries
            balls={balls}
            currentCycle={match.currentCycle}
            currentInningsNumber={match.currentInnings?.inningsNumber ?? null}
          />

          <MatchSectionNav />

          <div className="grid grid-cols-1 gap-5 lg:grid-cols-12">
            <div className="space-y-5 lg:col-span-7">
              <div id="scorecard" className="space-y-5 scroll-mt-24">
                <BattingScorecard battingStats={match.battingStats} />
                <BowlingScorecard bowlingStats={match.bowlingStats} />
                <InningsSummariesPanel summaries={summaries} />
              </div>
              <div id="commentary" className="scroll-mt-24">
                <BallByBallFeed balls={balls} />
              </div>
            </div>

            <div className="space-y-5 lg:col-span-5">
              <div id="predictions" className="space-y-5 scroll-mt-24">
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
        </>
      )}
    </div>
  );
}
