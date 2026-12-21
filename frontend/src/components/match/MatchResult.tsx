import { Trophy } from 'lucide-react';

interface MatchResultProps {
  lastCycleResult: string | null;
  currentCycle: number;
}

export function MatchResult({ lastCycleResult, currentCycle }: MatchResultProps) {
  if (!lastCycleResult || currentCycle <= 1) {
    return null;
  }

  return (
    <div className="flex items-center gap-2.5 rounded-xl border border-teal-500/30 bg-teal-500/10 px-4 py-2.5 text-sm text-teal-100">
      <Trophy className="h-4 w-4 shrink-0 text-teal-300" aria-hidden="true" />
      <span>
        <strong className="font-semibold">Cycle #{currentCycle - 1} Result:</strong>{' '}
        {lastCycleResult}
      </span>
    </div>
  );
}
