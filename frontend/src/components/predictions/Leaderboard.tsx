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
      className="rounded-2xl border border-[#DCE2D8] bg-white overflow-hidden shadow-xs"
    >
      <div className="flex items-center justify-between border-b border-[#DCE2D8] px-5 py-3.5">
        <div className="flex items-center gap-2">
          <Trophy className="h-4 w-4 text-[#155F43]" aria-hidden="true" />
          <h2 className="text-sm font-semibold uppercase tracking-wider text-[#17221C]">
            Leaderboard
          </h2>
        </div>
        <span className="text-xs font-medium text-[#5A6B61]">Cumulative</span>
      </div>

      {isLoading ? (
        <p className="px-5 py-6 text-sm text-[#5A6B61]">
          Loading leaderboard...
        </p>
      ) : error ? (
        <div className="px-5 py-6 space-y-3 text-sm">
          <p role="alert" className="font-medium text-rose-700">
            {error}
          </p>
          <button
            type="button"
            onClick={onRetry}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[#DCE2D8] bg-[#F6F7F4] px-3 py-1.5 text-xs font-semibold text-[#17221C] hover:bg-[#EAECE6]"
          >
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Retry</span>
          </button>
        </div>
      ) : entries.length === 0 ? (
        <p className="px-5 py-6 text-sm text-[#5A6B61]">
          No scored predictions yet. Be the first to climb the board.
        </p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#DCE2D8] bg-[#F6F7F4] text-xs uppercase text-[#5A6B61]">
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
            <tbody className="divide-y divide-[#EAECE6]">
              {entries.map((entry) => {
                const isCurrentUser = user?.id === entry.userId;
                return (
                  <tr
                    key={entry.userId}
                    className={isCurrentUser ? 'bg-[#EAF3EE]' : 'hover:bg-[#FAFBFA]'}
                  >
                    <td className="px-4 py-2.5 font-semibold tabular-nums text-[#44544B]">
                      {entry.rank}
                    </td>
                    <td className="px-3 py-2.5 font-semibold text-[#17221C] whitespace-nowrap">
                      {entry.name}
                      {isCurrentUser && (
                        <span className="ml-1.5 text-xs font-bold text-[#155F43]">
                          (You)
                        </span>
                      )}
                    </td>
                    <td className="px-3 py-2.5 text-right font-bold tabular-nums text-[#155F43]">
                      {entry.totalPoints}
                    </td>
                    <td className="px-3 py-2.5 text-right tabular-nums text-[#44544B]">
                      {entry.predictionsCount}
                    </td>
                    <td className="px-4 py-2.5 text-right tabular-nums text-[#44544B]">
                      {entry.correctPredictions}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
          {currentUserEntry &&
            !entries.some((e) => e.userId === currentUserEntry.userId) && (
              <div className="border-t border-[#DCE2D8] bg-[#EAF3EE] px-4 py-2 text-xs text-[#155F43]">
                Your total: <strong>{currentUserEntry.totalPoints} pts</strong> (
                {currentUserEntry.predictionsCount} scored)
              </div>
            )}
        </div>
      )}
    </section>
  );
}
