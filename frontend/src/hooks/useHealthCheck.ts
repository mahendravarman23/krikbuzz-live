import { useCallback, useEffect, useState } from 'react';
import { fetchHealthStatus } from '../services/healthService';
import type { HealthStatusState } from '../types/health';

export interface UseHealthCheckResult {
  status: HealthStatusState;
  backendLabel: string;
  errorMessage: string | null;
  retry: () => void;
}

/**
 * Polls GET /api/health on mount and exposes loading, connected, and error states.
 */
export function useHealthCheck(): UseHealthCheckResult {
  const [status, setStatus] = useState<HealthStatusState>('loading');
  const [backendLabel, setBackendLabel] = useState<string>('Checking connection...');
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [attempt, setAttempt] = useState<number>(0);

  const retry = useCallback(() => {
    setAttempt((prev) => prev + 1);
  }, []);

  useEffect(() => {
    const controller = new AbortController();

    async function check() {
      setStatus('loading');
      setErrorMessage(null);
      setBackendLabel('Checking backend health...');

      try {
        const data = await fetchHealthStatus(controller.signal);
        if (data.status === 'ok') {
          setStatus('connected');
          setBackendLabel('Connected (status: ok)');
        } else {
          setStatus('error');
          setBackendLabel('Unexpected response');
          setErrorMessage(`Expected status "ok", received "${data.status}"`);
        }
      } catch (err) {
        if (controller.signal.aborted) {
          return;
        }
        const message =
          err instanceof Error ? err.message : 'Unable to reach backend server';
        setStatus('error');
        setBackendLabel('Disconnected');
        setErrorMessage(message);
      }
    }

    void check();

    return () => {
      controller.abort();
    };
  }, [attempt]);

  return { status, backendLabel, errorMessage, retry };
}
