import type { BowlerStats } from '../../types/match';

interface BowlingScorecardProps {
  bowlingStats: BowlerStats[];
}

export function BowlingScorecard({ bowlingStats }: BowlingScorecardProps) {
  return (
    <section
      aria-label="Bowling scorecard"
      className="rounded-2xl border border-[#DCE2D8] bg-white overflow-hidden shadow-xs"
    >
      <div className="border-b border-[#DCE2D8] px-5 py-3.5">
        <h2 className="text-sm font-semibold uppercase tracking-wider text-[#17221C]">
          Bowling Scorecard
        </h2>
      </div>

      {bowlingStats.length === 0 ? (
        <p className="px-5 py-6 text-sm text-[#5A6B61]">
          Bowling statistics will appear once deliveries are bowled.
        </p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#DCE2D8] bg-[#F6F7F4] text-xs uppercase text-[#5A6B61]">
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
            <tbody className="divide-y divide-[#EAECE6]">
              {bowlingStats.map((bowler) => (
                <tr
                  key={bowler.playerId}
                  className={bowler.currentBowler ? 'bg-[#EAF3EE]/60' : 'hover:bg-[#FAFBFA]'}
                >
                  <td className="px-4 py-2.5 font-semibold text-[#17221C] whitespace-nowrap">
                    {bowler.name}
                    {bowler.currentBowler && (
                      <span className="ml-2 rounded bg-[#EAF3EE] px-1.5 py-0.5 text-[10px] font-bold uppercase text-[#155F43] border border-[#155F43]/20">
                        Bowling
                      </span>
                    )}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-[#44544B]">
                    {bowler.overs}
                  </td>
                  <td className="px-3 py-2.5 text-right tabular-nums text-[#44544B]">
                    {bowler.runsConceded}
                  </td>
                  <td className="px-3 py-2.5 text-right font-bold tabular-nums text-[#17221C]">
                    {bowler.wickets}
                  </td>
                  <td className="px-4 py-2.5 text-right tabular-nums text-[#44544B]">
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
