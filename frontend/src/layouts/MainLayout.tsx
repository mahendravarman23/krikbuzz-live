import { LogOut, Radio, RefreshCw, WifiOff } from 'lucide-react';
import type { ReactNode } from 'react';
import { Link, NavLink } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useLiveConnection } from '../context/LiveConnectionContext';

interface MainLayoutProps {
  children: ReactNode;
}

function formatNavbarUpdated(date: Date | null): string {
  if (!date) return '';
  try {
    return date.toLocaleTimeString([], {
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    });
  } catch {
    return '';
  }
}

export function MainLayout({ children }: MainLayoutProps) {
  const { user, isAuthenticated, logout, sessionExpiredMessage } = useAuth();
  const { statusInfo } = useLiveConnection();

  const renderConnectionPill = () => {
    if (!statusInfo) return null;
    const { connectionState, isStale, lastUpdatedAt, onRetry } = statusInfo;
    const updatedLabel = formatNavbarUpdated(lastUpdatedAt);

    let badgeClasses = 'border-[#DCE2D8] bg-[#F6F7F4] text-[#35463D]';
    let dotClasses = 'bg-slate-400';
    let label = 'Connecting...';
    const isOffline = connectionState === 'offline';

    if (isOffline) {
      badgeClasses = 'border-amber-300 bg-amber-50 text-amber-900';
      dotClasses = 'bg-amber-600';
      label = 'OFFLINE — Cached scorecard (not live)';
    } else if (connectionState === 'error') {
      badgeClasses = 'border-rose-300 bg-rose-50 text-rose-900';
      dotClasses = 'bg-rose-600';
      label = 'Disconnected';
    } else if (connectionState === 'reconnecting' || isStale) {
      badgeClasses = 'border-amber-300 bg-amber-50 text-amber-900';
      dotClasses = 'bg-amber-500';
      label = 'Reconnecting...';
    } else if (connectionState === 'live') {
      badgeClasses = 'border-[#BFE3CE] bg-[#EAF6EF] text-[#155F43]';
      dotClasses = 'bg-[#155F43] motion-safe:animate-pulse';
      label = 'Live';
    } else if (connectionState === 'synchronizing') {
      badgeClasses = 'border-[#BFE3CE] bg-[#EAF6EF] text-[#155F43]';
      dotClasses = 'bg-[#155F43]';
      label = 'Synchronizing...';
    }

    return (
      <div
        role="status"
        aria-live="polite"
        className="hidden md:flex items-center gap-2 min-w-0"
      >
        <div
          className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1 text-xs font-semibold ${badgeClasses}`}
        >
          {isOffline ? (
            <WifiOff className="h-3.5 w-3.5 shrink-0 text-amber-700" aria-hidden="true" />
          ) : (
            <span className={`h-2 w-2 shrink-0 rounded-full ${dotClasses}`} aria-hidden="true" />
          )}
          <span className="truncate max-w-[260px]">{label}</span>
          {updatedLabel && !isOffline && (
            <span className="hidden xl:inline text-[11px] font-normal opacity-80">
              · {updatedLabel}
            </span>
          )}
          {isOffline && updatedLabel && (
            <span className="hidden lg:inline text-[11px] font-normal opacity-85">
              · Last updated {updatedLabel}
            </span>
          )}
        </div>
        {(connectionState === 'error' ||
          connectionState === 'reconnecting' ||
          isOffline ||
          isStale) && (
          <button
            type="button"
            onClick={onRetry}
            aria-label="Retry live connection"
            className="inline-flex min-h-[32px] items-center gap-1 rounded-lg border border-[#DCE2D8] bg-white px-2.5 py-1 text-xs font-semibold text-[#17221C] transition hover:bg-[#F1F4EF] focus:outline-none focus:ring-2 focus:ring-[#155F43]"
          >
            <RefreshCw className="h-3.5 w-3.5 text-[#155F43]" aria-hidden="true" />
            <span>Retry</span>
          </button>
        )}
      </div>
    );
  };

  return (
    <div className="min-h-screen bg-[#F6F7F4] text-[#17221C] flex flex-col">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-lg focus:bg-[#155F43] focus:px-4 focus:py-2 focus:text-sm focus:font-semibold focus:text-white focus:outline-none focus:ring-2 focus:ring-[#17221C]"
      >
        Skip to main content
      </a>

      <header className="sticky top-0 z-20 border-b border-[#DCE2D8] bg-white/95 backdrop-blur">
        <div className="mx-auto flex min-h-[60px] sm:h-16 max-w-[1440px] items-center justify-between gap-2 px-3 py-2 sm:px-6 sm:py-0">
          <div className="flex items-center gap-3 min-w-0">
            <Link
              to="/"
              className="flex shrink-0 items-center gap-2 rounded-lg focus:outline-none focus:ring-2 focus:ring-[#155F43]"
            >
              <span className="inline-flex h-8 w-8 items-center justify-center rounded-lg bg-[#155F43] text-white shadow-2xs">
                <Radio className="h-4 w-4" aria-hidden="true" />
              </span>
              <div className="flex flex-col">
                <span className="text-base font-bold tracking-tight text-[#17221C] whitespace-nowrap leading-tight">
                  Krikbuzz Live
                </span>
                <span className="hidden text-[10px] font-medium text-[#5A6B61] sm:block leading-none">
                  AI Match Centre
                </span>
              </div>
            </Link>

            {renderConnectionPill()}
          </div>

          <nav
            aria-label="Main navigation"
            className="flex items-center gap-1.5 sm:gap-2"
          >
            <NavLink
              to="/"
              end
              className={({ isActive }) =>
                `inline-flex min-h-[36px] items-center rounded-lg px-2.5 py-1.5 text-xs font-semibold whitespace-nowrap transition focus:outline-none focus:ring-2 focus:ring-[#155F43] sm:px-3 sm:text-sm ${
                  isActive
                    ? 'bg-[#EAF3EE] text-[#155F43]'
                    : 'text-[#44544B] hover:bg-[#F1F4EF] hover:text-[#17221C]'
                }`
              }
            >
              <span className="sm:hidden">Live</span>
              <span className="hidden sm:inline">Match Centre</span>
            </NavLink>

            {isAuthenticated && user ? (
              <div className="flex items-center gap-1.5 sm:gap-2">
                <div className="flex min-h-[36px] items-center gap-1.5 rounded-lg border border-[#DCE2D8] bg-[#F6F7F4] px-2 py-1 text-xs sm:gap-2 sm:px-2.5 sm:text-sm">
                  <span className="max-w-[76px] truncate font-semibold text-[#17221C] sm:max-w-[130px]">
                    {user.name}
                  </span>
                  <span className="rounded bg-[#155F43]/10 px-1.5 py-0.5 text-[10px] font-bold text-[#155F43]">
                    {user.role}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={logout}
                  aria-label="Logout"
                  className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg border border-[#DCE2D8] bg-white px-2.5 py-1.5 text-xs font-semibold text-[#17221C] transition hover:bg-[#F1F4EF] focus:outline-none focus:ring-2 focus:ring-[#155F43] sm:px-3 sm:text-sm"
                >
                  <LogOut className="h-3.5 w-3.5 text-[#44544B]" aria-hidden="true" />
                  <span className="hidden sm:inline">Logout</span>
                </button>
              </div>
            ) : (
              <>
                <NavLink
                  to="/login"
                  className={({ isActive }) =>
                    `inline-flex min-h-[36px] items-center rounded-lg px-2.5 py-1.5 text-xs font-semibold whitespace-nowrap transition focus:outline-none focus:ring-2 focus:ring-[#155F43] sm:px-3 sm:text-sm ${
                      isActive
                        ? 'bg-[#EAF3EE] text-[#155F43]'
                        : 'text-[#44544B] hover:bg-[#F1F4EF] hover:text-[#17221C]'
                    }`
                  }
                >
                  Login
                </NavLink>
                <NavLink
                  to="/signup"
                  className={({ isActive }) =>
                    `inline-flex min-h-[36px] items-center rounded-lg px-2.5 py-1.5 text-xs font-semibold whitespace-nowrap transition focus:outline-none focus:ring-2 focus:ring-[#155F43] sm:px-3 sm:text-sm ${
                      isActive
                        ? 'bg-[#104933] text-white'
                        : 'bg-[#155F43] text-white hover:bg-[#114D36]'
                    }`
                  }
                >
                  Sign up
                </NavLink>
              </>
            )}
          </nav>
        </div>
      </header>

      <main
        id="main-content"
        className="mx-auto w-full max-w-[1440px] flex-1 px-3 py-3 sm:px-6 sm:py-4"
      >
        {sessionExpiredMessage && (
          <div
            role="status"
            className="mb-4 rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm font-medium text-amber-900"
          >
            {sessionExpiredMessage}
          </div>
        )}
        {children}
      </main>
    </div>
  );
}
