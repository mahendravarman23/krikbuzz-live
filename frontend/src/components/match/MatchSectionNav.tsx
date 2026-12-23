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
  return (
    <nav
      aria-label="Match sections"
      className={`rounded-xl border border-slate-800/90 bg-[#0b1324] px-3 py-2 ${className}`}
    >
      <div className="flex items-center gap-1.5 overflow-x-auto no-scrollbar">
        {SECTIONS.map((section) => (
          <a
            key={section.id}
            href={`#${section.id}`}
            className="inline-flex min-h-[36px] shrink-0 items-center rounded-lg px-3 py-1.5 text-xs font-medium text-slate-300 transition hover:bg-slate-800 hover:text-white focus:outline-none focus:ring-2 focus:ring-teal-400"
          >
            {section.label}
          </a>
        ))}
      </div>
    </nav>
  );
}
