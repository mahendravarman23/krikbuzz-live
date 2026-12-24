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
      className="rounded-2xl border border-[#DCE2D8] bg-white overflow-hidden shadow-xs"
    >
      <div className="flex items-center justify-between border-b border-[#DCE2D8] px-5 py-3.5">
        <div className="flex items-center gap-2">
          <Sparkles className="h-4 w-4 text-[#155F43]" aria-hidden="true" />
          <h2 className="text-sm font-semibold uppercase tracking-wider text-[#17221C]">
            Innings Summaries
          </h2>
        </div>
        <span className="text-xs font-medium text-[#5A6B61]">
          3 grounded highlights
        </span>
      </div>

      <div className="divide-y divide-[#EAECE6]">
        {summaries.map((s) => (
          <article key={s.id} className="px-5 py-4 space-y-2">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="text-xs font-semibold uppercase tracking-wider text-[#17221C] tabular-nums">
                Cycle {s.cycle} • Innings {s.innings} ({s.battingTeamShort} {s.totalRuns}/{s.wickets} in {s.overs} ov)
              </h3>
              <span
                className={`rounded px-2 py-0.5 text-[10px] font-semibold uppercase ${
                  s.source === 'AI'
                    ? 'bg-[#EAF3EE] text-[#155F43] border border-[#155F43]/25'
                    : 'bg-[#F6F7F4] text-[#44544B] border border-[#DCE2D8]'
                }`}
              >
                {s.source === 'AI' ? 'AI Summary' : 'Rule-based fallback'}
              </span>
            </div>
            <ul className="list-disc pl-5 space-y-1 text-sm text-[#35463D]">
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
