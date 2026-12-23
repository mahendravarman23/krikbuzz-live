export type ExtraType = 'NONE' | 'WIDE' | 'NO_BALL' | 'BYE' | 'LEG_BYE';

export type CommentaryStatus = 'PENDING' | 'READY' | 'FAILED';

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
  commentaryStatus?: CommentaryStatus;
  createdAt: string;
  leaderboardChanged?: boolean;
}

export interface CommentaryUpdateEvent {
  type: 'commentary';
  matchId: string;
  ballSeq: number;
  commentary: string;
  status: CommentaryStatus;
}

export interface BallReplayResponse {
  balls: BallEvent[];
}
