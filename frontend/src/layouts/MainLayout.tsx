import { LogOut, Radio } from 'lucide-react';
import type { ReactNode } from 'react';
import { Link, NavLink } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

interface MainLayoutProps {
  children: ReactNode;
}

export function MainLayout({ children }: MainLayoutProps) {
  const { user, isAuthenticated, logout, sessionExpiredMessage } = useAuth();

  return (
    <div className="min-h-screen bg-[#060b16] text-slate-100 flex flex-col">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-lg focus:bg-teal-400 focus:px-4 focus:py-2 focus:text-sm focus:font-semibold focus:text-slate-950 focus:outline-none focus:ring-2 focus:ring-white"
      >
        Skip to main content
      </a>
      <header className="sticky top-0 z-20 border-b border-slate-800/90 bg-[#060b16]/95 backdrop-blur">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-2 px-3 py-2.5 sm:px-6 sm:py-3.5">
          <Link
            to="/"
            className="flex shrink-0 items-center gap-2 rounded-lg focus:outline-none focus:ring-2 focus:ring-teal-400"
          >
            <span className="inline-flex h-8 w-8 items-center justify-center rounded-lg bg-teal-500/15 text-teal-300 ring-1 ring-teal-500/30 sm:h-9 sm:w-9">
              <Radio className="h-4 w-4 sm:h-5 sm:w-5" aria-hidden="true" />
            </span>
            <span className="text-base font-bold tracking-tight text-white whitespace-nowrap sm:text-lg">
              Krikbuzz Live
            </span>
          </Link>

          <nav
            aria-label="Main navigation"
            className="flex items-center gap-1.5 sm:gap-2.5"
          >
            <NavLink
              to="/"
              end
              className={({ isActive }) =>
                `rounded-lg px-2.5 py-1.5 text-xs font-medium whitespace-nowrap transition focus:outline-none focus:ring-2 focus:ring-teal-400 sm:px-3 sm:text-sm ${
                  isActive
                    ? 'bg-slate-800 text-white'
                    : 'text-slate-300 hover:text-white'
                }`
              }
            >
              <span className="sm:hidden">Live</span>
              <span className="hidden sm:inline">Match Centre</span>
            </NavLink>

            {isAuthenticated && user ? (
              <div className="flex items-center gap-1.5 sm:gap-2.5">
                <div className="flex items-center gap-1.5 rounded-lg border border-slate-800 bg-[#0b1324] px-2 py-1 text-xs sm:gap-2 sm:px-3 sm:py-1.5 sm:text-sm">
                  <span className="max-w-[76px] truncate font-medium text-slate-100 sm:max-w-[140px]">
                    {user.name}
                  </span>
                  <span className="rounded bg-teal-500/15 px-1.5 py-0.5 text-[10px] font-semibold text-teal-300 sm:text-xs">
                    {user.role}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={logout}
                  aria-label="Logout"
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-800 px-2.5 py-1.5 text-xs font-medium text-slate-100 transition hover:bg-slate-700 focus:outline-none focus:ring-2 focus:ring-teal-400 sm:px-3 sm:text-sm"
                >
                  <LogOut className="h-3.5 w-3.5 sm:h-4 sm:w-4" aria-hidden="true" />
                  <span className="hidden sm:inline">Logout</span>
                </button>
              </div>
            ) : (
              <>
                <NavLink
                  to="/login"
                  className={({ isActive }) =>
                    `rounded-lg px-2.5 py-1.5 text-xs font-medium whitespace-nowrap transition focus:outline-none focus:ring-2 focus:ring-teal-400 sm:px-3 sm:text-sm ${
                      isActive
                        ? 'bg-slate-800 text-white'
                        : 'text-slate-300 hover:text-white'
                    }`
                  }
                >
                  Login
                </NavLink>
                <NavLink
                  to="/signup"
                  className={({ isActive }) =>
                    `rounded-lg px-2.5 py-1.5 text-xs font-medium whitespace-nowrap transition focus:outline-none focus:ring-2 focus:ring-teal-400 sm:px-3 sm:text-sm ${
                      isActive
                        ? 'bg-teal-500 text-slate-950'
                        : 'bg-teal-500/15 text-teal-300 hover:bg-teal-500/25'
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

      <main id="main-content" className="mx-auto w-full max-w-7xl flex-1 px-3 py-4 sm:px-6 sm:py-6">
        {sessionExpiredMessage && (
          <div
            role="status"
            className="mb-5 rounded-lg border border-amber-500/40 bg-amber-500/10 px-4 py-3 text-sm text-amber-200"
          >
            {sessionExpiredMessage}
          </div>
        )}
        {children}
      </main>
    </div>
  );
}
