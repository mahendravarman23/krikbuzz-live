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
    <div className="flex items-center gap-2.5 rounded-xl border border-[#155F43]/25 bg-[#EAF3EE] px-4 py-2.5 text-sm text-[#17221C]">
      <Trophy className="h-4 w-4 shrink-0 text-[#155F43]" aria-hidden="true" />
      <span>
        <strong className="font-semibold text-[#155F43]">Cycle #{currentCycle - 1} Result:</strong>{' '}
        {lastCycleResult}
      </span>
    </div>
  );
}
