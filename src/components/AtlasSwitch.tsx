import React from 'react';
import { Check } from 'lucide-react';

interface AtlasSwitchProps {
  checked: boolean;
  onChange: (checked: boolean) => void;
  label?: string;
  description?: string;
  disabled?: boolean;
  id?: string;
}

/**
 * Material You styled pill switch used consistently across Atlas Core v4.2.9.
 * Matches Android AtlasSwitch composable: explicit thumb check icon when active
 * and strong outline when off.
 */
export function AtlasSwitch({
  checked,
  onChange,
  label,
  description,
  disabled = false,
  id,
}: AtlasSwitchProps) {
  const control = (
    <button
      id={id}
      type="button"
      role="switch"
      aria-checked={checked}
      disabled={disabled}
      onClick={() => onChange(!checked)}
      className={`relative inline-flex h-8 w-[52px] shrink-0 items-center rounded-full border-2 transition-all duration-200 ac-focus ${
        disabled ? 'opacity-45 cursor-not-allowed' : 'cursor-pointer'
      } ${
        checked
          ? 'bg-[var(--ac-accent)] border-[var(--ac-accent)]'
          : 'bg-[var(--ac-surface-2)] border-[var(--ac-border-strong)]'
      }`}
    >
      <span
        className={`inline-flex items-center justify-center rounded-full shadow-sm transition-all duration-200 ${
          checked
            ? 'h-6 w-6 translate-x-[22px] bg-[var(--ac-accent-ink)] text-[var(--ac-accent)]'
            : 'h-4 w-4 translate-x-1.5 bg-[var(--ac-ink-muted)] text-transparent'
        }`}
      >
        {checked && <Check className="w-3.5 h-3.5 stroke-[3]" aria-hidden="true" />}
      </span>
    </button>
  );

  if (!label && !description) return control;

  return (
    <div className="flex items-center justify-between gap-3 py-1">
      <div className="min-w-0">
        {label && (
          <label
            htmlFor={id}
            onClick={() => !disabled && onChange(!checked)}
            className="text-xs font-medium text-[var(--ac-ink)] cursor-pointer block leading-snug"
          >
            {label}
          </label>
        )}
        {description && (
          <p className="text-[11px] text-[var(--ac-ink-muted)] leading-snug mt-0.5">{description}</p>
        )}
      </div>
      {control}
    </div>
  );
}
