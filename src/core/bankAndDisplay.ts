/**
 * Atlas Core — Módulo E:
 * - Modo Banco temporal y seguro: suspende HUD/overlay, accesibilidad invasiva, rendimiento fijo y DND,
 *   con temporizador y restauración exacta al salir. JAMÁS cambia resolución ni DPI.
 * - Resolución (wm size) y DPI (wm density) estrictamente independientes entre sí y de Modo Banco/perfiles.
 */

import { AtlasState, ProbeStatus } from '../types/atlas';

export interface BankModeSnapshot {
  prevOverlayLiveVisible: boolean;
  prevOverlayEnabled: boolean;
  prevCrosshairEnabled: boolean;
  prevZeroTouchEnabled: boolean;
  prevFixedPerformance: boolean;
  prevDndActive: boolean;
  prevAnimationScale: AtlasState['settings']['animationScale'];
  prevProfileId: string;
}

export interface BankModeSession {
  active: boolean;
  startedAtMs: number;
  expiresAtMs: number;
  durationMinutes: number;
  snapshot: BankModeSnapshot;
}

export interface DisplayState {
  resolutionOverride: string | null; // e.g. "720x1600" or null (native)
  dpiOverride: number | null; // e.g. 360 or null (native)
  smallestWidthDp?: number | null;
  resolutionProbe: ProbeStatus;
  dpiProbe: ProbeStatus;
  smallestWidthProbe?: ProbeStatus;
}

export const BANK_MODE_DURATIONS_MIN = [15, 30, 60] as const;
export const DISPLAY_CONFIRM_TIMEOUT_SEC = 10;

export interface ResolutionPresetOption {
  id: string;
  label: string;
  plainLabel: string;
  resolution: string | null; // null = native/factory
}

export const DEVICE_RESOLUTION_PRESETS: ResolutionPresetOption[] = [
  { id: 'hd_plus', label: 'HD+ (720×1600)', plainLabel: 'Ahorro · HD+ (720×1600)', resolution: '720x1600' },
  { id: 'native_fhd', label: 'FHD+ Nativa (Fábrica)', plainLabel: 'Nativa de fábrica (recomendada)', resolution: null },
  { id: 'qhd_plus', label: 'QHD+ (1440×3200)', plainLabel: 'Alta nitidez · QHD+ (1440×3200)', resolution: '1440x3200' },
];

export const SAFE_RES_MIN_W = 480;
export const SAFE_RES_MAX_W = 2560;
export const SAFE_RES_MIN_H = 800;
export const SAFE_RES_MAX_H = 4096;
export const SAFE_DPI_MIN = 160;
export const SAFE_DPI_MAX = 640;
export const SAFE_SW_MIN = 320;
export const SAFE_SW_MAX = 720;
export const SMALLEST_WIDTH_PRESETS = [320, 360, 392, 411, 480] as const;

export function parseAndValidateResolution(raw: string): { valid: boolean; normalized: string | null; reason: string } {
  const trimmed = raw.trim().toLowerCase();
  if (trimmed === '' || trimmed === 'reset' || trimmed === 'nativa') {
    return { valid: true, normalized: null, reason: 'Resolución nativa (sin cambios forzados).' };
  }
  const match = /^(\d{3,4})x(\d{3,4})$/.exec(trimmed);
  if (!match) {
    return { valid: false, normalized: null, reason: 'Usa el formato ANCHOxALTO, por ejemplo 720x1600.' };
  }
  const w = Number(match[1]);
  const h = Number(match[2]);
  if (w < SAFE_RES_MIN_W || w > SAFE_RES_MAX_W || h < SAFE_RES_MIN_H || h > SAFE_RES_MAX_H) {
    return {
      valid: false,
      normalized: null,
      reason: `Fuera de rango seguro (${SAFE_RES_MIN_W}–${SAFE_RES_MAX_W} x ${SAFE_RES_MIN_H}–${SAFE_RES_MAX_H}).`,
    };
  }
  return { valid: true, normalized: `${w}x${h}`, reason: 'Rango seguro validado.' };
}

export function parseAndValidateDpi(raw: string): { valid: boolean; normalized: number | null; reason: string } {
  const trimmed = raw.trim().toLowerCase();
  if (trimmed === '' || trimmed === 'reset' || trimmed === 'nativo') {
    return { valid: true, normalized: null, reason: 'Tamaño de texto/DPI nativo.' };
  }
  if (!/^\d{3}$/.test(trimmed)) {
    return { valid: false, normalized: null, reason: `Introduce un número entero entre ${SAFE_DPI_MIN} y ${SAFE_DPI_MAX}.` };
  }
  const dpi = Number(trimmed);
  if (dpi < SAFE_DPI_MIN || dpi > SAFE_DPI_MAX) {
    return { valid: false, normalized: null, reason: `Fuera de rango seguro (${SAFE_DPI_MIN}–${SAFE_DPI_MAX}).` };
  }
  return { valid: true, normalized: dpi, reason: 'Rango seguro validado.' };
}

export function parseAndValidateSmallestWidth(raw: string): { valid: boolean; normalized: number | null; reason: string } {
  const trimmed = raw.trim().toLowerCase();
  if (trimmed === '' || trimmed === 'reset' || trimmed === 'nativo' || trimmed === 'auto') {
    return { valid: true, normalized: null, reason: 'Ancho mínimo nativo.' };
  }
  if (!/^\d{3}$/.test(trimmed)) {
    return { valid: false, normalized: null, reason: `Introduce un ancho mínimo entre ${SAFE_SW_MIN} y ${SAFE_SW_MAX} dp.` };
  }
  const sw = Number(trimmed);
  if (sw < SAFE_SW_MIN || sw > SAFE_SW_MAX) {
    return { valid: false, normalized: null, reason: `Fuera de rango seguro (${SAFE_SW_MIN}–${SAFE_SW_MAX} dp).` };
  }
  return { valid: true, normalized: sw, reason: `Ancho mínimo validado (${sw} dp).` };
}

export function computeSmallestWidthDp(widthPx: number, heightPx: number, dpi: number): number {
  const minSide = Math.max(480, Math.min(widthPx, heightPx));
  const safeDpi = Math.max(120, Math.min(960, dpi));
  return Math.round((minSide * 160) / safeDpi);
}

export function computeDpiForSmallestWidth(widthPx: number, heightPx: number, targetSwDp: number): number {
  const minSide = Math.max(480, Math.min(widthPx, heightPx));
  const safeSw = Math.max(SAFE_SW_MIN, Math.min(SAFE_SW_MAX, targetSwDp));
  return Math.max(SAFE_DPI_MIN, Math.min(SAFE_DPI_MAX, Math.round((minSide * 160) / safeSw)));
}

/**
 * Pure transition: activate Bank Mode while strictly preserving wmSizeOverride & dpiOverride.
 */
export function enterBankMode(
  state: AtlasState,
  durationMinutes: number,
  nowMs: number = Date.now(),
): { nextState: AtlasState; session: BankModeSession } {
  const safeMinutes = Math.max(5, Math.min(120, Math.round(durationMinutes)));
  const snapshot: BankModeSnapshot = {
    prevOverlayLiveVisible: state.apexConfig.overlayLiveVisible,
    prevOverlayEnabled: state.apexConfig.overlayEnabled,
    prevCrosshairEnabled: state.apexConfig.crosshair.enabled,
    prevZeroTouchEnabled: state.apexConfig.zeroTouchEnabled,
    prevFixedPerformance: state.settings.fixedPerformance,
    prevDndActive: state.settings.dndActive,
    prevAnimationScale: state.settings.animationScale,
    prevProfileId: state.activeProfileId,
  };

  const session: BankModeSession = {
    active: true,
    startedAtMs: nowMs,
    expiresAtMs: nowMs + safeMinutes * 60_000,
    durationMinutes: safeMinutes,
    snapshot,
  };

  const nextState: AtlasState = {
    ...state,
    activeProfileId: 'equilibrado',
    activeGameSession: null,
    apexConfig: {
      ...state.apexConfig,
      overlayLiveVisible: false,
      overlayEnabled: false,
      zeroTouchEnabled: false,
      crosshair: { ...state.apexConfig.crosshair, enabled: false },
    },
    settings: {
      ...state.settings,
      animationScale: '1.0',
      fixedPerformance: false,
      dndActive: false,
      // Explicitly preserved — Bank Mode NEVER touches resolution or DPI:
      wmSizeOverride: state.settings.wmSizeOverride,
    },
  };

  return { nextState, session };
}

/**
 * Pure transition: exit Bank Mode and restore snapshot without touching resolution or DPI.
 */
export function exitBankMode(state: AtlasState, session: BankModeSession): AtlasState {
  const snap = session.snapshot;
  return {
    ...state,
    activeProfileId: snap.prevProfileId,
    apexConfig: {
      ...state.apexConfig,
      overlayLiveVisible: snap.prevOverlayLiveVisible,
      overlayEnabled: snap.prevOverlayEnabled,
      zeroTouchEnabled: snap.prevZeroTouchEnabled,
      crosshair: { ...state.apexConfig.crosshair, enabled: snap.prevCrosshairEnabled },
    },
    settings: {
      ...state.settings,
      animationScale: snap.prevAnimationScale,
      fixedPerformance: snap.prevFixedPerformance,
      dndActive: snap.prevDndActive,
      // Explicitly preserved — NEVER modified by Bank Mode:
      wmSizeOverride: state.settings.wmSizeOverride,
    },
  };
}

/**
 * Strictly independent DisplayState transitions (resolution never mutates DPI and vice versa).
 */
export function applyResolutionOnly(current: DisplayState, nextResolution: string | null): DisplayState {
  return {
    ...current,
    resolutionOverride: nextResolution,
    resolutionProbe: 'APPLIED_NO_PROBE',
  };
}

export function applyDpiOnly(current: DisplayState, nextDpi: number | null): DisplayState {
  return {
    ...current,
    dpiOverride: nextDpi,
    dpiProbe: 'APPLIED_NO_PROBE',
  };
}

export function applySmallestWidthOnly(
  current: DisplayState,
  nextSwDp: number | null,
  nextDpi: number | null,
): DisplayState {
  return {
    ...current,
    smallestWidthDp: nextSwDp,
    dpiOverride: nextDpi,
    smallestWidthProbe: 'APPLIED_NO_PROBE',
    dpiProbe: 'APPLIED_NO_PROBE',
  };
}
