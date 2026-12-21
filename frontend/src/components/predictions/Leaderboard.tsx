import { RefreshCw, Trophy } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import type { LeaderboardEntry } from '../../types/leaderboard';

interface LeaderboardProps {
  entries: LeaderboardEntry[];
  currentUserEntry: LeaderboardEntry | null;
  isLoading: boolean;
  error: string | null;
  onRetry: () => void;
}

export function Leaderboard({
  entries,
  currentUserEntry,
  isLoading,
  error,
  onRetry,
}: LeaderboardProps) {
  const { user } = useAuth();

  return (
    <section
      aria-label="Live leaderboard"
      className="rounded-2xl border border-slate-800 bg-[#0b1324] overflow-hidden"
    >
      <div className="flex items-center justify-between border-b border-slate-800 px-5 py-3.5">
        <div className="flex items-center gap-2">
          <Trophy className="h-4 w-4 text-teal-300" aria-hidden="true" />
          <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-200">
            Leaderboard
          </h2>
        </div>
        <span className="text-xs text-slate-400">Cumulative</span>
      </div>

      {isLoading ? (
        <p className="px-5 py-6 text-sm text-slate-400">
          Loading leaderboard...
        </p>
      ) : error ? (
        <div className="px-5 py-6 space-y-3 text-sm">
          <p role="alert" className="text-rose-300">
            {error}
          </p>
          <button
            type="button"
            onClick={onRetry}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs font-medium text-slate-100 hover:bg-slate-700"
          >
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Retry</span>
          </button>
        </div>
      ) : entries.length === 0 ? (
        <p className="px-5 py-6 text-sm text-slate-400">
          No scored predictions yet. Be the first to climb the board.
        </p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-800/80 bg-slate-900/60 text-xs uppercase text-slate-400">
              <tr>
                <th scope="col" className="px-4 py-2.5 font-semibold">
                  #
                </th>
                <th scope="col" className="px-3 py-2.5 font-semibold">
                  Fan
                </th>
                <th scope="col" className="px-3 py-2.5 text-right font-semibold">
                  Pts
                </th>
                <th scope="col" className="px-3 py-2.5 text-right font-semibold">
                  Scored
                </th>
                <th scope="col" className="px-4 py-2.5 text-right font-semibold">
                  10pt
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/70">
              {entries.map((entry) => {
                const isCurrentUser = user?.id === entry.userId;
                return (
                  <tr
                    key={entry.userId}
                    className={isCurrentUser ? 'bg-teal-500/10' : ''}
                  >
                    <td className="px-4 py-2.5 font-semibold tabular-nums text-slate-300">
                      {entry.rank}
                    </td>
                    <td className="px-3 py-2.5 font-medium text-white whitespace-nowrap">
                      {entry.name}
                      {isCurrentUser && (
                        <span className="ml-1.5 text-xs font-semibold text-teal-300">
                          (You)
                        </span>
                      )}
                    </td>
                    <td className="px-3 py-2.5 text-right font-bold tabular-nums text-teal-300">
                      {entry.totalPoints}
                    </td>
                    <td className="px-3 py-2.5 text-right tabular-nums text-slate-300">
                      {entry.predictionsCount}
                    </td>
                    <td className="px-4 py-2.5 text-right tabular-nums text-slate-300">
                      {entry.correctPredictions}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
          {currentUserEntry &&
            !entries.some((e) => e.userId === currentUserEntry.userId) && (
              <div className="border-t border-slate-800 bg-teal-500/10 px-4 py-2 text-xs text-teal-200">
                Your total: <strong>{currentUserEntry.totalPoints} pts</strong> (
                {currentUserEntry.predictionsCount} scored)
              </div>
            )}
        </div>
      )}
    </section>
  );
}
