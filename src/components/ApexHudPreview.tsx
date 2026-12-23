import React, { useEffect, useRef, useState } from 'react';
import { Flame, GripHorizontal, Shield, Trash2, X } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { evaluateApexSessionThermal } from '../core/allowlist';

const PIXEL_SHIFT_PATTERN: readonly [number, number][] = [
  [-2, 0],
  [0, -2],
  [2, 0],
  [0, 2],
];

const HEADER_SAFE_GAP_PX = 12;
const DEFAULT_HEADER_HEIGHT_PX = 64;
const BOTTOM_SAFE_MARGIN_PX = 84;
const EDGE_MARGIN_PX = 12;

export function ApexHudPreview() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const [expanded, setExpanded] = useState(false);
  const [pixelStep, setPixelStep] = useState(0);
  const [pos, setPos] = useState<{ x: number; y: number } | null>(null);
  const hudRef = useRef<HTMLDivElement | null>(null);
  const dragOrigin = useRef<{ pointerX: number; pointerY: number; startX: number; startY: number } | null>(null);

  const hudVisible = state.apexConfig.overlayLiveVisible || state.activeGameSession?.overlayActive === true;
  const crosshair = state.apexConfig.crosshair;
  const oledShiftEnabled = state.apexConfig.oledPixelShiftEnabled;
  const hasRealTemp = state.telemetry.tempC !== null;
  const thermal = hasRealTemp
    ? evaluateApexSessionThermal(state.telemetry.tempC!)
    : null;

  const getBounds = () => {
    const headerEl = document.querySelector('header');
    const searchBtn = document.querySelector('button[aria-label*="Buscar"], button[aria-label*="Search"]');
    const headerBottom = headerEl ? Math.ceil(headerEl.getBoundingClientRect().bottom) : DEFAULT_HEADER_HEIGHT_PX;
    const searchBottom = searchBtn ? Math.ceil(searchBtn.getBoundingClientRect().bottom) : headerBottom;
    const effectiveTopClearance = Math.max(headerBottom, searchBottom);
    const width = hudRef.current?.offsetWidth ?? (expanded ? 280 : 176);
    const height = hudRef.current?.offsetHeight ?? (expanded ? 230 : 40);
    const minTop = effectiveTopClearance + HEADER_SAFE_GAP_PX;
    const maxTop = Math.max(minTop, window.innerHeight - height - BOTTOM_SAFE_MARGIN_PX);
    const minLeft = EDGE_MARGIN_PX;
    const maxLeft = Math.max(minLeft, window.innerWidth - width - EDGE_MARGIN_PX);
    return { minLeft, maxLeft, minTop, maxTop, width };
  };

  useEffect(() => {
    if (!hudVisible) return;
    const clampCurrent = () => {
      const bounds = getBounds();
      setPos((prev) => {
        if (!prev) {
          return { x: bounds.maxLeft, y: bounds.minTop };
        }
        return {
          x: Math.max(bounds.minLeft, Math.min(bounds.maxLeft, prev.x)),
          y: Math.max(bounds.minTop, Math.min(bounds.maxTop, prev.y)),
        };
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
  }, [hudVisible, expanded]);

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
    const current = pos ?? { x: getBounds().maxLeft, y: getBounds().minTop };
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
    setPos({
      x: Math.max(bounds.minLeft, Math.min(bounds.maxLeft, dragOrigin.current.startX + dx)),
      y: Math.max(bounds.minTop, Math.min(bounds.maxTop, dragOrigin.current.startY + dy)),
    });
  };

  const handlePointerUp = () => {
    dragOrigin.current = null;
  };

  const [shiftX, shiftY] = oledShiftEnabled && hudVisible ? PIXEL_SHIFT_PATTERN[pixelStep] : [0, 0];

  const cleanPackage = (pkg: string) => {
    const seg = pkg.split('.').pop() ?? '';
    return seg ? seg.charAt(0).toUpperCase() + seg.slice(1) : pkg;
  };

  const tempLabel = state.telemetry.tempC !== null
    ? `${state.telemetry.tempC}°C${state.telemetry.isSimulatedTemp ? ' (sim)' : ''}`
    : 'N/D';
  const ramLabel = state.telemetry.ramUsedGb !== null ? `${state.telemetry.ramUsedGb}G` : 'N/D';
  const rateLabel = `${state.settings.refreshMode}Hz (obj.)`;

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
            {crosshair.style === 'dot' && (
              <circle cx="24" cy="24" r="4.5" fill={crosshair.colorHex} />
            )}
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

      {/* Theme-aware, draggable HUD clamped below header & above mobile nav */}
      {hudVisible && (
        <div
          ref={hudRef}
          className="fixed z-[25] pointer-events-none max-w-[min(285px,calc(100vw-24px))] touch-none"
          style={{
            left: pos ? `${pos.x}px` : undefined,
            right: pos ? undefined : `${EDGE_MARGIN_PX}px`,
            top: pos ? `${pos.y}px` : `calc(env(safe-area-inset-top, 0px) + ${DEFAULT_HEADER_HEIGHT_PX + HEADER_SAFE_GAP_PX}px)`,
            transform: `translate(${shiftX}px, ${shiftY}px)`,
            transition: dragOrigin.current ? 'none' : 'transform 300ms ease',
          }}
        >
          {!expanded ? (
            <div className="pointer-events-auto flex items-center gap-1 rounded-full bg-[var(--ac-surface)]/95 text-[var(--ac-ink)] border border-[var(--ac-accent)] shadow-lg backdrop-blur-md text-xs font-mono-tabular">
              <button
                type="button"
                aria-label="Arrastrar HUD"
                onPointerDown={handlePointerDown}
                onPointerMove={handlePointerMove}
                onPointerUp={handlePointerUp}
                onPointerCancel={handlePointerUp}
                className="pl-2.5 pr-1 py-2 text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)] cursor-grab active:cursor-grabbing touch-none"
              >
                <GripHorizontal className="w-3.5 h-3.5" />
              </button>
              <button
                type="button"
                onClick={() => setExpanded(true)}
                className="flex items-center gap-2 pr-3.5 py-2 ac-focus rounded-r-full"
                title="Expandir vista previa del HUD"
              >
                <span className="w-2 h-2 rounded-full bg-[var(--ac-accent)] shrink-0" />
                <span className="font-semibold text-[var(--ac-accent)]">HUD</span>
                <span>{rateLabel}</span>
                <span
                  style={{
                    color:
                      thermal?.action === 'FORCE_ROLLBACK'
                        ? 'var(--ac-danger)'
                        : thermal?.action === 'DEGRADE_TO_BALANCED'
                          ? 'var(--ac-warn)'
                          : 'var(--ac-ok)',
                  }}
                >
                  {tempLabel}
                </span>
              </button>
            </div>
          ) : (
            <div className="pointer-events-auto rounded-2xl bg-[var(--ac-surface)]/96 text-[var(--ac-ink)] border border-[var(--ac-accent)] shadow-2xl backdrop-blur-md p-3.5 space-y-2.5 text-xs">
              <div
                className="flex items-center justify-between gap-2 cursor-grab active:cursor-grabbing select-none touch-none"
                onPointerDown={handlePointerDown}
                onPointerMove={handlePointerMove}
                onPointerUp={handlePointerUp}
                onPointerCancel={handlePointerUp}
              >
                <div className="flex items-center gap-1.5 min-w-0">
                  <Flame className="w-3.5 h-3.5 text-[var(--ac-accent)] shrink-0" />
                  <span className="font-semibold truncate">
                    {state.activeGameSession?.gameName ?? 'HUD (Vista previa web)'}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={() => setExpanded(false)}
                  aria-label="Contraer HUD"
                  className="p-1 rounded hover:bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              </div>

              <div className="grid grid-cols-3 gap-1.5 font-mono-tabular text-[11px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] rounded-lg p-2">
                <div>
                  <span className="text-[var(--ac-ink-muted)] block text-[10px]">Temp</span>
                  <span>{tempLabel}</span>
                </div>
                <div>
                  <span className="text-[var(--ac-ink-muted)] block text-[10px]">FPS/Hz</span>
                  <span>N/D · {state.settings.refreshMode}Hz</span>
                </div>
                <div>
                  <span className="text-[var(--ac-ink-muted)] block text-[10px]">RAM</span>
                  <span>{ramLabel}</span>
                </div>
              </div>

              <p className="text-[10px] text-[var(--ac-ink-muted)] leading-snug">
                FPS de SurfaceFlinger y temperatura real solo están disponibles en el APK nativo.
              </p>

              <div className="flex flex-wrap gap-1.5">
                <button
                  type="button"
                  onClick={() => {
                    const targets = state.apexConfig.hibernationPackages.filter(
                      (p) => p !== state.activeGameSession?.packageName,
                    );
                    executePsevj({
                      action: targets.length === 0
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
                  className="flex-1 px-2 py-1.5 rounded-lg bg-[var(--ac-surface-2)] border border-[var(--ac-border)] hover:border-[var(--ac-border-strong)] inline-flex items-center justify-center gap-1 font-medium text-[var(--ac-ink)]"
                >
                  <Trash2 className="w-3 h-3" />
                  Liberar RAM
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
                  className={`px-2.5 py-1.5 rounded-lg font-medium border ${
                    crosshair.enabled
                      ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                      : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink)]'
                  }`}
                >
                  Mira {crosshair.enabled ? 'ON' : 'OFF'}
                </button>
              </div>

              <label className="flex items-center justify-between gap-2 text-[11px] text-[var(--ac-ink-muted)] cursor-pointer pt-0.5">
                <span>Protección OLED (±2 px / 45 s)</span>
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
                  className="h-3.5 w-3.5 accent-[var(--ac-accent)]"
                />
              </label>

              <div className="flex items-center justify-between gap-2 pt-1 border-t border-[var(--ac-border)] text-[11px]">
                <span className="inline-flex items-center gap-1 text-[var(--ac-ink-muted)]">
                  <Shield className="w-3 h-3 text-[var(--ac-accent)]" />
                  VPN {state.apexConfig.firewallActive ? 'ON (10.0.0.2)' : 'OFF'}
                </span>
                <button
                  type="button"
                  onClick={() => {
                    setState((prev) => ({
                      ...prev,
                      apexConfig: { ...prev.apexConfig, overlayLiveVisible: false },
                    }));
                    setExpanded(false);
                    pushToast('Vista previa de HUD cerrada.', 'info');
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
