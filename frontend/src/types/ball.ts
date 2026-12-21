export type ExtraType = 'NONE' | 'WIDE' | 'NO_BALL' | 'BYE' | 'LEG_BYE';

export type WicketType =
  | 'BOWLED'
  | 'CAUGHT'
  | 'LBW'
  | 'RUN_OUT'
  | 'STUMPED'
  | 'HIT_WICKET';

export interface BallEvent {
  type: 'ball';
  matchId: string;
  seq: number;
  cycle: number;
  innings: number;
  over: number;
  deliveryNumber: number;
  batter: string;
  bowler: string;
  batterRuns: number;
  extraRuns: number;
  extraType: ExtraType;
  totalRuns: number;
  isLegal: boolean;
  isWicket: boolean;
  wicketType: WicketType | null;
  scoreAfter: number;
  wicketsAfter: number;
  legalBallsAfter: number;
  overs: string;
  runRate: number;
  commentary: string | null;
  createdAt: string;
  leaderboardChanged?: boolean;
}

export interface BallReplayResponse {
  balls: BallEvent[];
}
