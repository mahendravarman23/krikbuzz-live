export type PredictionBucket = '0-5' | '6-10' | '11+';

export type PredictionStatus = 'PENDING' | 'LOCKED' | 'SCORED' | 'VOID';

export interface PredictionRecord {
  id: string;
  matchId: string;
  cycle: number;
  innings: number;
  over: number;
  bucket: PredictionBucket;
  status: PredictionStatus;
  actualRuns: number | null;
  awardedPoints: number | null;
  createdAt: string;
}

export interface UserPredictionsResponse {
  matchId: string;
  currentCycle: number;
  currentInnings: number | null;
  currentOver: number | null;
  currentOverStarted: boolean;
  openOver: number | null;
  predictions: PredictionRecord[];
}

export interface CreatePredictionPayload {
  innings: number;
  over: number;
  bucket: PredictionBucket;
  expectedCycle?: number;
}
