import type { BallEvent } from '../../types/ball';
import { getDeliveryBadge, type DeliveryTone } from '../../utils/ballFormatter';

interface RecentDeliveriesProps {
  balls: BallEvent[];
  currentCycle: number;
  currentInningsNumber: number | null;
}

const TONE_CLASSES: Record<DeliveryTone, string> = {
  dot: 'border-slate-700 bg-slate-800/80 text-slate-300',
  runs: 'border-slate-600 bg-slate-800 text-white',
  four: 'border-emerald-500/50 bg-emerald-500/20 text-emerald-300',
  six: 'border-violet-500/50 bg-violet-500/20 text-violet-300',
  wicket: 'border-rose-500/60 bg-rose-500/20 text-rose-300',
  wide: 'border-amber-500/50 bg-amber-500/15 text-amber-200',
  noball: 'border-orange-500/50 bg-orange-500/15 text-orange-200',
  extra: 'border-sky-500/50 bg-sky-500/15 text-sky-200',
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
      className="rounded-2xl border border-slate-800 bg-[#0b1324] px-5 py-4"
    >
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-400">
          Recent Deliveries
        </h2>

        {recent.length === 0 ? (
          <p className="text-sm text-slate-400">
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
