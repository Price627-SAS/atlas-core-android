import React from 'react';

interface LilithAvatarProps {
  size?: 'sm' | 'md' | 'lg';
  listening?: boolean;
}

export function LilithAvatar({ size = 'lg', listening = false }: LilithAvatarProps) {
  const dim =
    size === 'sm'
      ? 'w-11 h-11 rounded-[14px]'
      : size === 'md'
        ? 'w-16 h-16 rounded-[20px]'
        : 'w-20 h-20 sm:w-24 sm:h-24 rounded-[26px]';

  return (
    <div
      className={`relative ${dim} shrink-0 flex items-center justify-center overflow-hidden border transition-all ${
        listening
          ? 'border-[#00E5FF] shadow-[0_0_24px_rgba(0,229,255,0.45)] animate-pulse'
          : 'border-[var(--ac-border-strong)] shadow-[0_8px_28px_rgba(0,229,255,0.16)]'
      }`}
      style={{
        background:
          'radial-gradient(circle at 28% 22%, rgba(0, 229, 255, 0.30), rgba(14, 21, 32, 0.98) 62%, rgba(52, 211, 153, 0.24) 100%)',
      }}
      aria-hidden="true"
    >
      <svg viewBox="0 0 96 96" className="w-full h-full" fill="none">
        <defs>
          <linearGradient id="lilithOrbGrad" x1="14" y1="12" x2="84" y2="86" gradientUnits="userSpaceOnUse">
            <stop stopColor="#00E5FF" />
            <stop offset="1" stopColor="#34D399" />
          </linearGradient>
          <linearGradient id="lilithVisorGrad" x1="28" y1="30" x2="68" y2="66" gradientUnits="userSpaceOnUse">
            <stop stopColor="#0C2434" />
            <stop offset="1" stopColor="#07131D" />
          </linearGradient>
        </defs>

        {/* Orbital precision rings */}
        <circle cx="48" cy="48" r="41" stroke="url(#lilithOrbGrad)" strokeOpacity="0.26" strokeWidth="1.2" strokeDasharray="5 4" />
        <circle cx="48" cy="48" r="33" stroke="url(#lilithOrbGrad)" strokeOpacity="0.48" strokeWidth="1.5" />

        {/* Subtle shoulder silhouette */}
        <path
          d="M21 82C23.5 67 33.5 60 48 60C62.5 60 72.5 67 75 82"
          stroke="url(#lilithOrbGrad)"
          strokeWidth="2.4"
          strokeLinecap="round"
          fill="rgba(0, 229, 255, 0.08)"
        />

        {/* Expressive vector crest & visor */}
        <path
          d="M48 21C36.2 21 28.5 29.8 28.5 41.8C28.5 52.8 36.2 60.5 48 60.5C59.8 60.5 67.5 52.8 67.5 41.8C67.5 29.8 59.8 21 48 21Z"
          fill="url(#lilithVisorGrad)"
          stroke="url(#lilithOrbGrad)"
          strokeWidth="2.2"
        />
        <path
          d="M32 34C36.5 27.5 42 25 48 25C54 25 59.5 27.5 64 34"
          stroke="url(#lilithOrbGrad)"
          strokeWidth="2"
          strokeLinecap="round"
        />

        {/* Optical luminous eyes */}
        <ellipse cx="39.5" cy="43" rx="3.2" ry="3.8" fill="#00E5FF" />
        <ellipse cx="56.5" cy="43" rx="3.2" ry="3.8" fill="#34D399" />
        <circle cx="38.6" cy="41.8" r="1.1" fill="#FFFFFF" fillOpacity="0.9" />
        <circle cx="55.6" cy="41.8" r="1.1" fill="#FFFFFF" fillOpacity="0.9" />

        {/* Friendly minimalist smile wave */}
        <path
          d="M42.5 51.5C45 53.8 51 53.8 53.5 51.5"
          stroke="url(#lilithOrbGrad)"
          strokeWidth="2.2"
          strokeLinecap="round"
        />

        {/* Crown diamond spark */}
        <path d="M48 12L51.8 17.5L48 22.8L44.2 17.5L48 12Z" fill="url(#lilithOrbGrad)" />
      </svg>
    </div>
  );
}
