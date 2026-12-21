export interface TeamSummary {
  id: string;
  name: string;
  shortName: string;
}

export interface InningsSummary {
  id: string;
  inningsNumber: number;
  battingTeam: TeamSummary;
  bowlingTeam: TeamSummary;
  totalRuns: number;
  wickets: number;
  legalBalls: number;
  overs: string;
  runRate: number;
  targetRuns: number | null;
  status: string;
  striker: string | null;
  nonStriker: string | null;
  currentBowler: string | null;
}

export interface BatterStats {
  playerId: string;
  name: string;
  runs: number;
  ballsFaced: number;
  fours: number;
  sixes: number;
  strikeRate: number;
  dismissed: boolean;
  onStrike: boolean;
}

export interface BowlerStats {
  playerId: string;
  name: string;
  overs: string;
  legalBalls: number;
  runsConceded: number;
  wickets: number;
  economyRate: number;
  currentBowler: boolean;
}

export interface MatchSummary {
  id: string;
  title: string;
  status: string;
  currentCycle: number;
  lastSeq: number;
  oversPerInnings: number;
  teamA: TeamSummary;
  teamB: TeamSummary;
  currentInnings: InningsSummary | null;
}

export interface MatchDetail {
  id: string;
  title: string;
  status: string;
  currentCycle: number;
  lastSeq: number;
  oversPerInnings: number;
  teamA: TeamSummary;
  teamB: TeamSummary;
  currentInnings: InningsSummary | null;
  innings: InningsSummary[];
  battingStats: BatterStats[];
  bowlingStats: BowlerStats[];
  lastCycleResult: string | null;
}
