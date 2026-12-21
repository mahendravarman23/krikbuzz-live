export interface LeaderboardEntry {
  rank: number;
  userId: string;
  name: string;
  totalPoints: number;
  predictionsCount: number;
  correctPredictions: number;
}

export interface LeaderboardResponse {
  matchId: string;
  limit: number;
  leaderboard: LeaderboardEntry[];
  currentUserEntry: LeaderboardEntry | null;
}
