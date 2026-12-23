import { Play, Radio } from 'lucide-react';
import { useState } from 'react';
import { useAuth } from '../../context/AuthContext';
import { simulateNextBall } from '../../services/matchService';
import type { MatchDetail } from '../../types/match';

interface MatchHeaderProps {
  match: MatchDetail;
  isStale: boolean;
  onSimulated: () => Promise<void>;
}

export function MatchHeader({ match, isStale, onSimulated }: MatchHeaderProps) {
  const { user, isAuthenticated } = useAuth();
  const [isSimulating, setIsSimulating] = useState(false);
  const [simError, setSimError] = useState<string | null>(null);

  const isAdmin = isAuthenticated && user?.role === 'ADMIN';
  const showLiveBadge = match.status === 'LIVE' && !isStale;

  async function handleSimulate() {
    if (isSimulating) {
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

  return (
    <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
      <div className="space-y-1">
        <div className="flex flex-wrap items-center gap-2">
          <span
            className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-semibold tracking-wide ${
              showLiveBadge
                ? 'bg-teal-500/15 text-teal-300 ring-1 ring-teal-500/40'
                : 'bg-slate-800 text-slate-300 ring-1 ring-slate-700'
            }`}
          >
            <Radio className="h-3 w-3" aria-hidden="true" />
            <span>{match.status}</span>
          </span>
          <span className="rounded-md bg-indigo-500/15 px-2 py-0.5 text-xs font-medium text-indigo-200 ring-1 ring-indigo-500/30">
            Simulated Demo
          </span>
          <span className="rounded-md bg-slate-800/90 px-2 py-0.5 text-xs font-medium text-slate-300">
            Cycle #{match.currentCycle}
          </span>
          <span className="rounded-md bg-slate-800/90 px-2 py-0.5 text-xs font-medium text-slate-300">
            {match.oversPerInnings} Overs
          </span>
          <span className="text-xs text-slate-400">Seq #{match.lastSeq}</span>
        </div>
        <h1 className="text-xl font-bold tracking-tight text-white sm:text-2xl">
          {match.title}
        </h1>
      </div>

      {isAdmin && (
        <div className="flex flex-col items-start gap-1 sm:items-end">
          <button
            type="button"
            onClick={handleSimulate}
            disabled={isSimulating}
            className="inline-flex items-center gap-2 rounded-lg bg-teal-500 px-4 py-2 text-sm font-semibold text-slate-950 transition hover:bg-teal-400 focus:outline-none focus:ring-2 focus:ring-teal-300 disabled:cursor-not-allowed disabled:opacity-60"
          >
            <Play className="h-4 w-4" aria-hidden="true" />
            <span>{isSimulating ? 'Simulating...' : 'Simulate next ball'}</span>
          </button>
          {simError && (
            <p role="alert" className="text-xs text-rose-300">
              {simError}
            </p>
          )}
        </div>
      )}
    </div>
  );
}
