import type { BallEvent } from '../../types/ball';
import { getDeliveryBadge, type DeliveryTone } from '../../utils/ballFormatter';

interface RecentDeliveriesProps {
  balls: BallEvent[];
  currentCycle: number;
  currentInningsNumber: number | null;
}

const TONE_CLASSES: Record<DeliveryTone, string> = {
  dot: 'border-[#DCE2D8] bg-[#F6F7F4] text-[#44544B]',
  runs: 'border-[#C8D1C4] bg-white text-[#17221C]',
  four: 'border-emerald-300 bg-emerald-50 text-emerald-800',
  six: 'border-violet-300 bg-violet-50 text-violet-800',
  wicket: 'border-rose-300 bg-rose-50 text-rose-800',
  wide: 'border-amber-300 bg-amber-50 text-amber-900',
  noball: 'border-orange-300 bg-orange-50 text-orange-900',
  extra: 'border-sky-300 bg-sky-50 text-sky-900',
};

export function RecentDeliveries({
  balls,
  currentCycle,
  currentInningsNumber,
}: RecentDeliveriesProps) {
  const inningsBalls = balls.filter(
    (b) =>
      b.cycle === currentCycle &&
      (currentInningsNumber === null || b.innings === currentInningsNumber),
  );
  const recent = inningsBalls.slice(-12);

  return (
    <section
      aria-label="Recent deliveries"
      className="rounded-2xl border border-[#DCE2D8] bg-white px-5 py-4 shadow-xs"
    >
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <h2 className="text-xs font-semibold uppercase tracking-wider text-[#5A6B61]">
          Recent Deliveries
        </h2>

        {recent.length === 0 ? (
          <p className="text-sm text-[#5A6B61]">
            Waiting for the first delivery of this innings.
          </p>
        ) : (
          <div className="flex flex-wrap items-center gap-2">
            {recent.map((ball) => {
              const badge = getDeliveryBadge(ball);
              return (
                <span
                  key={`${ball.matchId}:${ball.seq}`}
                  aria-label={`Over ${ball.over}.${ball.deliveryNumber}: ${badge.accessibleLabel}`}
                  title={`Ov ${ball.over}.${ball.deliveryNumber} — ${badge.accessibleLabel}`}
                  className={`inline-flex h-8 min-w-8 items-center justify-center rounded-full border px-2 text-xs font-bold tabular-nums ${TONE_CLASSES[badge.tone]}`}
                >
                  {badge.shortLabel}
                </span>
              );
            })}
          </div>
        )}
      </div>
    </section>
  );
}
