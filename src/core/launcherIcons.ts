export type LauncherIconId = 'default' | 'obsidian' | 'cyber' | 'mono' | 'solar' | 'classic';

export interface LauncherIconVariant {
  id: LauncherIconId;
  label: string;
  subtitle: string;
  aliasClassName: string;
  bgHex: string;
  fgHex: string;
  accentHex: string;
  isDefault?: boolean;
}

export const DEFAULT_LAUNCHER_ICON_ID: LauncherIconId = 'default';

/**
 * 1:1 parity with Android LauncherIconManager.kt.
 * On Android APK each variant maps to a real <activity-alias> via PackageManager.
 * In the web preview it updates the app emblem and browser tab favicon live.
 */
export const LAUNCHER_ICON_VARIANTS: LauncherIconVariant[] = [
  {
    id: 'default',
    label: 'Esmeralda Atlas',
    subtitle: 'Original · Equilibrado y legible en cualquier fondo',
    aliasClassName: 'com.atlascore.android.MainActivityDefault',
    bgHex: '#0E6B59',
    fgHex: '#FFFFFF',
    accentHex: '#34D399',
    isDefault: true,
  },
  {
    id: 'obsidian',
    label: 'Obsidiana AMOLED',
    subtitle: 'Negro profundo con cian nítido',
    aliasClassName: 'com.atlascore.android.MainActivityObsidian',
    bgHex: '#050709',
    fgHex: '#2DD4BF',
    accentHex: '#5EEAD4',
  },
  {
    id: 'cyber',
    label: 'Apex Cyber',
    subtitle: 'Azul grafito con emblema eléctrico',
    aliasClassName: 'com.atlascore.android.MainActivityCyber',
    bgHex: '#090D16',
    fgHex: '#00E5FF',
    accentHex: '#34D399',
  },
  {
    id: 'mono',
    label: 'Monocromático',
    subtitle: 'Minimalista en blanco y grafito',
    aliasClassName: 'com.atlascore.android.MainActivityMono',
    bgHex: '#14181B',
    fgHex: '#ECEFF1',
    accentHex: '#90A4AE',
  },
  {
    id: 'solar',
    label: 'Solar Flare',
    subtitle: 'Oscuro cálido con emblema ámbar',
    aliasClassName: 'com.atlascore.android.MainActivitySolar',
    bgHex: '#1C1006',
    fgHex: '#FF6D00',
    accentHex: '#FFC400',
  },
  {
    id: 'classic',
    label: 'Clásico Claro',
    subtitle: 'Fondo marfil plano y emblema verde oscuro',
    aliasClassName: 'com.atlascore.android.MainActivityClassic',
    bgHex: '#F4F6F3',
    fgHex: '#0E6B59',
    accentHex: '#115E59',
  },
];

export function resolveLauncherIcon(id?: string | null): LauncherIconVariant {
  return LAUNCHER_ICON_VARIANTS.find((v) => v.id === id) ?? LAUNCHER_ICON_VARIANTS[0];
}

export function buildLauncherIconSvgDataUri(variant: LauncherIconVariant): string {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="18" fill="${variant.bgHex}"/><circle cx="32" cy="32" r="21.5" fill="none" stroke="${variant.accentHex}" stroke-width="2.6" stroke-opacity="0.72"/><path d="M32 14.5L48 46H39.8L32 29.2L24.2 46H16L32 14.5Z" fill="${variant.fgHex}"/><circle cx="32" cy="44" r="3.6" fill="${variant.accentHex}"/></svg>`;
  return `data:image/svg+xml,${encodeURIComponent(svg)}`;
}

export function applyFaviconVariant(variantId?: string | null): void {
  if (typeof document === 'undefined') return;
  const variant = resolveLauncherIcon(variantId);
  const href = buildLauncherIconSvgDataUri(variant);
  let link = document.querySelector<HTMLLinkElement>('link[rel="icon"]');
  if (!link) {
    link = document.createElement('link');
    link.rel = 'icon';
    document.head.appendChild(link);
  }
  link.type = 'image/svg+xml';
  link.href = href;
}
