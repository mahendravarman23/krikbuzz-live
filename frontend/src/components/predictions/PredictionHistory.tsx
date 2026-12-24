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
      className="rounded-2xl border border-[#DCE2D8] bg-white overflow-hidden shadow-xs"
    >
      <div className="border-b border-[#DCE2D8] px-5 py-3">
        <h2 className="text-xs font-semibold uppercase tracking-wider text-[#17221C]">
          Your Predictions
        </h2>
      </div>
      <ul className="divide-y divide-[#EAECE6] max-h-56 overflow-y-auto">
        {predictions.slice(0, 8).map((p) => (
          <li
            key={p.id}
            className="flex items-center justify-between gap-3 px-5 py-2.5 text-xs"
          >
            <div className="space-y-0.5">
              <span className="font-semibold text-[#17221C]">
                C{p.cycle} I{p.innings} Ov {p.over}: {p.bucket}
              </span>
              {p.actualRuns !== null && (
                <p className="text-[#5A6B61]">Actual: {p.actualRuns} runs</p>
              )}
            </div>
            <div className="flex items-center gap-2">
              <span
                className={`rounded px-2 py-0.5 font-semibold ${
                  p.status === 'SCORED'
                    ? 'bg-emerald-50 text-emerald-800 border border-emerald-200'
                    : p.status === 'LOCKED'
                      ? 'bg-amber-50 text-amber-900 border border-amber-200'
                      : p.status === 'VOID'
                        ? 'bg-[#F6F7F4] text-[#5A6B61] border border-[#DCE2D8]'
                        : 'bg-[#EAF3EE] text-[#155F43] border border-[#155F43]/25'
                }`}
              >
                {p.status}
              </span>
              {p.awardedPoints !== null && (
                <span className="font-bold tabular-nums text-[#17221C]">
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
