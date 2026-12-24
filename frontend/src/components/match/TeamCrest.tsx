interface TeamCrestProps {
  shortName: string;
  size?: 'sm' | 'md';
}

export function TeamCrest({ shortName, size = 'md' }: TeamCrestProps) {
  const code = shortName.toUpperCase();
  const isMum = code === 'MUM';
  const dim = size === 'sm' ? 'h-7 w-7' : 'h-10 w-10';

  if (isMum) {
    return (
      <svg
        viewBox="0 0 40 40"
        aria-hidden="true"
        className={`${dim} shrink-0 drop-shadow-sm`}
      >
        <path
          d="M20 3L34 8.5V19.5C34 28.2 27.9 34.8 20 37.5C12.1 34.8 6 28.2 6 19.5V8.5L20 3Z"
          fill="#1E3A8A"
          stroke="#FBBF24"
          strokeWidth="2"
        />
        <path d="M13 25L16.5 14L20 20.5L23.5 14L27 25" stroke="#FBBF24" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" fill="none" />
      </svg>
    );
  }

  return (
    <svg
      viewBox="0 0 40 40"
      aria-hidden="true"
      className={`${dim} shrink-0 drop-shadow-sm`}
    >
      <circle cx="20" cy="20" r="16.5" fill="#155F43" stroke="#A7F3D0" strokeWidth="2" />
      <path
        d="M22 9L13 21.5H20L18 31L27 18.5H20L22 9Z"
        fill="#ECFDF5"
      />
    </svg>
  );
}
