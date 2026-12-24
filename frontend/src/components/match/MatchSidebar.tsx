import {
  Activity,
  BarChart3,
  HelpCircle,
  MessageSquare,
  Radio,
  Target,
  Trophy,
} from 'lucide-react';
import { useEffect, useState } from 'react';

const SIDEBAR_ITEMS = [
  { id: 'match-centre-top', label: 'Match Centre', icon: Radio },
  { id: 'scorecard', label: 'Scorecard', icon: BarChart3 },
  { id: 'commentary', label: 'Commentary', icon: Activity },
  { id: 'predictions', label: 'Predictions', icon: Target },
  { id: 'leaderboard', label: 'Leaderboard', icon: Trophy },
  { id: 'fan-chat', label: 'Fan Chat', icon: MessageSquare },
  { id: 'ask-match', label: 'Ask the Match', icon: HelpCircle },
];

export function MatchSidebar() {
  const [activeId, setActiveId] = useState<string>('match-centre-top');

  useEffect(() => {
    const syncHash = () => {
      const hash = window.location.hash.replace('#', '');
      if (hash && SIDEBAR_ITEMS.some((item) => item.id === hash)) {
        setActiveId(hash);
      }
    };
    syncHash();
    window.addEventListener('hashchange', syncHash);

    if (typeof IntersectionObserver === 'undefined') {
      return () => window.removeEventListener('hashchange', syncHash);
    }

    const observer = new IntersectionObserver(
      (entries) => {
        const visible = entries
          .filter((entry) => entry.isIntersecting)
          .sort((a, b) => a.boundingClientRect.top - b.boundingClientRect.top);
        if (visible.length > 0 && visible[0].target.id) {
          setActiveId(visible[0].target.id);
        }
      },
      { rootMargin: '-20% 0px -65% 0px', threshold: 0 },
    );

    SIDEBAR_ITEMS.forEach((item) => {
      const el = document.getElementById(item.id);
      if (el) observer.observe(el);
    });

    return () => {
      window.removeEventListener('hashchange', syncHash);
      observer.disconnect();
    };
  }, []);

  return (
    <aside
      aria-label="Match Centre sidebar"
      className="hidden lg:block lg:w-52 lg:shrink-0"
    >
      <div className="sticky top-20 rounded-xl border border-[#DCE2D8] bg-white p-2.5 shadow-2xs">
        <p className="px-2.5 pb-1.5 text-[11px] font-semibold uppercase tracking-wider text-[#5A6B61]">
          Sections
        </p>
        <nav aria-label="Match sections sidebar" className="space-y-0.5">
          {SIDEBAR_ITEMS.map((item) => {
            const Icon = item.icon;
            const isActive = activeId === item.id;
            return (
              <a
                key={item.id}
                href={`#${item.id}`}
                onClick={() => setActiveId(item.id)}
                aria-current={isActive ? 'location' : undefined}
                className={`flex min-h-[38px] items-center gap-2.5 rounded-lg border-l-2 px-2.5 py-1.5 text-sm transition focus:outline-none focus:ring-2 focus:ring-[#155F43] ${
                  isActive
                    ? 'border-[#155F43] bg-[#EAF3EE] font-semibold text-[#155F43]'
                    : 'border-transparent font-medium text-[#35463D] hover:bg-[#F1F5F2] hover:text-[#155F43]'
                }`}
              >
                <Icon
                  className={`h-4 w-4 shrink-0 ${
                    isActive ? 'text-[#155F43]' : 'text-[#5A6B61]'
                  }`}
                  aria-hidden="true"
                />
                <span>{item.label}</span>
              </a>
            );
          })}
        </nav>
      </div>
    </aside>
  );
}
