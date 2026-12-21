import type { PredictionRecord } from '../../types/prediction';

interface PredictionHistoryProps {
  predictions: PredictionRecord[];
}

export function PredictionHistory({ predictions }: PredictionHistoryProps) {
  if (predictions.length === 0) {
    return null;
  }

  return (
    <section
      aria-label="Your prediction history"
      className="rounded-2xl border border-slate-800 bg-[#0b1324] overflow-hidden"
    >
      <div className="border-b border-slate-800 px-5 py-3">
        <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-300">
          Your Predictions
        </h2>
      </div>
      <ul className="divide-y divide-slate-800/70 max-h-56 overflow-y-auto">
        {predictions.slice(0, 8).map((p) => (
          <li
            key={p.id}
            className="flex items-center justify-between gap-3 px-5 py-2.5 text-xs"
          >
            <div className="space-y-0.5">
              <span className="font-semibold text-slate-200">
                C{p.cycle} I{p.innings} Ov {p.over}: {p.bucket}
              </span>
              {p.actualRuns !== null && (
                <p className="text-slate-400">Actual: {p.actualRuns} runs</p>
              )}
            </div>
            <div className="flex items-center gap-2">
              <span
                className={`rounded px-2 py-0.5 font-semibold ${
                  p.status === 'SCORED'
                    ? 'bg-emerald-500/15 text-emerald-300'
                    : p.status === 'LOCKED'
                      ? 'bg-amber-500/15 text-amber-200'
                      : p.status === 'VOID'
                        ? 'bg-slate-800 text-slate-400'
                        : 'bg-teal-500/15 text-teal-300'
                }`}
              >
                {p.status}
              </span>
              {p.awardedPoints !== null && (
                <span className="font-bold tabular-nums text-white">
                  +{p.awardedPoints}
                </span>
              )}
            </div>
          </li>
        ))}
      </ul>
    </section>
  );
}
