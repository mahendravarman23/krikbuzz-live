import { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import {
  fetchMyPredictions,
  submitPrediction,
} from '../services/predictionService';
import type {
  CreatePredictionPayload,
  PredictionRecord,
  UserPredictionsResponse,
} from '../types/prediction';

export interface UsePredictionsResult {
  data: UserPredictionsResponse | null;
  predictions: PredictionRecord[];
  isLoading: boolean;
  isSubmitting: boolean;
  error: string | null;
  submitError: string | null;
  submit: (payload: CreatePredictionPayload) => Promise<boolean>;
  refresh: () => Promise<void>;
}

export function usePredictions(matchId: string): UsePredictionsResult {
  const { isAuthenticated } = useAuth();
  const [data, setData] = useState<UserPredictionsResponse | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(false);
  const [isSubmitting, setIsSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    if (!isAuthenticated) {
      setData(null);
      setError(null);
      return;
    }
    setIsLoading(true);
    setError(null);
    try {
      const response = await fetchMyPredictions(matchId);
      if (Array.isArray(response?.predictions)) {
        setData(response);
      }
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Unable to load predictions.',
      );
    } finally {
      setIsLoading(false);
    }
  }, [matchId, isAuthenticated]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const submit = useCallback(
    async (payload: CreatePredictionPayload): Promise<boolean> => {
      if (isSubmitting) {
        return false;
      }
      setIsSubmitting(true);
      setSubmitError(null);
      try {
        const created = await submitPrediction(matchId, payload);
        setData((prev) =>
          prev
            ? {
                ...prev,
                predictions: [created, ...prev.predictions],
              }
            : prev,
        );
        return true;
      } catch (err) {
        setSubmitError(
          err instanceof Error ? err.message : 'Failed to submit prediction.',
        );
        await refresh();
        return false;
      } finally {
        setIsSubmitting(false);
      }
    },
    [matchId, isSubmitting, refresh],
  );

  return {
    data,
    predictions: data?.predictions ?? [],
    isLoading,
    isSubmitting,
    error,
    submitError,
    submit,
    refresh,
  };
}
