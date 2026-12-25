/**
 * Atlas Core — Módulo D: Cálculo determinista de límites seguros del HUD flotante.
 * Garantiza que el HUD no se encime con cabecera, botón Buscar, barra inferior flotante,
 * barras del sistema ni muescas/cutouts de pantalla.
 */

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

export function clampHudOpacity(value: number | undefined): number {
  if (typeof value !== 'number' || Number.isNaN(value)) return 0.92;
  return Math.max(0.45, Math.min(1.0, Math.round(value * 100) / 100));
}

export function clampHudScale(value: number | undefined): number {
  if (typeof value !== 'number' || Number.isNaN(value)) return 1.0;
  return Math.max(0.85, Math.min(1.25, Math.round(value * 100) / 100));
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
