import { useEffect, useState } from 'react';

interface MatchSectionNavProps {
  className?: string;
}

const SECTIONS = [
  { id: 'scorecard', label: 'Scorecard' },
  { id: 'commentary', label: 'Commentary' },
  { id: 'predictions', label: 'Predictions' },
  { id: 'leaderboard', label: 'Leaderboard' },
  { id: 'fan-chat', label: 'Fan Chat' },
  { id: 'ask-match', label: 'Ask the Match' },
];

export function MatchSectionNav({ className = '' }: MatchSectionNavProps) {
  const [activeId, setActiveId] = useState<string>('scorecard');

  useEffect(() => {
    const syncHash = () => {
      const hash = window.location.hash.replace('#', '');
      if (hash && SECTIONS.some((s) => s.id === hash)) {
        setActiveId(hash);
      }
    };
    syncHash();
    window.addEventListener('hashchange', syncHash);
    return () => window.removeEventListener('hashchange', syncHash);
  }, []);

  return (
    <nav
      aria-label="Match sections"
      className={`lg:hidden rounded-xl border border-[#DCE2D8] bg-white px-2.5 py-2 shadow-2xs ${className}`}
    >
      <div className="flex items-center gap-1.5 overflow-x-auto no-scrollbar">
        {SECTIONS.map((section) => {
          const isActive = activeId === section.id;
          return (
            <a
              key={section.id}
              href={`#${section.id}`}
              onClick={() => setActiveId(section.id)}
              aria-current={isActive ? 'location' : undefined}
              className={`inline-flex min-h-[36px] shrink-0 items-center rounded-lg px-3 py-1.5 text-xs font-semibold transition focus:outline-none focus:ring-2 focus:ring-[#155F43] ${
                isActive
                  ? 'bg-[#155F43] text-white'
                  : 'text-[#35463D] hover:bg-[#EAF3EE] hover:text-[#155F43]'
              }`}
            >
              {section.label}
            </a>
          );
        })}
      </div>
    </nav>
  );
}
