import React, { useEffect, useRef, useState } from 'react';
import { Flame, GripHorizontal, Shield, Trash2, X } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { evaluateThermalGuard } from '../core/diagnosticsAndBench';
import {
  clampHudOpacity,
  clampHudPosition,
  clampHudScale,
  computeSafeHudBounds,
} from '../core/hudBounds';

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

  const persistedCollapsed = state.apexConfig.overlayCollapsed ?? true;
  const hudOpacity = clampHudOpacity(state.apexConfig.overlayOpacity);
  const hudScale = clampHudScale(state.apexConfig.overlayScale);

  const [expanded, setExpanded] = useState(!persistedCollapsed);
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

  useEffect(() => {
    setExpanded(!(state.apexConfig.overlayCollapsed ?? true));
  }, [state.apexConfig.overlayCollapsed]);

  const setCollapsedPersisted = (nextCollapsed: boolean) => {
    setExpanded(!nextCollapsed);
    setState((prev) => ({
      ...prev,
      apexConfig: { ...prev.apexConfig, overlayCollapsed: nextCollapsed },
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

    const rawW = hudRef.current?.offsetWidth ?? (expanded ? 286 : 168);
    const rawH = hudRef.current?.offsetHeight ?? (expanded ? 280 : 42);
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
  }, [hudVisible, expanded, hudScale]);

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
    const saved = latestPosRef.current;
    if (saved) {
      setState((prev) => ({
        ...prev,
        apexConfig: {
          ...prev.apexConfig,
          overlayAnchorX: saved.x,
          overlayAnchorY: saved.y,
        },
      }));
    }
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
  const tempPill =
    state.telemetry.tempC !== null ? `${state.telemetry.tempC}°C` : 'N/D';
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

      {/* Compact carbon/cyan draggable HUD with persisted position, opacity, scale and safe-area clamping */}
      {hudVisible && (
        <div
          ref={hudRef}
          className="fixed z-[25] pointer-events-none max-w-[min(290px,calc(100vw-24px))] touch-none origin-top-left"
          style={{
            left: pos ? `${pos.x}px` : undefined,
            right: pos ? undefined : `${EDGE_MARGIN_PX}px`,
            top: pos ? `${pos.y}px` : `calc(env(safe-area-inset-top, 0px) + ${DEFAULT_HEADER_HEIGHT_PX + HEADER_SAFE_GAP_PX}px)`,
            opacity: hudOpacity,
            transform: `translate(${shiftX}px, ${shiftY}px) scale(${hudScale})`,
            transition: dragOrigin.current ? 'none' : 'transform 220ms ease, opacity 180ms ease',
          }}
        >
          {!expanded ? (
            <div className="pointer-events-auto flex items-center gap-0.5 rounded-full bg-[#0D131D]/95 text-[#EAF6FA] border border-[#00E5FF]/65 shadow-[0_8px_24px_rgba(0,0,0,0.45)] backdrop-blur-md text-xs font-mono-tabular">
              <button
                type="button"
                aria-label="Arrastrar HUD"
                onPointerDown={handlePointerDown}
                onPointerMove={handlePointerMove}
                onPointerUp={handlePointerUp}
                onPointerCancel={handlePointerUp}
                className="pl-2.5 pr-1 py-2 text-[#8BA2B5] hover:text-[#EAF6FA] cursor-grab active:cursor-grabbing touch-none"
              >
                <GripHorizontal className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() => setCollapsedPersisted(false)}
                className="flex items-center gap-2 pr-3.5 py-2 ac-focus rounded-r-full"
                title="Expandir HUD"
              >
                <span className="font-bold text-[#00E5FF] tracking-wide">HUD</span>
                <span className="text-[#9FD8E6]">{isBeginner ? 'Vista web' : `${state.settings.refreshMode}Hz`}</span>
                <span style={{ color: thermalColor }}>{tempPill}</span>
              </button>
            </div>
          ) : (
            <div className="pointer-events-auto rounded-[20px] bg-[#0D131D]/95 text-[#EAF6FA] border border-[#00E5FF]/55 shadow-[0_14px_34px_rgba(0,0,0,0.55)] backdrop-blur-md p-3.5 space-y-3 text-xs">
              <div
                className="flex items-center justify-between gap-2 cursor-grab active:cursor-grabbing select-none touch-none"
                onPointerDown={handlePointerDown}
                onPointerMove={handlePointerMove}
                onPointerUp={handlePointerUp}
                onPointerCancel={handlePointerUp}
              >
                <div className="flex items-center gap-1.5 min-w-0">
                  <Flame className="w-3.5 h-3.5 text-[#00E5FF] shrink-0" />
                  <span className="font-display font-semibold truncate">
                    {state.activeGameSession?.gameName ?? 'HUD (Vista previa web)'}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={() => setCollapsedPersisted(true)}
                  aria-label="Contraer HUD"
                  className="p-1 rounded-full hover:bg-white/10 text-[#8BA2B5] hover:text-white"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              </div>

              <div className="grid grid-cols-3 gap-1.5 font-mono-tabular text-[11px] bg-[#141D2A] border border-[#00E5FF]/20 rounded-[12px] p-2.5">
                <div>
                  <span className="text-[#8BA2B5] block text-[10px]">Temp</span>
                  <span className="truncate block" style={{ color: thermalColor }}>{tempPill}</span>
                </div>
                <div>
                  <span className="text-[#8BA2B5] block text-[10px]">{isBeginner ? 'Fluidez' : 'FPS/Hz'}</span>
                  <span className="truncate block">{isBeginner ? 'N/D' : `N/D · ${state.settings.refreshMode}Hz`}</span>
                </div>
                <div>
                  <span className="text-[#8BA2B5] block text-[10px]">Memoria</span>
                  <span className="truncate block">{state.telemetry.ramUsedGb !== null ? `${state.telemetry.ramUsedGb}G` : 'N/D'}</span>
                </div>
              </div>

              <p className="text-[10px] text-[#9BB0C2] leading-snug">
                {isBeginner
                  ? 'Vista previa en el navegador. Temperatura y fluidez reales se leen solo en la app Android.'
                  : `Simulación web · Temp: ${tempLabel} · RAM: ${ramLabel}. SurfaceFlinger FPS solo en APK nativo.`}
              </p>

              {/* Persisted opacity & size controls */}
              <div className="space-y-2 pt-1 border-t border-white/10">
                <label className="flex items-center justify-between gap-3 text-[11px] text-[#B8CAD9]">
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
                      className="w-24 accent-[#00E5FF]"
                    />
                    <span className="font-mono-tabular w-8 text-right">{Math.round(hudOpacity * 100)}%</span>
                  </div>
                </label>

                <label className="flex items-center justify-between gap-3 text-[11px] text-[#B8CAD9]">
                  <span>Tamaño</span>
                  <div className="flex items-center gap-2">
                    <input
                      type="range"
                      min={0.85}
                      max={1.25}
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
                      className="w-24 accent-[#34D399]"
                    />
                    <span className="font-mono-tabular w-8 text-right">{Math.round(hudScale * 100)}%</span>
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
                  className="flex-1 px-2.5 py-1.5 rounded-[12px] bg-[#141D2A] border border-white/15 hover:border-[#00E5FF]/60 inline-flex items-center justify-center gap-1.5 font-medium text-[#EAF6FA]"
                >
                  <Trash2 className="w-3 h-3 text-[#00E5FF]" />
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
                      ? 'border-[#00E5FF] bg-[#00E5FF]/20 text-[#00E5FF]'
                      : 'border-white/15 bg-[#141D2A] text-[#EAF6FA]'
                  }`}
                >
                  Mira {crosshair.enabled ? 'ON' : 'OFF'}
                </button>
              </div>

              <label className="flex items-center justify-between gap-2 text-[11px] text-[#B8CAD9] cursor-pointer pt-0.5">
                <span>{isBeginner ? 'Proteger pantalla' : 'Protección OLED (±2 px / 45 s)'}</span>
                <input
                  type="checkbox"
                  checked={oledShiftEnabled}
                  onChange={(e) => {
                    const checked = e.target.checked;
                    setState((prev) => ({
                      ...prev,
                      apexConfig: { ...prev.apexConfig, oledPixelShiftEnabled: checked },
                    }));
                  }}
                  className="h-3.5 w-3.5 accent-[#00E5FF]"
                />
              </label>

              <div className="flex items-center justify-between gap-2 pt-1.5 border-t border-white/10 text-[11px]">
                <span className="inline-flex items-center gap-1 text-[#9BB0C2]">
                  <Shield className="w-3 h-3 text-[#34D399]" />
                  {isBeginner
                    ? state.apexConfig.firewallActive
                      ? 'Red protegida'
                      : 'Red normal'
                    : `VPN ${state.apexConfig.firewallActive ? 'ON (10.0.0.2)' : 'OFF'}`}
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setState((prev) => ({
                      ...prev,
                      apexConfig: { ...prev.apexConfig, overlayLiveVisible: false, overlayCollapsed: true },
                    }));
                    setExpanded(false);
                    pushToast('Vista previa del HUD cerrada.', 'info');
                  }}
                  className="text-[#9BB0C2] hover:text-white underline"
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
