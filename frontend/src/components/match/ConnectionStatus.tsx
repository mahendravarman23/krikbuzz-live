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
      className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#DCE2D8] bg-white px-4 py-2.5 text-xs shadow-xs sm:text-sm"
    >
      <div className="flex items-center gap-2.5">
        {connectionState === 'live' && !isStale && (
          <>
            <span className="inline-flex items-center gap-1.5 rounded-full bg-[#EAF3EE] px-2.5 py-0.5 font-semibold text-[#155F43] ring-1 ring-[#155F43]/25">
              <Wifi className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Live</span>
            </span>
            {formattedTime && (
              <span className="text-[#5A6B61]">Updated {formattedTime}</span>
            )}
          </>
        )}

        {(connectionState === 'connecting' ||
          connectionState === 'synchronizing') && (
          <span className="inline-flex items-center gap-1.5 font-medium text-[#35463D]">
            <RefreshCw
              className="h-3.5 w-3.5 animate-spin text-[#155F43]"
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
            <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-50 px-2.5 py-0.5 font-semibold text-amber-800 ring-1 ring-amber-300">
              <AlertTriangle className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Reconnecting — showing last confirmed data</span>
            </span>
          )}

        {connectionState === 'offline' && (
          <div className="flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-50 px-2.5 py-0.5 font-semibold text-amber-900 ring-1 ring-amber-300">
              <WifiOff className="h-3.5 w-3.5 text-amber-700" aria-hidden="true" />
              <span>OFFLINE — Cached scorecard (not live)</span>
            </span>
            {formattedTime && (
              <span className="text-[#5A6B61]">Last updated {formattedTime}</span>
            )}
          </div>
        )}

        {connectionState === 'error' && (
          <span className="inline-flex items-center gap-1.5 font-semibold text-rose-700">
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
          className="inline-flex items-center gap-1.5 rounded-lg border border-[#DCE2D8] bg-[#F6F7F4] px-3 py-1 text-xs font-semibold text-[#17221C] transition hover:bg-[#EAECE6] focus:outline-none focus:ring-2 focus:ring-[#155F43]"
        >
          <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
          <span>Retry</span>
        </button>
      )}
    </div>
  );
}
