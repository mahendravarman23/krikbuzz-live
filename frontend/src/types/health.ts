export interface HealthResponse {
  status: string;
}

export type HealthStatusState = 'loading' | 'connected' | 'error';
