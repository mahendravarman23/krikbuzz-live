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
    <div className="flex flex-col gap-3 rounded-2xl border border-[#DCE2D8] bg-white px-5 py-4 shadow-xs sm:flex-row sm:items-center sm:justify-between">
      <div className="space-y-1.5">
        <div className="flex flex-wrap items-center gap-2">
          <span
            className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-semibold tracking-wide ${
              showLiveBadge
                ? 'bg-[#EAF3EE] text-[#155F43] ring-1 ring-[#155F43]/30'
                : 'bg-[#F1F4EF] text-[#44544B] ring-1 ring-[#DCE2D8]'
            }`}
          >
            <Radio className="h-3 w-3" aria-hidden="true" />
            <span>{match.status}</span>
          </span>
          <span className="rounded-md bg-indigo-50 px-2 py-0.5 text-xs font-semibold text-indigo-800 ring-1 ring-indigo-200">
            Simulated Demo
          </span>
          <span className="rounded-md bg-[#F6F7F4] px-2 py-0.5 text-xs font-medium text-[#35463D] ring-1 ring-[#DCE2D8]">
            Cycle #{match.currentCycle}
          </span>
          <span className="rounded-md bg-[#F6F7F4] px-2 py-0.5 text-xs font-medium text-[#35463D] ring-1 ring-[#DCE2D8]">
            {match.oversPerInnings} Overs
          </span>
          <span className="text-xs font-medium text-[#5A6B61] tabular-nums">
            Seq #{match.lastSeq}
          </span>
        </div>
        <h1 className="text-xl font-bold tracking-tight text-[#17221C] sm:text-2xl">
          {match.title}
        </h1>
      </div>

      {isAdmin && (
        <div className="flex flex-col items-start gap-1 sm:items-end">
          <button
            type="button"
            onClick={handleSimulate}
            disabled={isSimulating}
            className="inline-flex items-center gap-2 rounded-xl bg-[#155F43] px-4 py-2 text-sm font-semibold text-white shadow-xs transition hover:bg-[#114D36] focus:outline-none focus:ring-2 focus:ring-[#155F43] focus:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
          >
            <Play className="h-4 w-4" aria-hidden="true" />
            <span>{isSimulating ? 'Simulating...' : 'Simulate next ball'}</span>
          </button>
          {simError && (
            <p role="alert" className="text-xs font-medium text-rose-700">
              {simError}
            </p>
          )}
        </div>
      )}
    </div>
  );
}
