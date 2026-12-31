import { AtlasState, ThemePresetId, V4ThemePalette } from '../types/atlas';

export type ThemeCategoryId =
  | 'all'
  | 'material_you'
  | 'classic'
  | 'monochrome'
  | 'adaptive'
  | 'amoled';

export interface ThemeCategorySpec {
  id: ThemeCategoryId;
  label: string;
}

export const THEME_CATEGORIES: ThemeCategorySpec[] = [
  { id: 'all', label: 'Todos' },
  { id: 'material_you', label: 'Material You' },
  { id: 'classic', label: 'Clásico plano' },
  { id: 'monochrome', label: 'Monocromático' },
  { id: 'adaptive', label: 'Adaptativo' },
  { id: 'amoled', label: 'AMOLED' },
];

export interface UnifiedThemeEntry {
  id: string;
  name: string;
  subtitle: string;
  category: Exclude<ThemeCategoryId, 'all'>;
  categoryLabel: string;
  isDark: boolean;
  primaryHex: string;
  secondaryHex: string;
  previewBgHex: string;
  v4Palette?: V4ThemePalette;
  classicPreset?: Exclude<ThemePresetId, 'custom'>;
  isFlatClassic?: boolean;
}

/**
 * Single unified theme catalog mirroring Android UnifiedThemeCatalog.kt 1:1.
 * All 13 themes live inside ONE Appearance category with strictly ONE Active badge.
 */
export const UNIFIED_THEME_CATALOG: UnifiedThemeEntry[] = [
  {
    id: 'preset.material_you',
    name: 'Material You dinámico',
    subtitle: 'Colores adaptables desde semilla (fondo de pantalla en Android 12+)',
    category: 'material_you',
    categoryLabel: 'Material You',
    isDark: false,
    primaryHex: '#34BFA4',
    secondaryHex: '#0E6B59',
    previewBgHex: '#E8F0EE',
    classicPreset: 'material-you',
  },
  {
    id: 'v4.apex_cyber',
    name: 'Apex Cyber',
    subtitle: 'Cian eléctrico + grafito profundo (adaptativo)',
    category: 'adaptive',
    categoryLabel: 'Adaptativo',
    isDark: true,
    primaryHex: '#00E5FF',
    secondaryHex: '#34D399',
    previewBgHex: '#090D16',
    v4Palette: 'apex_cyber',
  },
  {
    id: 'v4.emerald_pulse',
    name: 'Emerald Pulse',
    subtitle: 'Verde táctico luminoso (adaptativo)',
    category: 'adaptive',
    categoryLabel: 'Adaptativo',
    isDark: true,
    primaryHex: '#00E676',
    secondaryHex: '#1DE9B6',
    previewBgHex: '#07120E',
    v4Palette: 'emerald_pulse',
  },
  {
    id: 'v4.solar_flare',
    name: 'Solar Flare',
    subtitle: 'Ámbar intenso + contraste cálido (adaptativo)',
    category: 'adaptive',
    categoryLabel: 'Adaptativo',
    isDark: true,
    primaryHex: '#FF6D00',
    secondaryHex: '#FFC400',
    previewBgHex: '#140D07',
    v4Palette: 'solar_flare',
  },
  {
    id: 'preset.carbon',
    name: 'Carbon',
    subtitle: 'Oscuro sobrio equilibrado de Atlas Core',
    category: 'adaptive',
    categoryLabel: 'Adaptativo',
    isDark: true,
    primaryHex: '#34BFA4',
    secondaryHex: '#1E252A',
    previewBgHex: '#0E1113',
    classicPreset: 'carbon',
  },
  {
    id: 'preset.bosque',
    name: 'Bosque nocturno',
    subtitle: 'Oscuro verde profundo con acento menta',
    category: 'adaptive',
    categoryLabel: 'Adaptativo',
    isDark: true,
    primaryHex: '#34D399',
    secondaryHex: '#1A2820',
    previewBgHex: '#0B120E',
    classicPreset: 'bosque',
  },
  {
    id: 'preset.sinfonia',
    name: 'Sinfonía',
    subtitle: 'Material Clásico plano en claro natural',
    category: 'classic',
    categoryLabel: 'Clásico plano',
    isDark: false,
    primaryHex: '#0E6B59',
    secondaryHex: '#EBF0EA',
    previewBgHex: '#F4F6F3',
    classicPreset: 'sinfonia',
    isFlatClassic: true,
  },
  {
    id: 'preset.claro',
    name: 'Claro',
    subtitle: 'Material Clásico plano minimalista de alto brillo',
    category: 'classic',
    categoryLabel: 'Clásico plano',
    isDark: false,
    primaryHex: '#0F766E',
    secondaryHex: '#ECF0EE',
    previewBgHex: '#F6F7F6',
    classicPreset: 'claro',
    isFlatClassic: true,
  },
  {
    id: 'preset.lab',
    name: 'Lab',
    subtitle: 'Material Clásico plano técnico y sobrio',
    category: 'classic',
    categoryLabel: 'Clásico plano',
    isDark: false,
    primaryHex: '#115E59',
    secondaryHex: '#E5EAE8',
    previewBgHex: '#F1F3F2',
    classicPreset: 'lab',
    isFlatClassic: true,
  },
  {
    id: 'preset.candy',
    name: 'Candy',
    subtitle: 'Material Clásico plano expresivo en magenta',
    category: 'classic',
    categoryLabel: 'Clásico plano',
    isDark: false,
    primaryHex: '#AD1D5E',
    secondaryHex: '#F4E9EE',
    previewBgHex: '#FBF5F7',
    classicPreset: 'candy',
    isFlatClassic: true,
  },
  {
    id: 'v4.monochrome_pro',
    name: 'Monochrome Pro',
    subtitle: 'Grafito técnico y contraste limpio sin distracciones',
    category: 'monochrome',
    categoryLabel: 'Monocromático',
    isDark: true,
    primaryHex: '#ECEFF1',
    secondaryHex: '#90A4AE',
    previewBgHex: '#0C0E10',
    v4Palette: 'monochrome_pro',
  },
  {
    id: 'preset.grafito',
    name: 'Grafito',
    subtitle: 'Monocromático neutro con acento frío sutil',
    category: 'monochrome',
    categoryLabel: 'Monocromático',
    isDark: true,
    primaryHex: '#5EEAD4',
    secondaryHex: '#23272A',
    previewBgHex: '#111314',
    classicPreset: 'grafito',
  },
  {
    id: 'preset.amoled',
    name: 'AMOLED Puro',
    subtitle: 'Negro puro para ahorrar energía en pantallas compatibles',
    category: 'amoled',
    categoryLabel: 'AMOLED',
    isDark: true,
    primaryHex: '#2DD4BF',
    secondaryHex: '#0B0D0E',
    previewBgHex: '#000000',
    classicPreset: 'amoled',
  },
];

export function filterUnifiedThemes(category: ThemeCategoryId): UnifiedThemeEntry[] {
  if (category === 'all') return UNIFIED_THEME_CATALOG;
  return UNIFIED_THEME_CATALOG.filter((entry) => entry.category === category);
}

/**
 * Strict single-active-theme check across V4 palettes, classic presets, Material You, and custom themes.
 */
export function isUnifiedThemeActive(entry: UnifiedThemeEntry, state: AtlasState): boolean {
  if (state.activeCustomThemeId) return false;
  const isV4 = state.useV4ExpressiveTheme !== false;
  if (entry.classicPreset === 'material-you') {
    return !isV4 && state.theme.id === 'material-you';
  }
  if (entry.v4Palette) {
    return isV4 && (state.v4Palette ?? 'apex_cyber') === entry.v4Palette;
  }
  return !isV4 && state.theme.id === entry.classicPreset;
}

export function isActiveThemeFlatClassic(state: AtlasState): boolean {
  if (state.useV4ExpressiveTheme !== false || state.activeCustomThemeId) return false;
  return (
    state.theme.id === 'sinfonia' ||
    state.theme.id === 'claro' ||
    state.theme.id === 'lab' ||
    state.theme.id === 'candy'
  );
}

/**
 * Coherently derives corner radii from the single unified "Escala de interfaz" slider (0.85–1.25).
 * Replaces separate border-radius and font-scale controls.
 */
export function resolveRadiusForUiScale(uiScale: number, isFlatClassic = false): {
  sm: number;
  md: number;
  lg: number;
} {
  const safe = Math.max(0.85, Math.min(1.25, Number.isFinite(uiScale) ? uiScale : 1));
  const baseMd = isFlatClassic ? 12 : 18;
  const md = Math.max(8, Math.min(28, Math.round(baseMd * safe)));
  const sm = Math.max(6, Math.round(md * 0.62));
  const lg = Math.max(12, Math.round(md * 1.32));
  return { sm, md, lg };
}
