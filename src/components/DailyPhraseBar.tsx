import React, { useEffect, useState } from 'react';
import { Lightbulb, Shuffle } from 'lucide-react';
import { DailyPhraseItem, pickDailyPhrase, pickNextRandomPhrase } from '../core/dailyPhrases';

interface DailyPhraseBarProps {
  routeKey: string;
  enabled: boolean;
}

export function DailyPhraseBar({ routeKey, enabled }: DailyPhraseBarProps) {
  const [phrase, setPhrase] = useState<DailyPhraseItem>(() => pickDailyPhrase(routeKey));

  useEffect(() => {
    setPhrase(pickDailyPhrase(routeKey));
  }, [routeKey]);

  if (!enabled) return null;

  return (
    <div
      className="flex items-center justify-between gap-3 px-3.5 py-2.5 rounded-[16px] bg-[var(--ac-surface)] border border-[var(--ac-border)] text-xs"
      role="region"
      aria-label="Frase diaria"
    >
      <div className="flex items-center gap-2.5 min-w-0">
        <Lightbulb className="w-4 h-4 text-[var(--ac-accent)] shrink-0" />
        <p className="min-w-0 leading-snug text-[var(--ac-ink)]">
          <span className="font-semibold text-[var(--ac-accent)] mr-1.5">{phrase.kindLabel}:</span>
          <span>{phrase.text}</span>
        </p>
      </div>
      <button
        type="button"
        onClick={() => setPhrase((prev) => pickNextRandomPhrase(prev.id))}
        className="ac-btn-secondary px-2.5 py-1.5 text-[11px] font-semibold min-h-[32px] inline-flex items-center gap-1 shrink-0 whitespace-nowrap ac-focus"
        aria-label="Mostrar otra frase, consejo o dato curioso"
      >
        <Shuffle className="w-3 h-3 text-[var(--ac-accent)]" />
        <span>Otra</span>
      </button>
    </div>
  );
}
