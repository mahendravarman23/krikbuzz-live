import { Activity, AlertCircle, CheckCircle2, RefreshCw } from 'lucide-react';
import type { HealthStatusState } from '../types/health';

interface HealthStatusCardProps {
  status: HealthStatusState;
  backendLabel: string;
  errorMessage: string | null;
  onRetry: () => void;
}

export function HealthStatusCard({
  status,
  backendLabel,
  errorMessage,
  onRetry,
}: HealthStatusCardProps) {
  return (
    <section
      aria-label="Backend connectivity status"
      className="w-full rounded-2xl border border-slate-800 bg-slate-900/80 p-6 shadow-xl backdrop-blur"
    >
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-start gap-3">
          {status === 'loading' && (
            <Activity
              className="mt-0.5 h-6 w-6 animate-pulse text-amber-400"
              aria-hidden="true"
            />
          )}
          {status === 'connected' && (
            <CheckCircle2
              className="mt-0.5 h-6 w-6 text-emerald-400"
              aria-hidden="true"
            />
          )}
          {status === 'error' && (
            <AlertCircle
              className="mt-0.5 h-6 w-6 text-rose-400"
              aria-hidden="true"
            />
          )}

          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-400">
              Backend Health (GET /api/health)
            </p>
            <p className="mt-1 text-base font-medium text-slate-100">
              {backendLabel}
            </p>
            {status === 'error' && errorMessage && (
              <p className="mt-1 text-sm text-rose-300" role="alert">
                {errorMessage}
              </p>
            )}
          </div>
        </div>

        <button
          type="button"
          onClick={onRetry}
          disabled={status === 'loading'}
          className="inline-flex items-center justify-center gap-2 rounded-lg border border-slate-700 bg-slate-800 px-4 py-2 text-sm font-medium text-slate-100 transition hover:border-slate-600 hover:bg-slate-700 disabled:cursor-not-allowed disabled:opacity-50"
        >
          <RefreshCw
            className={`h-4 w-4 ${status === 'loading' ? 'animate-spin' : ''}`}
            aria-hidden="true"
          />
          <span>Retry</span>
        </button>
      </div>
    </section>
  );
}
