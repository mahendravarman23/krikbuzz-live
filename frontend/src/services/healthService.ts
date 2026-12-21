import { apiGet } from './apiClient';
import type { HealthResponse } from '../types/health';

/**
 * Fetches backend health status from GET /api/health.
 */
export async function fetchHealthStatus(signal?: AbortSignal): Promise<HealthResponse> {
  return apiGet<HealthResponse>('/api/health', signal);
}
