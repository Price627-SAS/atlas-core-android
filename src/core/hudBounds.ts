/**
 * Atlas Core — Módulo D (v4.2.9): Cálculo determinista de límites seguros del HUD flotante.
 * Soporta escala compacta real (0.55x–1.25x), tres modos (minimal / compact / expanded)
 * y efecto imán hacia los bordes seguros sin tapar cabecera, Buscar ni barra inferior.
 */

export type HudDisplayMode = 'minimal' | 'compact' | 'expanded';

export interface HudInsets {
  topInsetPx: number;
  bottomInsetPx: number;
  leftInsetPx: number;
  rightInsetPx: number;
  headerBottomPx: number;
  searchButtonBottomPx: number;
  floatingNavHeightPx: number;
  edgeMarginPx: number;
  headerGapPx: number;
}

export interface HudBounds {
  minLeft: number;
  maxLeft: number;
  minTop: number;
  maxTop: number;
}

export interface HudPosition {
  x: number;
  y: number;
}

export const HUD_MIN_SCALE = 0.55;
export const HUD_MAX_SCALE = 1.25;
export const HUD_SNAP_THRESHOLD_PX = 28;

export function clampHudOpacity(value: number | undefined): number {
  if (typeof value !== 'number' || Number.isNaN(value)) return 0.92;
  return Math.max(0.45, Math.min(1.0, Math.round(value * 100) / 100));
}

export function clampHudScale(value: number | undefined): number {
  if (typeof value !== 'number' || Number.isNaN(value)) return 0.85;
  return Math.max(HUD_MIN_SCALE, Math.min(HUD_MAX_SCALE, Math.round(value * 100) / 100));
}

export function normalizeHudMode(mode: string | undefined, collapsedFallback?: boolean): HudDisplayMode {
  const m = (mode ?? '').toLowerCase();
  if (m === 'minimal' || m === 'compact' || m === 'expanded') return m;
  return collapsedFallback === false ? 'expanded' : 'compact';
}

export function computeSafeHudBounds(
  viewportWidth: number,
  viewportHeight: number,
  hudWidth: number,
  hudHeight: number,
  insets: HudInsets,
): HudBounds {
  const safeWidth = Math.max(1, viewportWidth);
  const safeHeight = Math.max(1, viewportHeight);
  const effectiveHudW = Math.max(1, Math.min(hudWidth, safeWidth - insets.edgeMarginPx * 2));
  const effectiveHudH = Math.max(1, hudHeight);

  const topClearance = Math.max(insets.topInsetPx, insets.headerBottomPx, insets.searchButtonBottomPx);
  const bottomClearance = Math.max(insets.bottomInsetPx, insets.floatingNavHeightPx);

  const minLeft = Math.round(insets.leftInsetPx + insets.edgeMarginPx);
  const maxLeft = Math.round(
    Math.max(minLeft, safeWidth - insets.rightInsetPx - insets.edgeMarginPx - effectiveHudW),
  );

  const minTop = Math.round(topClearance + insets.headerGapPx);
  const maxTop = Math.round(
    Math.max(minTop, safeHeight - bottomClearance - insets.edgeMarginPx - effectiveHudH),
  );

  return { minLeft, maxLeft, minTop, maxTop };
}

export function clampHudPosition(pos: HudPosition | null | undefined, bounds: HudBounds): HudPosition {
  if (!pos || !Number.isFinite(pos.x) || !Number.isFinite(pos.y)) {
    return { x: bounds.maxLeft, y: bounds.minTop };
  }
  return {
    x: Math.round(Math.max(bounds.minLeft, Math.min(bounds.maxLeft, pos.x))),
    y: Math.round(Math.max(bounds.minTop, Math.min(bounds.maxTop, pos.y))),
  };
}

export function snapHudToEdges(
  pos: HudPosition,
  bounds: HudBounds,
  thresholdPx: number = HUD_SNAP_THRESHOLD_PX,
  snapHorizontalAlways: boolean = false,
): HudPosition {
  const clamped = clampHudPosition(pos, bounds);
  const distLeft = Math.abs(clamped.x - bounds.minLeft);
  const distRight = Math.abs(bounds.maxLeft - clamped.x);
  const distTop = Math.abs(clamped.y - bounds.minTop);
  const distBottom = Math.abs(bounds.maxTop - clamped.y);

  let x = clamped.x;
  if (snapHorizontalAlways) {
    x = distLeft <= distRight ? bounds.minLeft : bounds.maxLeft;
  } else if (distLeft <= thresholdPx && distLeft <= distRight) {
    x = bounds.minLeft;
  } else if (distRight <= thresholdPx) {
    x = bounds.maxLeft;
  }

  let y = clamped.y;
  if (distTop <= thresholdPx && distTop <= distBottom) {
    y = bounds.minTop;
  } else if (distBottom <= thresholdPx) {
    y = bounds.maxTop;
  }

  return { x, y };
}
