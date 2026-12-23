export interface AiInningsSummary {
  type: 'innings_summary';
  id: string;
  matchId: string;
  cycle: number;
  innings: number;
  battingTeamShort: string;
  totalRuns: number;
  wickets: number;
  overs: string;
  highlights: string[];
  source: 'AI' | 'FALLBACK';
  createdAt: string;
}
