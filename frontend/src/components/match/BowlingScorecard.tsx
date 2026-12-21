import type { BowlerStats } from '../../types/match';

interface BowlingScorecardProps {
  bowlingStats: BowlerStats[];
}

export function BowlingScorecard({ bowlingStats }: BowlingScorecardProps) {
  return (
    <section
      aria-label="Bowling scorecard"
      className="rounded-2xl border border-slate-800 bg-[#0b1324] overflow-hidden"
    >
      <div className="border-b border-slate-800 px-5 py-3.5">
        <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-200">
          Bowling Scorecard
        </h2>
      </div>

      {bowlingStats.length === 0 ? (
        <p className="px-5 py-6 text-sm text-slate-400">
          Bowling statistics will appear once deliveries are bowled.
        </p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-800/80 bg-slate-900/60 text-xs uppercase text-slate-400">
              <tr>
                <th scope="col" className="px-4 py-2.5 font-semibold">
                  Bowler
                </th>
                <th scope="col" className="px-3 py-2.5 text-right font-semibold">
                  O
                </th>
                <th scope="col" className="px-3 py-2.5 text-right font-semibold">
                  R
                </th>
                <th scope="col" className="px-3 py-2.5 text-right font-semibold">
                  W
                </th>
                <th scope="col" className="px-4 py-2.5 text-right font-semibold">
                  Econ
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/70">
              {bowlingStats.map((bowler) => (
                <tr
                  key={bowler.playerId}
                  className={bowler.currentBowler ? 'bg-teal-500/5' : ''}
                >
                  <td className="px-4 py-2.5 font-medium text-white whitespace-nowrap">
                    {bowler.name}
                    {bowler.currentBowler && (
                      <span className="ml-2 rounded bg-teal-500/15 px-1.5 py-0.5 text-[10px] font-semibold uppercase text-teal-300">
                        Bowling
                      </span>
                    )}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-slate-300">
                    {bowler.overs}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-slate-300">
                    {bowler.runsConceded}
                  </td>
                  <td className="px-3 py-2.5 text-right font-semibold tabular-nums text-white">
                    {bowler.wickets}
                  </td>
                  <td className="px-4 py-2.5 text-right tabular-nums text-slate-300">
                    {bowler.economyRate.toFixed(2)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
