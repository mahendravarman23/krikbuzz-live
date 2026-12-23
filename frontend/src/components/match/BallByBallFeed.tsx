import type { BallEvent } from '../../types/ball';
import {
  buildRuleBasedDescription,
  getDeliveryBadge,
  type DeliveryTone,
} from '../../utils/ballFormatter';

interface BallByBallFeedProps {
  balls: BallEvent[];
}

const BADGE_CLASSES: Record<DeliveryTone, string> = {
  dot: 'border-slate-700 bg-slate-800 text-slate-300',
  runs: 'border-slate-600 bg-slate-800 text-white',
  four: 'border-emerald-500/50 bg-emerald-500/20 text-emerald-300',
  six: 'border-violet-500/50 bg-violet-500/20 text-violet-300',
  wicket: 'border-rose-500/60 bg-rose-500/20 text-rose-300',
  wide: 'border-amber-500/50 bg-amber-500/15 text-amber-200',
  noball: 'border-orange-500/50 bg-orange-500/15 text-orange-200',
  extra: 'border-sky-500/50 bg-sky-500/15 text-sky-200',
};

export function BallByBallFeed({ balls }: BallByBallFeedProps) {
  const newestFirst = [...balls].reverse();

  return (
    <section
      aria-label="Ball-by-ball commentary feed"
      className="rounded-2xl border border-slate-800 bg-[#0b1324] overflow-hidden"
    >
      <div className="flex items-center justify-between border-b border-slate-800 px-5 py-3.5">
        <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-200">
          Ball-by-Ball Feed
        </h2>
        <span className="text-xs text-slate-400">
          {newestFirst.length} recent{' '}
          {newestFirst.length === 1 ? 'delivery' : 'deliveries'}
        </span>
      </div>

      {newestFirst.length === 0 ? (
        <p className="px-5 py-8 text-center text-sm text-slate-400">
          No deliveries recorded yet. Events will appear here as balls are bowled.
        </p>
      ) : (
        <ul className="divide-y divide-slate-800/70 max-h-[520px] overflow-y-auto">
          {newestFirst.map((ball) => {
            const badge = getDeliveryBadge(ball);
            const hasAiCommentary =
              Boolean(ball.commentary && ball.commentary.trim().length > 0);
            const isPendingAi =
              !hasAiCommentary && ball.commentaryStatus !== 'FAILED';
            const fallbackDescription = buildRuleBasedDescription(ball);

            return (
              <li
                key={`${ball.matchId}:${ball.seq}`}
                className="flex items-start gap-3.5 px-5 py-3.5"
              >
                <span
                  aria-label={badge.accessibleLabel}
                  className={`mt-0.5 inline-flex h-8 min-w-8 shrink-0 items-center justify-center rounded-full border px-2 text-xs font-bold tabular-nums ${BADGE_CLASSES[badge.tone]}`}
                >
                  {badge.shortLabel}
                </span>

                <div className="min-w-0 flex-1 space-y-1">
                  <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-400">
                    <span className="font-semibold text-slate-200 tabular-nums">
                      Ov {ball.over}.{ball.deliveryNumber} • C{ball.cycle} I{ball.innings}
                    </span>
                    <span className="tabular-nums">
                      Score: <strong className="text-slate-200">{ball.scoreAfter}/{ball.wicketsAfter}</strong> ({ball.overs})
                    </span>
                  </div>
                  {hasAiCommentary ? (
                    <div className="flex items-start gap-2">
                      <span className="mt-0.5 shrink-0 rounded bg-teal-500/15 px-1.5 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-teal-300 border border-teal-500/30">
                        AI
                      </span>
                      <p className="text-sm text-slate-100">{ball.commentary}</p>
                    </div>
                  ) : (
                    <div className="space-y-0.5">
                      <p className="text-sm text-slate-300">{fallbackDescription}</p>
                      <p className="text-[11px] text-slate-500">
                        {isPendingAi
                          ? 'AI commentary pending'
                          : 'Rule-based summary (AI commentary unavailable)'}
                      </p>
                    </div>
                  )}
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
