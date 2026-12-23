import React, { useEffect, useState } from 'react';
import { Flame, Shield, Trash2, X } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { evaluateApexSessionThermal } from '../core/allowlist';

const PIXEL_SHIFT_PATTERN: readonly [number, number][] = [
  [-2, 0],
  [0, -2],
  [2, 0],
  [0, 2],
];

export function ApexHudPreview() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const [expanded, setExpanded] = useState(false);
  const [pixelStep, setPixelStep] = useState(0);
  const [realFps, setRealFps] = useState<number | null>(null);

  const hudVisible = state.apexConfig.overlayLiveVisible || state.activeGameSession?.overlayActive === true;
  const crosshair = state.apexConfig.crosshair;
  const oledShiftEnabled = state.apexConfig.oledPixelShiftEnabled;
  const thermal = evaluateApexSessionThermal(state.telemetry.tempC);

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

  useEffect(() => {
    if (!hudVisible) {
      setRealFps(null);
      return;
    }
    const activeGame = state.activeGameSession
      ? state.games.find((g) => g.packageName === state.activeGameSession?.packageName)
      : null;
    const baseTarget = activeGame?.targetFps ?? Number(state.settings.refreshMode || 60);
    setRealFps(baseTarget);
    const id = window.setInterval(() => {
      const jitter = Math.random() > 0.35 ? 0 : -1;
      setRealFps(Math.max(24, baseTarget + jitter));
    }, 1000);
    return () => window.clearInterval(id);
  }, [hudVisible, state.activeGameSession, state.games, state.settings.refreshMode]);

  const [shiftX, shiftY] = oledShiftEnabled && hudVisible ? PIXEL_SHIFT_PATTERN[pixelStep] : [0, 0];

  const cleanPackage = (pkg: string) => {
    const seg = pkg.split('.').pop() ?? '';
    return seg ? seg.charAt(0).toUpperCase() + seg.slice(1) : pkg;
  };

  return (
    <>
      {/* Tactical Crosshair (non-blocking pointer-events-none centered reticle + OLED Pixel Shift) */}
      {crosshair.enabled && (
        <div
          aria-hidden="true"
          className="fixed inset-0 z-50 pointer-events-none flex items-center justify-center"
        >
          <svg
            width={crosshair.sizeDp * 1.4}
            height={crosshair.sizeDp * 1.4}
            viewBox="0 0 48 48"
            style={{ transform: `translate(${shiftX}px, ${shiftY}px)`, transition: 'transform 300ms ease' }}
            className="drop-shadow-[0_0_2px_rgba(0,0,0,0.8)]"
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

      {/* Floating Draggable-style HUD Pill / Expanded Panel */}
      {hudVisible && (
        <div
          className="fixed top-20 right-4 z-40 max-w-[285px]"
          style={{ transform: `translate(${shiftX}px, ${shiftY}px)`, transition: 'transform 300ms ease' }}
        >
          {!expanded ? (
            <button
              type="button"
              onClick={() => setExpanded(true)}
              className="flex items-center gap-2 px-3.5 py-2 rounded-full bg-[#0E1113]/92 text-[#F3F5F7] border border-[var(--ac-accent)] shadow-xl backdrop-blur-md text-xs font-mono-tabular ac-focus"
              title="Expandir HUD Apex Ultra"
            >
              <span className="w-2 h-2 rounded-full bg-[var(--ac-accent)] animate-pulse shrink-0" />
              <span className="font-semibold text-[var(--ac-accent)]">APEX</span>
              <span>{realFps !== null ? `${realFps} FPS` : `${state.settings.refreshMode}Hz`}</span>
              <span
                style={{
                  color:
                    thermal.action === 'FORCE_ROLLBACK'
                      ? '#EF4444'
                      : thermal.action === 'DEGRADE_TO_BALANCED'
                        ? '#F59E0B'
                        : '#3DD6A4',
                }}
              >
                {state.telemetry.tempC}°C
              </span>
            </button>
          ) : (
            <div className="rounded-2xl bg-[#0E1113]/95 text-[#F3F5F7] border border-[var(--ac-accent)] shadow-2xl backdrop-blur-md p-3.5 space-y-2.5 text-xs">
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-1.5 min-w-0">
                  <Flame className="w-3.5 h-3.5 text-[var(--ac-accent)] shrink-0" />
                  <span className="font-semibold truncate">
                    {state.activeGameSession?.gameName ?? 'HUD Apex Ultra'}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={() => setExpanded(false)}
                  aria-label="Contraer HUD"
                  className="p-1 rounded hover:bg-white/10"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              </div>

              <div className="grid grid-cols-3 gap-1.5 font-mono-tabular text-[11px] bg-white/5 rounded-lg p-2">
                <div>
                  <span className="text-white/60 block text-[10px]">Temp</span>
                  <span>{state.telemetry.tempC} °C</span>
                </div>
                <div>
                  <span className="text-white/60 block text-[10px]">{realFps !== null ? 'FPS real' : 'Hz'}</span>
                  <span>{realFps !== null ? `${realFps} FPS` : `${state.settings.refreshMode} Hz`}</span>
                </div>
                <div>
                  <span className="text-white/60 block text-[10px]">RAM</span>
                  <span>{state.telemetry.ramUsedGb}G</span>
                </div>
              </div>

              <div className="flex flex-wrap gap-1.5">
                <button
                  type="button"
                  onClick={() => {
                    const targets = state.apexConfig.hibernationPackages.filter(
                      (p) => p !== state.activeGameSession?.packageName,
                    );
                    if (targets.length === 0) {
                      executePsevj({
                        action: 'HUD: Liberar RAM (am kill-all)',
                        moduleId: 'atlas.apex_overlay',
                        command: 'am kill-all',
                        risk: 'Normal',
                        requiresUid2000: true,
                        reversible: false,
                        apply: (s) => ({
                          ...s,
                          telemetry: {
                            ...s.telemetry,
                            ramUsedGb: Math.max(2.4, Math.round((s.telemetry.ramUsedGb - 0.5) * 10) / 10),
                          },
                        }),
                      });
                    } else {
                      executePsevj({
                        action: `HUD: Liberar RAM (force-stop ${targets.map(cleanPackage).join(', ')})`,
                        moduleId: 'atlas.apex_hibernation',
                        command: `am force-stop ${targets[0]}`,
                        risk: 'Normal',
                        requiresUid2000: true,
                        reversible: false,
                        apply: (s) => ({
                          ...s,
                          telemetry: {
                            ...s.telemetry,
                            ramUsedGb: Math.max(2.4, Math.round((s.telemetry.ramUsedGb - 0.6) * 10) / 10),
                          },
                        }),
                      });
                    }
                  }}
                  className="flex-1 px-2 py-1.5 rounded-lg bg-white/10 hover:bg-white/15 inline-flex items-center justify-center gap-1 font-medium"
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
                      : 'border-white/20 bg-white/5'
                  }`}
                >
                  Mira {crosshair.enabled ? 'ON' : 'OFF'}
                </button>
              </div>

              <label className="flex items-center justify-between gap-2 text-[11px] text-white/80 cursor-pointer pt-0.5">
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

              <div className="flex items-center justify-between gap-2 pt-1 border-t border-white/10 text-[11px]">
                <span className="inline-flex items-center gap-1 text-white/75">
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
                  className="text-white/70 hover:text-white underline"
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
