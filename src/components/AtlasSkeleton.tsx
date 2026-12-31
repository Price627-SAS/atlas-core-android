import React from 'react';

export function AtlasSkeleton({
  rows = 3,
  className = '',
}: {
  rows?: number;
  className?: string;
}) {
  return (
    <div className={`space-y-3 ${className}`} role="status" aria-label="Cargando comprobación">
      {Array.from({ length: rows }).map((_, idx) => (
        <div
          key={idx}
          className="ac-skeleton-bar rounded-[18px] border border-[var(--ac-border)] p-4 flex items-center justify-between gap-4"
        >
          <div className="space-y-2 flex-1">
            <div className="h-3.5 w-2/5 rounded-full bg-[var(--ac-surface-2)]" />
            <div className="h-2.5 w-4/5 rounded-full bg-[var(--ac-surface-2)] opacity-70" />
          </div>
          <div className="h-7 w-20 rounded-xl bg-[var(--ac-surface-2)] shrink-0" />
        </div>
      ))}
    </div>
  );
}
