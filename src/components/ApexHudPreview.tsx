import React, { useEffect, useRef, useState } from 'react';
import { Flame, GripHorizontal, Magnet, Shield, Trash2, X } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { evaluateThermalGuard } from '../core/diagnosticsAndBench';
import {
  clampHudOpacity,
  clampHudPosition,
  clampHudScale,
  computeSafeHudBounds,
  HUD_MAX_SCALE,
  HUD_MIN_SCALE,
  HUD_SNAP_THRESHOLD_PX,
  HudDisplayMode,
  normalizeHudMode,
  snapHudToEdges,
} from '../core/hudBounds';
import { AtlasSwitch } from './AtlasSwitch';

const PIXEL_SHIFT_PATTERN: readonly [number, number][] = [
  [-2, 0],
  [0, -2],
  [2, 0],
  [0, 2],
];

const HEADER_SAFE_GAP_PX = 12;
const DEFAULT_HEADER_HEIGHT_PX = 64;
const EDGE_MARGIN_PX = 12;

export function ApexHudPreview() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';

  const hudMode = normalizeHudMode(state.apexConfig.overlayDisplayMode, state.apexConfig.overlayCollapsed);
  const snapEdges = state.apexConfig.overlaySnapEdges ?? true;
  const hudOpacity = clampHudOpacity(state.apexConfig.overlayOpacity);
  const hudScale = clampHudScale(state.apexConfig.overlayScale);

  const [pixelStep, setPixelStep] = useState(0);
  const [pos, setPos] = useState<{ x: number; y: number } | null>(() => {
    if (
      typeof state.apexConfig.overlayAnchorX === 'number' &&
      typeof state.apexConfig.overlayAnchorY === 'number'
    ) {
      return { x: state.apexConfig.overlayAnchorX, y: state.apexConfig.overlayAnchorY };
    }
    return null;
  });

  const hudRef = useRef<HTMLDivElement | null>(null);
  const dragOrigin = useRef<{ pointerX: number; pointerY: number; startX: number; startY: number } | null>(null);
  const latestPosRef = useRef<{ x: number; y: number } | null>(pos);

  const hudVisible = state.apexConfig.overlayLiveVisible || state.activeGameSession?.overlayActive === true;
  const crosshair = state.apexConfig.crosshair;
  const oledShiftEnabled = state.apexConfig.oledPixelShiftEnabled;
  const thermal = evaluateThermalGuard(state.telemetry.tempC);

  const setHudModePersisted = (nextMode: HudDisplayMode) => {
    setState((prev) => ({
      ...prev,
      apexConfig: {
        ...prev.apexConfig,
        overlayDisplayMode: nextMode,
        overlayCollapsed: nextMode !== 'expanded',
      },
    }));
  };

  const getBounds = () => {
    const headerEl = document.querySelector('header');
    const searchBtn = document.querySelector('button[aria-label*="Buscar"], button[aria-label*="Search"]');
    const mobileNav = document.querySelector('nav[aria-label="Navegación principal"].fixed');
    const headerBottom = headerEl ? Math.ceil(headerEl.getBoundingClientRect().bottom) : DEFAULT_HEADER_HEIGHT_PX;
    const searchBottom = searchBtn ? Math.ceil(searchBtn.getBoundingClientRect().bottom) : headerBottom;
    const navRect = mobileNav ? mobileNav.getBoundingClientRect() : null;
    const floatingNavHeight = navRect && navRect.height > 0 ? Math.ceil(window.innerHeight - navRect.top) : 16;

    const fallbackW = hudMode === 'expanded' ? 268 : hudMode === 'minimal' ? 88 : 164;
    const fallbackH = hudMode === 'expanded' ? 320 : hudMode === 'minimal' ? 28 : 36;
    const rawW = hudRef.current?.offsetWidth ?? fallbackW;
    const rawH = hudRef.current?.offsetHeight ?? fallbackH;
    const scaledW = Math.round(rawW * hudScale);
    const scaledH = Math.round(rawH * hudScale);

    return computeSafeHudBounds(window.innerWidth, window.innerHeight, scaledW, scaledH, {
      topInsetPx: 0,
      bottomInsetPx: 0,
      leftInsetPx: 0,
      rightInsetPx: 0,
      headerBottomPx: headerBottom,
      searchButtonBottomPx: searchBottom,
      floatingNavHeightPx: floatingNavHeight,
      edgeMarginPx: EDGE_MARGIN_PX,
      headerGapPx: HEADER_SAFE_GAP_PX,
    });
  };

  useEffect(() => {
    if (!hudVisible) return;
    const clampCurrent = () => {
      const bounds = getBounds();
      setPos((prev) => {
        const next = clampHudPosition(prev, bounds);
        latestPosRef.current = next;
        return next;
      });
    };
    clampCurrent();
    const raf = window.requestAnimationFrame(clampCurrent);
    window.addEventListener('resize', clampCurrent);
    return () => {
      window.cancelAnimationFrame(raf);
      window.removeEventListener('resize', clampCurrent);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [hudVisible, hudMode, hudScale]);

  useEffect(() => {
    if (!hudVisible || !oledShiftEnabled) {
      setPixelStep(0);
      return;
    }
    const id = window.setInterval(() => {
      setPixelStep((s) => (s + 1) % PIXEL_SHIFT_PATTERN.length);
    }, 45_000);
    return () => window.clearInterval(id);
  }, [hudVisible, oledShiftEnabled]);

  const handlePointerDown = (e: React.PointerEvent<HTMLElement>) => {
    const current = clampHudPosition(pos, getBounds());
    dragOrigin.current = {
      pointerX: e.clientX,
      pointerY: e.clientY,
      startX: current.x,
      startY: current.y,
    };
    e.currentTarget.setPointerCapture?.(e.pointerId);
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLElement>) => {
    if (!dragOrigin.current) return;
    const bounds = getBounds();
    const dx = e.clientX - dragOrigin.current.pointerX;
    const dy = e.clientY - dragOrigin.current.pointerY;
    const next = clampHudPosition(
      { x: dragOrigin.current.startX + dx, y: dragOrigin.current.startY + dy },
      bounds,
    );
    latestPosRef.current = next;
    setPos(next);
  };

  const handlePointerUp = () => {
    if (!dragOrigin.current) return;
    dragOrigin.current = null;
    const current = latestPosRef.current;
    if (!current) return;
    const bounds = getBounds();
    const finalPos = snapEdges
      ? snapHudToEdges(current, bounds, HUD_SNAP_THRESHOLD_PX, false)
      : clampHudPosition(current, bounds);
    latestPosRef.current = finalPos;
    setPos(finalPos);
    setState((prev) => ({
      ...prev,
      apexConfig: {
        ...prev.apexConfig,
        overlayAnchorX: finalPos.x,
        overlayAnchorY: finalPos.y,
      },
    }));
  };

  const [shiftX, shiftY] = oledShiftEnabled && hudVisible ? PIXEL_SHIFT_PATTERN[pixelStep] : [0, 0];

  const cleanPackage = (pkg: string) => {
    const seg = pkg.split('.').pop() ?? '';
    return seg ? seg.charAt(0).toUpperCase() + seg.slice(1) : pkg;
  };

  const tempLabel =
    state.telemetry.tempC !== null
      ? `${state.telemetry.tempC}°C${state.telemetry.isSimulatedTemp ? ' (prueba)' : ''}`
      : 'No disponible';
  const tempPill = state.telemetry.tempC !== null ? `${state.telemetry.tempC}°` : '—';
  const ramLabel =
    state.telemetry.ramUsedGb !== null
      ? `${state.telemetry.ramUsedGb} GB`
      : state.telemetry.ramTotalGb !== null
        ? `~${state.telemetry.ramTotalGb} GB`
        : 'No disponible';

  const thermalColor =
    thermal.level === 'critical'
      ? 'var(--ac-danger)'
      : thermal.level === 'caution'
        ? 'var(--ac-warn)'
        : thermal.level === 'normal'
          ? 'var(--ac-ok)'
          : 'var(--ac-ink-muted)';

  return (
    <>
      {/* Tactical Crosshair (non-blocking centered reticle; sits below modals) */}
      {crosshair.enabled && (
        <div
          aria-hidden="true"
          className="fixed inset-0 z-[35] pointer-events-none flex items-center justify-center"
        >
          <svg
            width={crosshair.sizeDp * 1.4}
            height={crosshair.sizeDp * 1.4}
            viewBox="0 0 48 48"
            style={{ transform: `translate(${shiftX}px, ${shiftY}px)`, transition: 'transform 300ms ease' }}
            className="drop-shadow-[0_0_2px_rgba(0,0,0,0.65)]"
          >
            {crosshair.style === 'dot' && <circle cx="24" cy="24" r="4.5" fill={crosshair.colorHex} />}
            {crosshair.style === 'cross' && (
              <>
                <line x1="24" y1="6" x2="24" y2="17" stroke={crosshair.colorHex} strokeWidth="2.8" strokeLinecap="round" />
                <line x1="24" y1="31" x2="24" y2="42" stroke={crosshair.colorHex} strokeWidth="2.8" strokeLinecap="round" />
                <line x1="6" y1="24" x2="17" y2="24" stroke={crosshair.colorHex} strokeWidth="2.8" strokeLinecap="round" />
                <line x1="31" y1="24" x2="42" y2="24" stroke={crosshair.colorHex} strokeWidth="2.8" strokeLinecap="round" />
                <circle cx="24" cy="24" r="2.2" fill={crosshair.colorHex} />
              </>
            )}
            {crosshair.style === 'circle' && (
              <>
                <circle cx="24" cy="24" r="14" fill="none" stroke={crosshair.colorHex} strokeWidth="2.6" />
                <circle cx="24" cy="24" r="2.4" fill={crosshair.colorHex} />
              </>
            )}
          </svg>
        </div>
      )}

      {/* Theme-matched draggable HUD: Minimal pill / Compact / Expanded, 0.55x–1.25x, magnetic edges */}
      {hudVisible && (
        <div
          ref={hudRef}
          className="fixed z-[25] pointer-events-none max-w-[min(276px,calc(100vw-24px))] touch-none origin-top-left"
          style={{
            left: pos ? `${pos.x}px` : undefined,
            right: pos ? undefined : `${EDGE_MARGIN_PX}px`,
            top: pos ? `${pos.y}px` : `calc(env(safe-area-inset-top, 0px) + ${DEFAULT_HEADER_HEIGHT_PX + HEADER_SAFE_GAP_PX}px)`,
            opacity: hudOpacity,
            transform: `translate(${shiftX}px, ${shiftY}px) scale(${hudScale})`,
            transition: dragOrigin.current ? 'none' : 'left 180ms cubic-bezier(0.16, 1, 0.3, 1), top 180ms cubic-bezier(0.16, 1, 0.3, 1), transform 180ms ease, opacity 160ms ease',
          }}
        >
          {hudMode === 'minimal' && (
            <div
              className="pointer-events-auto inline-flex items-center gap-1.5 rounded-full px-2.5 py-1.5 shadow-lg backdrop-blur-xl text-[11px] font-mono-tabular cursor-grab active:cursor-grabbing select-none"
              style={{
                backgroundColor: 'color-mix(in srgb, var(--ac-surface) 92%, transparent)',
                border: '1.2px solid var(--ac-border-strong)',
                color: 'var(--ac-ink)',
              }}
              onPointerDown={handlePointerDown}
              onPointerMove={handlePointerMove}
              onPointerUp={handlePointerUp}
              onPointerCancel={handlePointerUp}
              onDoubleClick={() => setHudModePersisted('compact')}
              title="Doble toque para modo compacto"
            >
              <span
                className="w-2 h-2 rounded-full shrink-0"
                style={{ backgroundColor: thermalColor }}
              />
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  setHudModePersisted('compact');
                }}
                className="font-semibold tracking-tight ac-focus rounded"
              >
                {tempPill} {state.settings.refreshMode}Hz
              </button>
            </div>
          )}

          {hudMode === 'compact' && (
            <div
              className="pointer-events-auto inline-flex items-center gap-0.5 rounded-full shadow-lg backdrop-blur-xl text-xs font-mono-tabular"
              style={{
                backgroundColor: 'color-mix(in srgb, var(--ac-surface) 94%, transparent)',
                border: '1px solid var(--ac-border-strong)',
                color: 'var(--ac-ink)',
              }}
            >
              <button
                type="button"
                aria-label="Arrastrar HUD"
                onPointerDown={handlePointerDown}
                onPointerMove={handlePointerMove}
                onPointerUp={handlePointerUp}
                onPointerCancel={handlePointerUp}
                className="pl-2.5 pr-1 py-1.5 text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)] cursor-grab active:cursor-grabbing touch-none"
              >
                <GripHorizontal className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() => setHudModePersisted('expanded')}
                className="flex items-center gap-1.5 pr-3 py-1.5 ac-focus rounded-r-full"
                title="Expandir HUD"
              >
                <span className="w-2 h-2 rounded-full shrink-0" style={{ backgroundColor: thermalColor }} />
                <span className="font-bold text-[var(--ac-accent)]">HUD</span>
                <span className="text-[var(--ac-ink)]">{tempPill}</span>
                <span className="text-[var(--ac-ink-muted)]">{state.settings.refreshMode}Hz</span>
              </button>
            </div>
          )}

          {hudMode === 'expanded' && (
            <div
              className="pointer-events-auto rounded-[22px] shadow-xl backdrop-blur-xl p-3.5 space-y-2.5 text-xs"
              style={{
                backgroundColor: 'color-mix(in srgb, var(--ac-surface) 95%, transparent)',
                border: '1px solid var(--ac-border-strong)',
                color: 'var(--ac-ink)',
              }}
            >
              <div
                className="flex items-center justify-between gap-2 cursor-grab active:cursor-grabbing select-none touch-none"
                onPointerDown={handlePointerDown}
                onPointerMove={handlePointerMove}
                onPointerUp={handlePointerUp}
                onPointerCancel={handlePointerUp}
              >
                <div className="flex items-center gap-1.5 min-w-0">
                  <Flame className="w-3.5 h-3.5 text-[var(--ac-accent)] shrink-0" />
                  <span className="font-display font-semibold truncate">
                    {state.activeGameSession?.gameName ?? 'HUD Atlas Core'}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={() => setHudModePersisted('compact')}
                  aria-label="Contraer HUD"
                  className="p-1 rounded-full hover:bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              </div>

              {/* 3-state mode switcher */}
              <div className="grid grid-cols-3 gap-1 p-1 rounded-full bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
                {([
                  { id: 'minimal', label: 'Mínima' },
                  { id: 'compact', label: 'Compacto' },
                  { id: 'expanded', label: 'Expandido' },
                ] as const).map((m) => (
                  <button
                    key={m.id}
                    type="button"
                    onClick={() => setHudModePersisted(m.id)}
                    className={`py-1 px-1.5 rounded-full text-[10px] font-semibold transition-colors ac-focus ${
                      hudMode === m.id
                        ? 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)]'
                        : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                    }`}
                  >
                    {m.label}
                  </button>
                ))}
              </div>

              <div className="grid grid-cols-3 gap-1.5 font-mono-tabular text-[11px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] rounded-[12px] p-2">
                <div>
                  <span className="text-[var(--ac-ink-muted)] block text-[10px]">Temp</span>
                  <span className="truncate block font-semibold" style={{ color: thermalColor }}>{tempPill}</span>
                </div>
                <div>
                  <span className="text-[var(--ac-ink-muted)] block text-[10px]">{isBeginner ? 'Fluidez' : 'FPS/Hz'}</span>
                  <span className="truncate block">{isBeginner ? 'N/D' : `${state.settings.refreshMode}Hz`}</span>
                </div>
                <div>
                  <span className="text-[var(--ac-ink-muted)] block text-[10px]">RAM</span>
                  <span className="truncate block">{state.telemetry.ramUsedGb !== null ? `${state.telemetry.ramUsedGb}G` : 'N/D'}</span>
                </div>
              </div>

              <p className="text-[10px] text-[var(--ac-ink-muted)] leading-snug">
                {isBeginner
                  ? 'Vista previa web. La lectura real de temperatura y fluidez ocurre en la app Android.'
                  : `Vista previa web · Temp: ${tempLabel} · RAM: ${ramLabel}.`}
              </p>

              {/* Persisted opacity & true compact scale (55%–125%) */}
              <div className="space-y-2 pt-1 border-t border-[var(--ac-border)]">
                <label className="flex items-center justify-between gap-2 text-[11px] text-[var(--ac-ink-muted)]">
                  <span>Opacidad</span>
                  <div className="flex items-center gap-2">
                    <input
                      type="range"
                      min={0.45}
                      max={1}
                      step={0.05}
                      value={hudOpacity}
                      aria-label="Opacidad del HUD"
                      onChange={(e) => {
                        const next = clampHudOpacity(parseFloat(e.target.value));
                        setState((prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, overlayOpacity: next },
                        }));
                      }}
                      className="w-24 accent-[var(--ac-accent)]"
                    />
                    <span className="font-mono-tabular w-8 text-right text-[var(--ac-ink)]">{Math.round(hudOpacity * 100)}%</span>
                  </div>
                </label>

                <label className="flex items-center justify-between gap-2 text-[11px] text-[var(--ac-ink-muted)]">
                  <span>Tamaño</span>
                  <div className="flex items-center gap-2">
                    <input
                      type="range"
                      min={HUD_MIN_SCALE}
                      max={HUD_MAX_SCALE}
                      step={0.05}
                      value={hudScale}
                      aria-label="Tamaño del HUD"
                      onChange={(e) => {
                        const next = clampHudScale(parseFloat(e.target.value));
                        setState((prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, overlayScale: next },
                        }));
                      }}
                      className="w-24 accent-[var(--ac-ok)]"
                    />
                    <span className="font-mono-tabular w-8 text-right text-[var(--ac-ink)]">{Math.round(hudScale * 100)}%</span>
                  </div>
                </label>
              </div>

              <div className="flex flex-wrap gap-1.5">
                <button
                  type="button"
                  onClick={() => {
                    const targets = state.apexConfig.hibernationPackages.filter(
                      (p) => p !== state.activeGameSession?.packageName,
                    );
                    executePsevj({
                      action: isBeginner
                        ? 'HUD: Liberar memoria'
                        : targets.length === 0
                          ? 'HUD: Liberar RAM (am kill-all)'
                          : `HUD: Liberar RAM (force-stop ${targets.map(cleanPackage).join(', ')})`,
                      moduleId: targets.length === 0 ? 'atlas.apex_overlay' : 'atlas.apex_hibernation',
                      command: targets.length === 0 ? 'am kill-all' : `am force-stop ${targets[0]}`,
                      risk: 'Normal',
                      requiresUid2000: true,
                      reversible: false,
                      apply: (s) => s,
                    });
                  }}
                  className="flex-1 px-2.5 py-1.5 rounded-[12px] ac-btn-secondary inline-flex items-center justify-center gap-1.5 font-medium"
                >
                  <Trash2 className="w-3 h-3 text-[var(--ac-accent)]" />
                  <span>Liberar memoria</span>
                </button>
                <button
                  type="button"
                  onClick={() =>
                    setState((prev) => ({
                      ...prev,
                      apexConfig: {
                        ...prev.apexConfig,
                        crosshair: { ...prev.apexConfig.crosshair, enabled: !prev.apexConfig.crosshair.enabled },
                      },
                    }))
                  }
                  className={`px-2.5 py-1.5 rounded-[12px] font-medium border ${
                    crosshair.enabled
                      ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                      : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink)]'
                  }`}
                >
                  Mira {crosshair.enabled ? 'ON' : 'OFF'}
                </button>
              </div>

              <div className="space-y-2 pt-0.5">
                <div className="flex items-center justify-between gap-2 text-[11px]">
                  <span className="inline-flex items-center gap-1.5 text-[var(--ac-ink)]">
                    <Magnet className="w-3.5 h-3.5 text-[var(--ac-accent)]" />
                    {isBeginner ? 'Imán en bordes' : 'Ajuste magnético a bordes'}
                  </span>
                  <AtlasSwitch
                    checked={snapEdges}
                    label="Imán en bordes del HUD"
                    onChange={(checked) =>
                      setState((prev) => ({
                        ...prev,
                        apexConfig: { ...prev.apexConfig, overlaySnapEdges: checked },
                      }))
                    }
                  />
                </div>

                <div className="flex items-center justify-between gap-2 text-[11px]">
                  <span className="text-[var(--ac-ink-muted)]">
                    {isBeginner ? 'Proteger pantalla' : 'Protección OLED (±2 px)'}
                  </span>
                  <AtlasSwitch
                    checked={oledShiftEnabled}
                    label="Protección OLED del HUD"
                    onChange={(checked) =>
                      setState((prev) => ({
                        ...prev,
                        apexConfig: { ...prev.apexConfig, oledPixelShiftEnabled: checked },
                      }))
                    }
                  />
                </div>
              </div>

              <div className="flex items-center justify-between gap-2 pt-1.5 border-t border-[var(--ac-border)] text-[11px]">
                <span className="inline-flex items-center gap-1 text-[var(--ac-ink-muted)]">
                  <Shield className="w-3 h-3 text-[var(--ac-ok)]" />
                  {state.apexConfig.firewallActive ? 'Red protegida' : 'Red normal'}
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setState((prev) => ({
                      ...prev,
                      apexConfig: {
                        ...prev.apexConfig,
                        overlayLiveVisible: false,
                        overlayCollapsed: true,
                        overlayDisplayMode: 'compact',
                      },
                    }));
                    pushToast('Vista previa del HUD cerrada.', 'info');
                  }}
                  className="text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)] underline"
                >
                  Cerrar HUD
                </button>
              </div>
            </div>
          )}
        </div>
      )}
    </>
  );
}
