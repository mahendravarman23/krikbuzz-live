import { AlertTriangle, RefreshCw, Wifi, WifiOff } from 'lucide-react';
import type { MatchConnectionState } from '../../hooks/useLiveMatch';

interface ConnectionStatusProps {
  connectionState: MatchConnectionState;
  isStale: boolean;
  lastUpdatedAt: Date | null;
  errorMessage: string | null;
  onRetry: () => void;
}

export function ConnectionStatus({
  connectionState,
  isStale,
  lastUpdatedAt,
  errorMessage,
  onRetry,
}: ConnectionStatusProps) {
  const formattedTime = lastUpdatedAt
    ? lastUpdatedAt.toLocaleTimeString([], {
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
      })
    : null;

  return (
    <div
      aria-live="polite"
      className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-800 bg-[#0b1324] px-4 py-2.5 text-xs sm:text-sm"
    >
      <div className="flex items-center gap-2.5">
        {connectionState === 'live' && !isStale && (
          <>
            <span className="inline-flex items-center gap-1.5 rounded-full bg-teal-500/15 px-2.5 py-0.5 font-semibold text-teal-300 ring-1 ring-teal-500/30">
              <Wifi className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Live</span>
            </span>
            {formattedTime && (
              <span className="text-slate-400">Updated {formattedTime}</span>
            )}
          </>
        )}

        {(connectionState === 'connecting' ||
          connectionState === 'synchronizing') && (
          <span className="inline-flex items-center gap-1.5 font-medium text-slate-300">
            <RefreshCw
              className="h-3.5 w-3.5 animate-spin text-teal-400"
              aria-hidden="true"
            />
            <span>
              {connectionState === 'synchronizing'
                ? 'Synchronizing match stream...'
                : 'Connecting to match centre...'}
            </span>
          </span>
        )}

        {(connectionState === 'reconnecting' || isStale) &&
          connectionState !== 'error' &&
          connectionState !== 'offline' && (
            <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-500/15 px-2.5 py-0.5 font-medium text-amber-200 ring-1 ring-amber-500/30">
              <AlertTriangle className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Reconnecting — showing last confirmed data</span>
            </span>
          )}

        {connectionState === 'offline' && (
          <div className="flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center gap-1.5 rounded-full bg-slate-800 px-2.5 py-0.5 font-semibold text-amber-200 ring-1 ring-amber-500/40">
              <WifiOff className="h-3.5 w-3.5 text-amber-300" aria-hidden="true" />
              <span>OFFLINE — Cached scorecard (not live)</span>
            </span>
            {formattedTime && (
              <span className="text-slate-400">Last updated {formattedTime}</span>
            )}
          </div>
        )}

        {connectionState === 'error' && (
          <span className="inline-flex items-center gap-1.5 font-medium text-rose-300">
            <WifiOff className="h-3.5 w-3.5" aria-hidden="true" />
            <span>{errorMessage ?? 'Unable to connect to backend'}</span>
          </span>
        )}
      </div>

      {(connectionState === 'error' ||
        connectionState === 'reconnecting' ||
        connectionState === 'offline' ||
        isStale) && (
        <button
          type="button"
          onClick={onRetry}
          className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1 text-xs font-medium text-slate-100 transition hover:bg-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-400"
        >
          <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
          <span>Retry</span>
        </button>
      )}
    </div>
  );
}
