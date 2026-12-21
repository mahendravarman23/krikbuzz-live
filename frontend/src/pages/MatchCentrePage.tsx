import { RefreshCw } from 'lucide-react';
import { BallByBallFeed } from '../components/match/BallByBallFeed';
import { BattingScorecard } from '../components/match/BattingScorecard';
import { BowlingScorecard } from '../components/match/BowlingScorecard';
import { ConnectionStatus } from '../components/match/ConnectionStatus';
import { LiveScoreboard } from '../components/match/LiveScoreboard';
import { MatchHeader } from '../components/match/MatchHeader';
import { MatchResult } from '../components/match/MatchResult';
import { RecentDeliveries } from '../components/match/RecentDeliveries';
import { useLiveMatch } from '../hooks/useLiveMatch';

export function MatchCentrePage() {
  const {
    match,
    balls,
    connectionState,
    isStale,
    lastUpdatedAt,
    errorMessage,
    refreshNow,
  } = useLiveMatch('demo');

  return (
    <div className="space-y-5">
      <ConnectionStatus
        connectionState={connectionState}
        isStale={isStale}
        lastUpdatedAt={lastUpdatedAt}
        errorMessage={errorMessage}
        onRetry={() => {
          void refreshNow();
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

          <div className="grid grid-cols-1 gap-5 lg:grid-cols-12">
            <div className="space-y-5 lg:col-span-7">
              <BattingScorecard battingStats={match.battingStats} />
              <BowlingScorecard bowlingStats={match.bowlingStats} />
            </div>

            <div className="space-y-5 lg:col-span-5">
              <BallByBallFeed balls={balls} />
            </div>
          </div>
        </>
      )}
    </div>
  );
}
