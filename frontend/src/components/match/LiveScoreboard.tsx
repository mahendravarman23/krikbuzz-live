import { Play, Radio } from 'lucide-react';
import { useState } from 'react';
import { useOptionalAuth } from '../../context/AuthContext';
import { simulateNextBall } from '../../services/matchService';
import type { BallEvent } from '../../types/ball';
import type {
  BatterStats,
  BowlerStats,
  MatchDetail,
} from '../../types/match';
import { getDeliveryBadge, type DeliveryTone } from '../../utils/ballFormatter';
import { TeamCrest } from './TeamCrest';

interface LiveScoreboardProps {
  match: MatchDetail;
  balls?: BallEvent[];
  isStale?: boolean;
  onSimulated?: () => Promise<void>;
}

const TONE_CLASSES: Record<DeliveryTone, string> = {
  dot: 'border-[#DCE2D8] bg-[#F6F7F4] text-[#44544B]',
  runs: 'border-[#C8D1C4] bg-white text-[#17221C]',
  four: 'border-emerald-300 bg-emerald-50 text-emerald-800',
  six: 'border-violet-300 bg-violet-50 text-violet-800',
  wicket: 'border-rose-300 bg-rose-50 text-rose-800',
  wide: 'border-amber-300 bg-amber-50 text-amber-900',
  noball: 'border-orange-300 bg-orange-50 text-orange-900',
  extra: 'border-sky-300 bg-sky-50 text-sky-900',
};

function findBatter(stats: BatterStats[], name: string | null): BatterStats | null {
  if (!name) return null;
  return stats.find((s) => s.name === name) ?? null;
}

function findBowler(stats: BowlerStats[], name: string | null): BowlerStats | null {
  if (!name) return null;
  return stats.find((s) => s.name === name) ?? null;
}

export function LiveScoreboard({
  match,
  balls = [],
  isStale = false,
  onSimulated,
}: LiveScoreboardProps) {
  const auth = useOptionalAuth();
  const [isSimulating, setIsSimulating] = useState(false);
  const [simError, setSimError] = useState<string | null>(null);

  const isAdmin = Boolean(auth?.isAuthenticated && auth?.user?.role === 'ADMIN');
  const showLiveBadge = match.status === 'LIVE' && !isStale;

  async function handleSimulate() {
    if (isSimulating || !onSimulated) {
      return;
    }
    setSimError(null);
    setIsSimulating(true);
    try {
      await simulateNextBall(match.id);
      await onSimulated();
    } catch (err) {
      setSimError(
        err instanceof Error ? err.message : 'Failed to simulate delivery.',
      );
    } finally {
      setIsSimulating(false);
    }
  }

  const innings = match.currentInnings;
  if (!innings) {
    return (
      <section className="rounded-2xl border border-[#DCE2D8] bg-white p-5 shadow-xs">
        <p className="text-sm text-[#5A6B61]">No active innings available.</p>
      </section>
    );
  }

  const firstInnings =
    innings.inningsNumber === 2
      ? match.innings.find((i) => i.inningsNumber === 1) ?? null
      : null;

  const totalLegalBalls = match.oversPerInnings * 6;
  const ballsRemaining = Math.max(0, totalLegalBalls - innings.legalBalls);
  const runsRequired =
    innings.targetRuns !== null
      ? Math.max(0, innings.targetRuns - innings.totalRuns)
      : null;
  const requiredRunRate =
    runsRequired !== null && ballsRemaining > 0
      ? ((runsRequired * 6.0) / ballsRemaining).toFixed(2)
      : null;

  const strikerStats = findBatter(match.battingStats, innings.striker);
  const nonStrikerStats = findBatter(match.battingStats, innings.nonStriker);
  const bowlerStats = findBowler(match.bowlingStats, innings.currentBowler);

  const inningsBalls = balls.filter(
    (b) =>
      b.cycle === match.currentCycle && b.innings === innings.inningsNumber,
  );
  const recent = inningsBalls.slice(-12);

  return (
    <section
      aria-label="Live scoreboard"
      className="overflow-hidden rounded-2xl border border-[#DCE2D8] bg-white shadow-sm"
    >
      {/* Realistic stadium turf & pitch banner with compact integrated header */}
      <div className="relative overflow-hidden bg-gradient-to-br from-[#0E442F] via-[#155F43] to-[#1D7150] text-white">
        <svg
          aria-hidden="true"
          viewBox="0 0 800 240"
          preserveAspectRatio="none"
          className="pointer-events-none absolute inset-0 h-full w-full opacity-20"
        >
          <ellipse cx="400" cy="190" rx="360" ry="120" stroke="#A7F3D0" strokeWidth="2" fill="none" />
          <ellipse cx="400" cy="190" rx="220" ry="70" stroke="#A7F3D0" strokeWidth="1.5" strokeDasharray="6 6" fill="none" />
          <rect x="372" y="138" width="56" height="82" rx="4" fill="#D1FAE5" fillOpacity="0.25" />
          <circle cx="130" cy="40" r="24" fill="#ECFDF5" fillOpacity="0.2" />
          <circle cx="670" cy="40" r="24" fill="#ECFDF5" fillOpacity="0.2" />
        </svg>

        {/* Compact scoreboard header bar */}
        <div className="relative z-10 flex flex-col gap-2 border-b border-white/15 bg-black/15 px-4 py-2.5 sm:flex-row sm:items-center sm:justify-between sm:px-6">
          <div className="flex flex-wrap items-center gap-x-2 gap-y-1.5 min-w-0">
            <h1 className="text-sm font-bold tracking-tight text-white sm:text-base">
              {match.title}
            </h1>
            <span
              className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-bold tracking-wide ${
                showLiveBadge
                  ? 'bg-emerald-400/20 text-emerald-100 ring-1 ring-emerald-200/40'
                  : 'bg-white/15 text-emerald-50 ring-1 ring-white/20'
              }`}
            >
              <Radio className="h-3 w-3" aria-hidden="true" />
              <span>{match.status}</span>
            </span>
            <span className="rounded-md bg-white/15 px-2 py-0.5 text-[11px] font-semibold text-emerald-50 ring-1 ring-white/20">
              Simulated Demo
            </span>
            <span className="rounded-md bg-black/20 px-2 py-0.5 text-[11px] font-medium text-emerald-100">
              Cycle #{match.currentCycle}
            </span>
            <span className="rounded-md bg-black/20 px-2 py-0.5 text-[11px] font-medium text-emerald-100">
              Innings {innings.inningsNumber}
            </span>
            <span className="rounded-md bg-black/20 px-2 py-0.5 text-[11px] font-medium text-emerald-100">
              {match.oversPerInnings} Overs
            </span>
            <span className="text-[11px] font-medium tabular-nums text-emerald-100/90">
              Seq #{match.lastSeq}
            </span>
          </div>

          {isAdmin && onSimulated && (
            <div className="flex flex-col items-start gap-1 sm:items-end shrink-0">
              <button
                type="button"
                onClick={handleSimulate}
                disabled={isSimulating}
                className="inline-flex min-h-[34px] items-center gap-1.5 rounded-lg bg-white px-3 py-1.5 text-xs font-bold text-[#155F43] shadow-2xs transition hover:bg-emerald-50 focus:outline-none focus:ring-2 focus:ring-white disabled:cursor-not-allowed disabled:opacity-60"
              >
                <Play className="h-3.5 w-3.5" aria-hidden="true" />
                <span>{isSimulating ? 'Simulating...' : 'Simulate next ball'}</span>
              </button>
              {simError && (
                <p role="alert" className="text-xs font-medium text-rose-200">
                  {simError}
                </p>
              )}
            </div>
          )}
        </div>

        {/* Main score & matchup */}
        <div className="relative z-10 space-y-3 px-4 py-4 sm:px-6 sm:py-5">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs font-semibold uppercase tracking-wider text-emerald-100">
            <div className="flex items-center gap-2">
              <TeamCrest shortName={match.teamA.shortName} size="sm" />
              <span>{match.teamA.shortName}</span>
              <span className="text-emerald-200/80">vs</span>
              <TeamCrest shortName={match.teamB.shortName} size="sm" />
              <span>{match.teamB.shortName}</span>
            </div>
            <span className="text-[11px] font-medium text-emerald-100/90">
              {innings.battingTeam.shortName} Batting
            </span>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <TeamCrest shortName={innings.battingTeam.shortName} size="md" />
            <div className="flex flex-wrap items-baseline gap-x-3 gap-y-1">
              <span className="text-lg font-bold text-emerald-50 sm:text-xl">
                {innings.battingTeam.name} ({innings.battingTeam.shortName})
              </span>
              <span className="text-4xl font-extrabold tracking-tight tabular-nums text-white sm:text-5xl">
                {innings.totalRuns}/{innings.wickets}
              </span>
              <span className="text-base font-medium tabular-nums text-emerald-100 sm:text-lg">
                ({innings.overs} / {match.oversPerInnings} ov)
              </span>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-emerald-100">
            <span>
              CRR:{' '}
              <strong className="tabular-nums text-white">
                {innings.runRate.toFixed(2)}
              </strong>
            </span>
            {firstInnings && (
              <span>
                {firstInnings.battingTeam.shortName}:{' '}
                <strong className="tabular-nums text-white">
                  {firstInnings.totalRuns}/{firstInnings.wickets}
                </strong>{' '}
                ({firstInnings.overs})
              </span>
            )}
            {innings.targetRuns !== null && runsRequired !== null && (
              <span className="font-medium text-emerald-50">
                Target <strong>{innings.targetRuns}</strong> • Need{' '}
                <strong>{runsRequired}</strong> off{' '}
                <strong>{ballsRemaining}</strong> balls
                {requiredRunRate !== null && (
                  <>
                    {' '}
                    • RRR <strong>{requiredRunRate}</strong>
                  </>
                )}
              </span>
            )}
          </div>

          {innings.targetRuns !== null && innings.targetRuns > 0 && (
            <div className="max-w-md pt-0.5">
              <div className="mb-1 flex justify-between text-[11px] font-medium text-emerald-100 tabular-nums">
                <span>Chase Progress</span>
                <span>
                  {innings.totalRuns} / {innings.targetRuns}
                </span>
              </div>
              <div
                role="progressbar"
                aria-label="Chase progress"
                aria-valuemin={0}
                aria-valuemax={innings.targetRuns}
                aria-valuenow={Math.min(innings.totalRuns, innings.targetRuns)}
                className="h-2 w-full overflow-hidden rounded-full bg-black/25"
              >
                <div
                  className="h-full rounded-full bg-emerald-200 transition-all duration-300 motion-reduce:transition-none"
                  style={{
                    width: `${Math.min(100, Math.round((innings.totalRuns / innings.targetRuns) * 100))}%`,
                  }}
                />
              </div>
            </div>
          )}
        </div>
      </div>

      {/* Active players strip on crisp light surface */}
      <div className="grid grid-cols-1 gap-3 bg-[#FAFBFA] px-4 py-3.5 sm:grid-cols-3 sm:px-6">
        <div className="rounded-xl border border-[#155F43]/30 bg-white px-3.5 py-2.5 shadow-2xs">
          <p className="text-[11px] font-bold uppercase tracking-wider text-[#155F43]">
            Striker *
          </p>
          <p className="mt-0.5 truncate text-sm font-bold text-[#17221C]">
            {innings.striker ?? '—'}
          </p>
          <p className="mt-0.5 text-xs tabular-nums text-[#44544B]">
            {strikerStats
              ? `${strikerStats.runs} (${strikerStats.ballsFaced}) • SR ${strikerStats.strikeRate.toFixed(1)}`
              : '0 (0)'}
          </p>
        </div>

        <div className="rounded-xl border border-[#DCE2D8] bg-white px-3.5 py-2.5">
          <p className="text-[11px] font-semibold uppercase tracking-wider text-[#5A6B61]">
            Non-Striker
          </p>
          <p className="mt-0.5 truncate text-sm font-semibold text-[#17221C]">
            {innings.nonStriker ?? '—'}
          </p>
          <p className="mt-0.5 text-xs tabular-nums text-[#5A6B61]">
            {nonStrikerStats
              ? `${nonStrikerStats.runs} (${nonStrikerStats.ballsFaced}) • SR ${nonStrikerStats.strikeRate.toFixed(1)}`
              : '0 (0)'}
          </p>
        </div>

        <div className="rounded-xl border border-[#DCE2D8] bg-white px-3.5 py-2.5">
          <p className="text-[11px] font-semibold uppercase tracking-wider text-[#5A6B61]">
            Bowler
          </p>
          <p className="mt-0.5 truncate text-sm font-semibold text-[#17221C]">
            {innings.currentBowler ?? '—'}
          </p>
          <p className="mt-0.5 text-xs tabular-nums text-[#5A6B61]">
            {bowlerStats
              ? `${bowlerStats.overs}-${bowlerStats.runsConceded}-${bowlerStats.wickets} • Econ ${bowlerStats.economyRate.toFixed(1)}`
              : '0.0-0-0'}
          </p>
        </div>
      </div>

      {/* Integrated recent deliveries strip */}
      <div
        aria-label="Recent deliveries"
        className="flex flex-col gap-2 border-t border-[#DCE2D8] bg-white px-4 py-3 sm:flex-row sm:items-center sm:justify-between sm:px-6"
      >
        <span className="shrink-0 text-[11px] font-semibold uppercase tracking-wider text-[#5A6B61]">
          Recent Deliveries
        </span>
        {recent.length === 0 ? (
          <p className="text-xs text-[#5A6B61]">
            Waiting for the first delivery of this innings.
          </p>
        ) : (
          <div className="flex flex-wrap items-center gap-1.5">
            {recent.map((ball) => {
              const badge = getDeliveryBadge(ball);
              return (
                <span
                  key={`${ball.matchId}:${ball.seq}`}
                  aria-label={`Over ${ball.over}.${ball.deliveryNumber}: ${badge.accessibleLabel}`}
                  title={`Ov ${ball.over}.${ball.deliveryNumber} — ${badge.accessibleLabel}`}
                  className={`inline-flex h-7 min-w-7 items-center justify-center rounded-full border px-2 text-xs font-bold tabular-nums ${TONE_CLASSES[badge.tone]}`}
                >
                  {badge.shortLabel}
                </span>
              );
            })}
          </div>
        )}
      </div>
    </section>
  );
}
