import { apiGet, apiPost } from './apiClient';
import type {
  CreatePredictionPayload,
  PredictionRecord,
  UserPredictionsResponse,
} from '../types/prediction';

export async function submitPrediction(
  matchId: string,
  payload: CreatePredictionPayload,
): Promise<PredictionRecord> {
  return apiPost<PredictionRecord>(
    `/api/matches/${encodeURIComponent(matchId)}/predictions`,
    payload,
  );
}

export async function fetchMyPredictions(
  matchId: string,
  signal?: AbortSignal,
): Promise<UserPredictionsResponse> {
  return apiGet<UserPredictionsResponse>(
    `/api/matches/${encodeURIComponent(matchId)}/predictions/me`,
    signal,
  );
}
