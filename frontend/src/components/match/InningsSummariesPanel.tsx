import { Sparkles } from 'lucide-react';
import type { AiInningsSummary } from '../../types/summary';

interface InningsSummariesPanelProps {
  summaries: AiInningsSummary[];
}

export function InningsSummariesPanel({ summaries }: InningsSummariesPanelProps) {
  if (summaries.length === 0) {
    return null;
  }

  return (
    <section
      aria-label="Innings summaries"
      className="rounded-2xl border border-slate-800 bg-[#0b1324] overflow-hidden"
    >
      <div className="flex items-center justify-between border-b border-slate-800 px-5 py-3.5">
        <div className="flex items-center gap-2">
          <Sparkles className="h-4 w-4 text-teal-300" aria-hidden="true" />
          <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-200">
            Innings Summaries
          </h2>
        </div>
        <span className="text-xs text-slate-400">3 grounded highlights</span>
      </div>

      <div className="divide-y divide-slate-800/70">
        {summaries.map((s) => (
          <article key={s.id} className="px-5 py-4 space-y-2">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-200 tabular-nums">
                Cycle {s.cycle} • Innings {s.innings} ({s.battingTeamShort} {s.totalRuns}/{s.wickets} in {s.overs} ov)
              </h3>
              <span
                className={`rounded px-1.5 py-0.5 text-[10px] font-semibold uppercase ${
                  s.source === 'AI'
                    ? 'bg-teal-500/15 text-teal-300 border border-teal-500/30'
                    : 'bg-slate-800 text-slate-300 border border-slate-700'
                }`}
              >
                {s.source === 'AI' ? 'AI Summary' : 'Rule-based fallback'}
              </span>
            </div>
            <ul className="list-disc pl-5 space-y-1 text-sm text-slate-300">
              {s.highlights.map((line, idx) => (
                <li key={idx}>{line}</li>
              ))}
            </ul>
          </article>
        ))}
      </div>
    </section>
  );
}
