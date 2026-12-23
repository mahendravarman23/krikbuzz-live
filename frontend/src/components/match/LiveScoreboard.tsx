import type {
  BatterStats,
  BowlerStats,
  MatchDetail,
} from '../../types/match';

interface LiveScoreboardProps {
  match: MatchDetail;
}

function findBatter(stats: BatterStats[], name: string | null): BatterStats | null {
  if (!name) return null;
  return stats.find((s) => s.name === name) ?? null;
}

function findBowler(stats: BowlerStats[], name: string | null): BowlerStats | null {
  if (!name) return null;
  return stats.find((s) => s.name === name) ?? null;
}

export function LiveScoreboard({ match }: LiveScoreboardProps) {
  const innings = match.currentInnings;
  if (!innings) {
    return (
      <section className="rounded-2xl border border-slate-800 bg-[#0b1324] p-6">
        <p className="text-sm text-slate-400">No active innings available.</p>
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

  return (
    <section
      aria-label="Live scoreboard"
      className="rounded-2xl border border-slate-800 bg-[#0b1324] p-5 shadow-xl sm:p-6"
    >
      <div className="flex flex-col gap-5 lg:flex-row lg:items-center lg:justify-between">
        <div className="space-y-2">
          <div className="flex flex-wrap items-center gap-2 text-xs font-semibold uppercase tracking-wider text-slate-400">
            <span>Innings {innings.inningsNumber}</span>
            <span>•</span>
            <span>
              {match.teamA.shortName} vs {match.teamB.shortName}
            </span>
          </div>

          <div className="flex flex-wrap items-baseline gap-3">
            <span className="text-lg font-bold text-teal-300 sm:text-xl">
              {innings.battingTeam.name} ({innings.battingTeam.shortName})
            </span>
            <span className="text-3xl font-extrabold tabular-nums text-white sm:text-4xl">
              {innings.totalRuns}/{innings.wickets}
            </span>
            <span className="text-base font-medium tabular-nums text-slate-300 sm:text-lg">
              ({innings.overs} / {match.oversPerInnings} ov)
            </span>
          </div>

          <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-slate-300">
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
              <span className="text-teal-200">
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
            <div className="pt-1 max-w-md">
              <div className="flex justify-between text-[11px] text-slate-400 mb-1 tabular-nums">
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
                className="h-2 w-full overflow-hidden rounded-full bg-slate-800"
              >
                <div
                  className="h-full rounded-full bg-teal-400 transition-all duration-300"
                  style={{
                    width: `${Math.min(100, Math.round((innings.totalRuns / innings.targetRuns) * 100))}%`,
                  }}
                />
              </div>
            </div>
          )}
        </div>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-3 lg:min-w-[430px]">
          <div className="rounded-xl border border-teal-500/30 bg-slate-900/90 px-3.5 py-2.5">
            <p className="text-[11px] font-semibold uppercase tracking-wider text-teal-300">
              Striker *
            </p>
            <p className="mt-0.5 truncate text-sm font-semibold text-white">
              {innings.striker ?? '—'}
            </p>
            <p className="mt-0.5 text-xs tabular-nums text-slate-300">
              {strikerStats
                ? `${strikerStats.runs} (${strikerStats.ballsFaced}) • SR ${strikerStats.strikeRate.toFixed(1)}`
                : '0 (0)'}
            </p>
          </div>

          <div className="rounded-xl border border-slate-800 bg-slate-900/70 px-3.5 py-2.5">
            <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-400">
              Non-Striker
            </p>
            <p className="mt-0.5 truncate text-sm font-semibold text-slate-100">
              {innings.nonStriker ?? '—'}
            </p>
            <p className="mt-0.5 text-xs tabular-nums text-slate-400">
              {nonStrikerStats
                ? `${nonStrikerStats.runs} (${nonStrikerStats.ballsFaced}) • SR ${nonStrikerStats.strikeRate.toFixed(1)}`
                : '0 (0)'}
            </p>
          </div>

          <div className="rounded-xl border border-slate-800 bg-slate-900/70 px-3.5 py-2.5">
            <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-400">
              Bowler
            </p>
            <p className="mt-0.5 truncate text-sm font-semibold text-slate-100">
              {innings.currentBowler ?? '—'}
            </p>
            <p className="mt-0.5 text-xs tabular-nums text-slate-400">
              {bowlerStats
                ? `${bowlerStats.overs}-${bowlerStats.runsConceded}-${bowlerStats.wickets} • Econ ${bowlerStats.economyRate.toFixed(1)}`
                : '0.0-0-0'}
            </p>
          </div>
        </div>
      </div>
    </section>
  );
}
