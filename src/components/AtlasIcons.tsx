import React from 'react';
import { resolveLauncherIcon } from '../core/launcherIcons';

export interface AtlasIconProps {
  className?: string;
  active?: boolean;
}

/**
 * Brand-new Atlas Core v4.4.1 Orbital Core emblem.
 * Central orb ring + energetic nucleus + tilted (-28deg) orbital path & satellite node.
 */
export function AtlasMark({
  variantId,
  size = 32,
  className = '',
}: {
  variantId?: string;
  size?: number;
  className?: string;
}) {
  const icon = resolveLauncherIcon(variantId);
  const gradId = `ac-orb-${icon.id}`;
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 64 64"
      fill="none"
      aria-hidden="true"
      className={`shrink-0 ${className}`}
    >
      <defs>
        <linearGradient id={gradId} x1="0" y1="0" x2="64" y2="64" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor={icon.bgHex} />
          <stop offset="100%" stopColor={icon.accentHex} stopOpacity="0.24" />
        </linearGradient>
      </defs>
      <rect width="64" height="64" rx="18" fill={icon.bgHex} />
      <rect width="64" height="64" rx="18" fill={`url(#${gradId})`} />
      <path
        d="M16 24 A20 20 0 0 1 42 16"
        stroke={icon.accentHex}
        strokeWidth="2.2"
        strokeOpacity="0.55"
        strokeLinecap="round"
      />
      <path
        d="M48 40 A20 20 0 0 1 22 48"
        stroke={icon.accentHex}
        strokeWidth="2.2"
        strokeOpacity="0.55"
        strokeLinecap="round"
      />
      <circle cx="32" cy="32" r="9.6" stroke={icon.fgHex} strokeWidth="3.8" />
      <circle cx="32" cy="32" r="4.3" fill={icon.accentHex} />
      <g transform="rotate(-28 32 32)">
        <path
          d="M8.5 30 A23.5 9.2 0 1 1 55.2 30.6 A23.5 9.2 0 0 1 15.5 38.8"
          stroke={icon.fgHex}
          strokeWidth="3.4"
          strokeLinecap="round"
        />
        <circle cx="53" cy="27" r="3.8" fill={icon.accentHex} />
        <circle cx="53" cy="27" r="1.5" fill={icon.fgHex} />
      </g>
    </svg>
  );
}

/* Unified custom rounded expressive dual-tone icon family (24x24 viewBox) */

export function AtlasHomeIcon({ className = 'w-5 h-5', active = false }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <circle cx="12" cy="12" r="4.2" fill="currentColor" fillOpacity={active ? 0.25 : 0.14} stroke="currentColor" strokeWidth="1.9" />
      <circle cx="12" cy="12" r="1.7" fill="currentColor" />
      <path
        d="M4.5 14.5C3.5 10.2 6.8 5.2 12 4.5C15.5 4 18.7 5.8 19.9 8.8M19.5 13.8C18.3 17.6 14.6 19.9 10.4 19.4"
        stroke="currentColor"
        strokeWidth="1.85"
        strokeLinecap="round"
      />
      <circle cx="19.5" cy="9.2" r="1.6" fill="currentColor" />
    </svg>
  );
}

export function AtlasCleanIcon({ className = 'w-5 h-5', active = false }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <path
        d="M5 13.5L13.5 5L19 10.5L10.5 19H6.5L5 17.5V13.5Z"
        fill="currentColor"
        fillOpacity={active ? 0.24 : 0.12}
        stroke="currentColor"
        strokeWidth="1.85"
        strokeLinejoin="round"
      />
      <path d="M10.5 8L16 13.5" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
      <path d="M14 19H20" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" />
      <circle cx="18.5" cy="5.5" r="1.4" fill="currentColor" />
    </svg>
  );
}

export function AtlasGamesIcon({ className = 'w-5 h-5', active = false }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <path
        d="M6.8 8.5H17.2C19.6 8.5 21 10.7 20.6 13.6L20 16.5C19.6 18.1 17.8 18.8 16.5 17.8L14.6 16.2H9.4L7.5 17.8C6.2 18.8 4.4 18.1 4 16.5L3.4 13.6C3 10.7 4.4 8.5 6.8 8.5Z"
        fill="currentColor"
        fillOpacity={active ? 0.24 : 0.12}
        stroke="currentColor"
        strokeWidth="1.85"
        strokeLinejoin="round"
      />
      <path d="M8.5 11.2V14.2M7 12.7H10" stroke="currentColor" strokeWidth="1.85" strokeLinecap="round" />
      <circle cx="15.3" cy="11.8" r="1.15" fill="currentColor" />
      <circle cx="17.3" cy="13.5" r="1.15" fill="currentColor" />
    </svg>
  );
}

export function AtlasSystemIcon({ className = 'w-5 h-5', active = false }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <rect
        x="4"
        y="4"
        width="16"
        height="16"
        rx="6"
        fill="currentColor"
        fillOpacity={active ? 0.22 : 0.10}
        stroke="currentColor"
        strokeWidth="1.85"
      />
      <path d="M8 9.5H16M8 14.5H16" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
      <circle cx="10.5" cy="9.5" r="1.8" fill="var(--ac-surface, #101722)" stroke="currentColor" strokeWidth="1.8" />
      <circle cx="14" cy="14.5" r="1.8" fill="var(--ac-surface, #101722)" stroke="currentColor" strokeWidth="1.8" />
    </svg>
  );
}

export function AtlasCatalogIcon({ className = 'w-5 h-5', active = false }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <rect x="4" y="4" width="7" height="7" rx="2.5" fill="currentColor" fillOpacity={active ? 0.28 : 0.14} stroke="currentColor" strokeWidth="1.85" />
      <rect x="13" y="4" width="7" height="7" rx="3.5" stroke="currentColor" strokeWidth="1.85" />
      <rect x="4" y="13" width="7" height="7" rx="2.5" stroke="currentColor" strokeWidth="1.85" />
      <path d="M16.5 13.5V19.5M13.5 16.5H19.5" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" />
    </svg>
  );
}

export function AtlasJournalIcon({ className = 'w-5 h-5', active = false }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <path
        d="M6.5 4.5H16.5C17.9 4.5 19 5.6 19 7V18C19 19.1 18.1 20 17 20H7C5.9 20 5 19.1 5 18V6C5 5.2 5.7 4.5 6.5 4.5Z"
        fill="currentColor"
        fillOpacity={active ? 0.22 : 0.11}
        stroke="currentColor"
        strokeWidth="1.85"
      />
      <path d="M9 9.5H15M9 13H13.5" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
      <circle cx="15" cy="16" r="1.4" fill="currentColor" />
    </svg>
  );
}

export function AtlasRamIcon({ className = 'w-5 h-5' }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <rect x="4.5" y="6.5" width="15" height="11" rx="3.5" fill="currentColor" fillOpacity="0.14" stroke="currentColor" strokeWidth="1.85" />
      <path d="M8.5 10V14M12 9.5V14.5M15.5 10V14" stroke="currentColor" strokeWidth="1.85" strokeLinecap="round" />
      <path d="M8 4.2V6.5M12 4.2V6.5M16 4.2V6.5M8 17.5V19.8M12 17.5V19.8M16 17.5V19.8" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" />
    </svg>
  );
}

export function AtlasDisplayIcon({ className = 'w-5 h-5' }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <rect x="3.5" y="5" width="17" height="12" rx="3.5" fill="currentColor" fillOpacity="0.13" stroke="currentColor" strokeWidth="1.85" />
      <path d="M8.5 19.5H15.5M12 17V19.5" stroke="currentColor" strokeWidth="1.85" strokeLinecap="round" />
      <path d="M8 11.5L10.8 8.7L13.2 11.1L16 8.3" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

export function AtlasNetworkIcon({ className = 'w-5 h-5' }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <circle cx="12" cy="17.5" r="2" fill="currentColor" />
      <path d="M8.2 14C10.3 12 13.7 12 15.8 14" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" />
      <path d="M5 10.5C8.9 7 15.1 7 19 10.5" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" />
      <circle cx="18.5" cy="6" r="2" fill="currentColor" fillOpacity="0.25" stroke="currentColor" strokeWidth="1.6" />
    </svg>
  );
}

export function AtlasBatteryIcon({ className = 'w-5 h-5' }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <rect x="5" y="6.5" width="13.5" height="11" rx="3.5" fill="currentColor" fillOpacity="0.14" stroke="currentColor" strokeWidth="1.85" />
      <path d="M20 10V14" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" />
      <path d="M12.3 9L9.8 12.2H12.4L11.2 15L14 11.8H11.4L12.3 9Z" fill="currentColor" />
    </svg>
  );
}

export function AtlasThermalIcon({ className = 'w-5 h-5' }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <path
        d="M14 14.3V6C14 4.9 13.1 4 12 4C10.9 4 10 4.9 10 6V14.3C8.8 15 8 16.3 8 17.8C8 20 9.8 21.8 12 21.8C14.2 21.8 16 20 16 17.8C16 16.3 15.2 15 14 14.3Z"
        fill="currentColor"
        fillOpacity="0.14"
        stroke="currentColor"
        strokeWidth="1.85"
      />
      <circle cx="12" cy="17.6" r="1.9" fill="currentColor" />
      <path d="M12 10.5V16" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
    </svg>
  );
}

export function AtlasShieldIcon({ className = 'w-5 h-5' }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <path
        d="M12 3.8L18.8 6.6V11.8C18.8 16 15.9 19.4 12 20.6C8.1 19.4 5.2 16 5.2 11.8V6.6L12 3.8Z"
        fill="currentColor"
        fillOpacity="0.14"
        stroke="currentColor"
        strokeWidth="1.85"
        strokeLinejoin="round"
      />
      <path d="M9.3 12.2L11.2 14.1L15 10.1" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

export function AtlasSearchIcon({ className = 'w-4 h-4' }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <circle cx="10.8" cy="10.8" r="6.3" fill="currentColor" fillOpacity="0.10" stroke="currentColor" strokeWidth="1.95" />
      <path d="M15.7 15.7L19.8 19.8" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" />
    </svg>
  );
}

export function AtlasPulseCheckIcon({ className = 'w-5 h-5' }: AtlasIconProps) {
  return (
    <svg viewBox="0 0 24 24" fill="none" className={className} aria-hidden="true">
      <circle cx="12" cy="12" r="8.5" fill="currentColor" fillOpacity="0.14" stroke="currentColor" strokeWidth="1.85" />
      <path d="M8.2 12.3L10.8 14.8L15.8 9.4" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}
