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
  dot: 'border-[#DCE2D8] bg-[#F6F7F4] text-[#44544B]',
  runs: 'border-[#C8D1C4] bg-white text-[#17221C]',
  four: 'border-emerald-300 bg-emerald-50 text-emerald-800',
  six: 'border-violet-300 bg-violet-50 text-violet-800',
  wicket: 'border-rose-300 bg-rose-50 text-rose-800',
  wide: 'border-amber-300 bg-amber-50 text-amber-900',
  noball: 'border-orange-300 bg-orange-50 text-orange-900',
  extra: 'border-sky-300 bg-sky-50 text-sky-900',
};

export function BallByBallFeed({ balls }: BallByBallFeedProps) {
  const newestFirst = [...balls].reverse();

  return (
    <section
      aria-label="Ball-by-ball commentary feed"
      className="rounded-2xl border border-[#DCE2D8] bg-white overflow-hidden shadow-xs"
    >
      <div className="flex items-center justify-between border-b border-[#DCE2D8] px-5 py-3.5">
        <h2 className="text-sm font-semibold uppercase tracking-wider text-[#17221C]">
          Ball-by-Ball Feed
        </h2>
        <span className="text-xs font-medium text-[#5A6B61]">
          {newestFirst.length} recent{' '}
          {newestFirst.length === 1 ? 'delivery' : 'deliveries'}
        </span>
      </div>

      {newestFirst.length === 0 ? (
        <p className="px-5 py-8 text-center text-sm text-[#5A6B61]">
          No deliveries recorded yet. Events will appear here as balls are bowled.
        </p>
      ) : (
        <ul className="divide-y divide-[#EAECE6] max-h-[520px] overflow-y-auto">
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
                className="flex items-start gap-3.5 px-5 py-3.5 transition hover:bg-[#FAFBFA]"
              >
                <span
                  aria-label={badge.accessibleLabel}
                  className={`mt-0.5 inline-flex h-8 min-w-8 shrink-0 items-center justify-center rounded-full border px-2 text-xs font-bold tabular-nums ${BADGE_CLASSES[badge.tone]}`}
                >
                  {badge.shortLabel}
                </span>

                <div className="min-w-0 flex-1 space-y-1">
                  <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-[#5A6B61]">
                    <span className="font-semibold text-[#17221C] tabular-nums">
                      Ov {ball.over}.{ball.deliveryNumber} • C{ball.cycle} I{ball.innings}
                    </span>
                    <span className="tabular-nums">
                      Score: <strong className="text-[#17221C]">{ball.scoreAfter}/{ball.wicketsAfter}</strong> ({ball.overs})
                    </span>
                  </div>
                  {hasAiCommentary ? (
                    <div className="flex items-start gap-2">
                      <span className="mt-0.5 shrink-0 rounded bg-[#EAF3EE] px-1.5 py-0.5 text-[10px] font-bold uppercase tracking-wide text-[#155F43] border border-[#155F43]/25">
                        AI
                      </span>
                      <p className="text-sm font-medium text-[#17221C]">{ball.commentary}</p>
                    </div>
                  ) : (
                    <div className="space-y-0.5">
                      <p className="text-sm text-[#35463D]">{fallbackDescription}</p>
                      <p className="text-[11px] text-[#6B7B72]">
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
