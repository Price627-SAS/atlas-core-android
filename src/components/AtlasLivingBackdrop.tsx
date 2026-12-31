import React, { useEffect, useState } from 'react';

/**
 * Subtle hardware-conscious living tonal mesh backdrop.
 * Automatically pauses animation when the browser tab is hidden or under reduced-motion preference.
 */
export function AtlasLivingBackdrop() {
  const [paused, setPaused] = useState<boolean>(() =>
    typeof document !== 'undefined' ? document.hidden : false,
  );

  useEffect(() => {
    if (typeof document === 'undefined') return;
    const onVisibility = () => setPaused(document.hidden);
    document.addEventListener('visibilitychange', onVisibility);
    return () => document.removeEventListener('visibilitychange', onVisibility);
  }, []);

  return (
    <div
      aria-hidden="true"
      data-living-backdrop="true"
      data-motion-paused={paused ? 'true' : 'false'}
      className={`pointer-events-none fixed inset-0 overflow-hidden z-0 ac-living-backdrop ${
        paused ? 'ac-motion-paused' : ''
      }`}
    >
      <div className="ac-mesh-orb ac-mesh-orb-a" />
      <div className="ac-mesh-orb ac-mesh-orb-b" />
      <svg
        className="ac-backdrop-grid w-full h-full"
        viewBox="0 0 1200 900"
        preserveAspectRatio="xMidYMid slice"
        fill="none"
      >
        <circle
          cx="980"
          cy="170"
          r="260"
          stroke="var(--ac-accent)"
          strokeOpacity="0.09"
          strokeWidth="1"
          strokeDasharray="6 10"
        />
        <circle
          cx="980"
          cy="170"
          r="390"
          stroke="var(--ac-accent)"
          strokeOpacity="0.05"
          strokeWidth="1"
        />
        <ellipse
          cx="220"
          cy="760"
          rx="340"
          ry="135"
          transform="rotate(-22 220 760)"
          stroke="var(--ac-accent-secondary, var(--ac-ok))"
          strokeOpacity="0.08"
          strokeWidth="1"
        />
      </svg>
    </div>
  );
}
