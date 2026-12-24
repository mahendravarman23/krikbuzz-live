import type { BatterStats } from '../../types/match';

interface BattingScorecardProps {
  battingStats: BatterStats[];
}

export function BattingScorecard({ battingStats }: BattingScorecardProps) {
  return (
    <section
      aria-label="Batting scorecard"
      className="rounded-2xl border border-[#DCE2D8] bg-white overflow-hidden shadow-xs"
    >
      <div className="border-b border-[#DCE2D8] px-5 py-3.5">
        <h2 className="text-sm font-semibold uppercase tracking-wider text-[#17221C]">
          Batting Scorecard
        </h2>
      </div>

      {battingStats.length === 0 ? (
        <p className="px-5 py-6 text-sm text-[#5A6B61]">
          Batting statistics will appear once play begins.
        </p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#DCE2D8] bg-[#F6F7F4] text-xs uppercase text-[#5A6B61]">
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
            <tbody className="divide-y divide-[#EAECE6]">
              {battingStats.map((batter) => (
                <tr
                  key={batter.playerId}
                  className={batter.onStrike ? 'bg-[#EAF3EE]/60' : 'hover:bg-[#FAFBFA]'}
                >
                  <td className="px-4 py-2.5 font-semibold text-[#17221C] whitespace-nowrap">
                    {batter.name}
                    {batter.onStrike && (
                      <span
                        aria-label="On strike"
                        className="ml-1.5 font-bold text-[#155F43]"
                      >
                        *
                      </span>
                    )}
                  </td>
                  <td className="px-3 py-2.5 text-right font-bold tabular-nums text-[#17221C]">
                    {batter.runs}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-[#44544B]">
                    {batter.ballsFaced}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-[#44544B]">
                    {batter.fours}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-[#44544B]">
                    {batter.sixes}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-[#44544B]">
                    {batter.strikeRate.toFixed(1)}
                  </td>
                  <td className="px-4 py-2.5 text-right text-xs whitespace-nowrap">
                    {batter.dismissed ? (
                      <span className="font-medium text-rose-700">Out</span>
                    ) : batter.onStrike ? (
                      <span className="font-semibold text-[#155F43]">
                        Batting
                      </span>
                    ) : (
                      <span className="text-[#5A6B61]">Not out</span>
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
