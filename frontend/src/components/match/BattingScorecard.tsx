import type { BatterStats } from '../../types/match';

interface BattingScorecardProps {
  battingStats: BatterStats[];
}

export function BattingScorecard({ battingStats }: BattingScorecardProps) {
  return (
    <section
      aria-label="Batting scorecard"
      className="rounded-2xl border border-slate-800 bg-[#0b1324] overflow-hidden"
    >
      <div className="border-b border-slate-800 px-5 py-3.5">
        <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-200">
          Batting Scorecard
        </h2>
      </div>

      {battingStats.length === 0 ? (
        <p className="px-5 py-6 text-sm text-slate-400">
          Batting statistics will appear once play begins.
        </p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-slate-800/80 bg-slate-900/60 text-xs uppercase text-slate-400">
              <tr>
                <th scope="col" className="px-4 py-2.5 font-semibold">
                  Batter
                </th>
                <th scope="col" className="px-3 py-2.5 text-right font-semibold">
                  R
                </th>
                <th scope="col" className="px-3 py-2.5 text-right font-semibold">
                  B
                </th>
                <th scope="col" className="px-3 py-2.5 text-right font-semibold">
                  4s
                </th>
                <th scope="col" className="px-3 py-2.5 text-right font-semibold">
                  6s
                </th>
                <th scope="col" className="px-3 py-2.5 text-right font-semibold">
                  SR
                </th>
                <th scope="col" className="px-4 py-2.5 text-right font-semibold">
                  Status
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/70">
              {battingStats.map((batter) => (
                <tr
                  key={batter.playerId}
                  className={batter.onStrike ? 'bg-teal-500/5' : ''}
                >
                  <td className="px-4 py-2.5 font-medium text-white whitespace-nowrap">
                    {batter.name}
                    {batter.onStrike && (
                      <span
                        aria-label="On strike"
                        className="ml-1.5 text-teal-300"
                      >
                        *
                      </span>
                    )}
                  </td>
                  <td className="px-3 py-2.5 text-right font-semibold tabular-nums text-white">
                    {batter.runs}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-slate-300">
                    {batter.ballsFaced}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-slate-300">
                    {batter.fours}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-slate-300">
                    {batter.sixes}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-slate-300">
                    {batter.strikeRate.toFixed(1)}
                  </td>
                  <td className="px-4 py-2.5 text-right text-xs whitespace-nowrap">
                    {batter.dismissed ? (
                      <span className="text-rose-300">Out</span>
                    ) : batter.onStrike ? (
                      <span className="font-semibold text-teal-300">
                        Batting
                      </span>
                    ) : (
                      <span className="text-slate-400">Not out</span>
                    )}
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
