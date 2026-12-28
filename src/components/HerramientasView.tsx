import React, { useEffect, useState } from 'react';
import { Activity, Cpu, Crosshair, Lock, RotateCcw, Shield, Terminal, Wifi } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { DNS_PROFILES } from '../core/defaults';
import {
  AnimationScale,
  AtlasRoute,
  CrosshairStyle,
  DnsProfileSpec,
  HerramientasCategory,
  NavSection,
  RefreshMode,
} from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';
import { BankAndDisplayPanel } from './BankAndDisplayPanel';
import { OemAndDhizukuPanel } from './OemAndDhizukuPanel';
import {
  HWUI_RENDERER_OPTIONS,
  HwuiRendererOption,
  probeBrowserGpuHonest,
} from '../core/developerOptions';
import { humanizeForBeginners } from '../core/antiJargon';
import { AtlasSwitch } from './AtlasSwitch';
import {
  clampHudScale,
  HUD_MAX_SCALE,
  HUD_MIN_SCALE,
  HudDisplayMode,
  normalizeHudMode,
} from '../core/hudBounds';

interface HerramientasViewProps {
  activeCategory?: HerramientasCategory;
  onCategoryChange?: (cat: HerramientasCategory) => void;
  onNavigate?: (target: NavSection | AtlasRoute) => void;
}

const CATEGORY_TITLES: Record<HerramientasCategory, { title: string; subtitleBeginner: string; subtitleAdv: string }> = {
  pantalla: {
    title: 'Pantalla',
    subtitleBeginner: 'Cambia el tamaño, la resolución, el panel flotante de juegos y el descanso visual sin tocar el modo banco.',
    subtitleAdv: 'Resolución (wm size) y DPI (wm density) independientes, HUD flotante, Pixel Shift y tasa de refresco.',
  },
  rendimiento: {
    title: 'Rendimiento',
    subtitleBeginner: 'Ajusta la fluidez, el ahorro de batería, la potencia fija y mide el rendimiento real.',
    subtitleAdv: 'Escalas de animación (3 claves), fixed-performance, low_power, ART y micro-benchmark reproducible.',
  },
  apps: {
    title: 'Apps y permisos',
    subtitleBeginner: 'Modo Banco temporal, pausa/bloqueo de apps, filtro de internet seguro y permisos del fabricante.',
    subtitleAdv: 'Modo Banco sin tocar resolución/DPI, Firewall VPN dual-stack (10.0.0.2/32 + fd00:4154::2/128, rutas 0.0.0.0/0 y ::/0), hibernación, DNS protegido, OEM y Shizuku/Dhizuku.',
  },
  avanzado: {
    title: 'Avanzado',
    subtitleBeginner: 'Herramientas técnicas de diagnóstico (cambia a modo Avanzado en Mi teléfono para desbloquear todo).',
    subtitleAdv: 'Consola AllowlistExecutor, traza Logcat filtrable, estado CPU/GPU/zRAM y hardware bruto.',
  },
};

export function HerramientasView({ activeCategory, onCategoryChange, onNavigate }: HerramientasViewProps = {}) {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';

  const [internalCat, setInternalCat] = useState<HerramientasCategory>('pantalla');
  const category = activeCategory ?? internalCat;
  const setCategory = (next: HerramientasCategory) => {
    if (onCategoryChange) {
      onCategoryChange(next);
    } else {
      setInternalCat(next);
    }
  };

  useEffect(() => {
    if (activeCategory) setInternalCat(activeCategory);
  }, [activeCategory]);

  const [dnsDraft, setDnsDraft] = useState(state.settings.privateDnsHost);
  const [showDnsInput, setShowDnsInput] = useState(false);
  const [confirmDns, setConfirmDns] = useState(false);
  const [pendingAutoDns, setPendingAutoDns] = useState<DnsProfileSpec | null>(null);
  const [pendingRadio, setPendingRadio] = useState<'wifi' | 'data' | null>(null);
  const [confirmSystemUi, setConfirmSystemUi] = useState(false);
  const [confirmIrreversiblePause, setConfirmIrreversiblePause] = useState(false);
  const [dnsLatency, setDnsLatency] = useState<Record<string, string>>({});
  const [customCmd, setCustomCmd] = useState('settings put global window_animation_scale 0.2');
  const [logFilter, setLogFilter] = useState('');
  const [benchResult, setBenchResult] = useState<{ cpuMs: number; memOps: number; ioMs: number; at: string } | null>(null);
  const [benching, setBenching] = useState(false);
  const [touchTestHits, setTouchTestHits] = useState(0);
  const [showFirewallPicker, setShowFirewallPicker] = useState(false);
  const [showHibernationPicker, setShowHibernationPicker] = useState(false);
  const [pendingHwui, setPendingHwui] = useState<HwuiRendererOption | null>(null);
  const [gpuProbe] = useState(() => probeBrowserGpuHonest());

  const safeUserCandidates = state.packages.filter((p) => !p.critical);

  const toggleSetting = async (
    label: string,
    key: 'wifiScanThrottling' | 'showTouches' | 'warmLight' | 'alwaysOnDisplay',
    commandBase: string,
    nextVal: boolean,
    moduleId = 'atlas.telemetry_touch_storage_suite',
  ) => {
    const before = state.settings[key];
    await executePsevj({
      action: `${label}: ${nextVal ? 'activado' : 'desactivado'}`,
      moduleId,
      command: `${commandBase} ${nextVal ? '1' : '0'}`,
      risk: key === 'alwaysOnDisplay' ? 'Normal' : 'Seguro',
      requiresUid2000: false,
      keyPath: `settings.${key}`,
      beforeValue: before,
      afterValue: nextVal,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({ ...s, settings: { ...s.settings, [key]: nextVal } }),
    });
  };

  const toggleBlur = async (nextBlur: boolean) => {
    const before = state.settings.windowBlur;
    await executePsevj({
      action: `${isBeginner ? 'Desenfoque visual' : 'Blur de ventanas'} → ${nextBlur ? 'activado' : 'desactivado'}`,
      moduleId: 'atlas.telemetry_touch_storage_suite',
      command: `settings put global disable_window_blurs ${nextBlur ? '0' : '1'}`,
      risk: 'Seguro',
      requiresUid2000: false,
      keyPath: 'settings.windowBlur',
      beforeValue: before,
      afterValue: nextBlur,
      probeStatus: 'APPLIED_NO_PROBE',
      diagnosticDetail: isBeginner
        ? 'Aplicado en vista previa sin comprobación posterior (solo real en Android).'
        : 'EffectVerifier valida WindowManager.isCrossWindowBlurEnabled (API 31+).',
      apply: (s) => ({ ...s, settings: { ...s.settings, windowBlur: nextBlur } }),
    });
  };

  const setAnimation = async (scale: AnimationScale) => {
    const before = state.settings.animationScale;
    await executePsevj({
      action: isBeginner ? `Velocidad visual → ${scale === '1.0' ? 'Normal (fábrica)' : scale === '0.0' ? 'Instantánea' : 'Rápida'}` : `Escalas de animación → ${scale}x`,
      moduleId: 'atlas.animation_scale_override',
      command: `settings put global window_animation_scale ${scale}`,
      risk: 'Seguro',
      requiresUid2000: false,
      keyPath: 'settings.animationScale',
      beforeValue: before,
      afterValue: scale,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({
        ...s,
        activeProfileId: 'personalizado',
        preferredAnimationScale: scale,
        settings: { ...s.settings, animationScale: scale },
      }),
    });
  };

  const setRefresh = async (mode: RefreshMode) => {
    const before = state.settings.refreshMode;
    await executePsevj({
      action: isBeginner ? `Suavidad de pantalla → ${mode === '60' ? 'Ahorro' : mode === '90' ? 'Equilibrio' : 'Alta'}` : `Frecuencia máxima de pantalla → ${mode} Hz`,
      moduleId: 'atlas.telemetry_touch_storage_suite',
      command: `settings put system peak_refresh_rate ${mode}`,
      risk: 'Normal',
      requiresUid2000: false,
      keyPath: 'settings.refreshMode',
      beforeValue: before,
      afterValue: mode,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({ ...s, settings: { ...s.settings, refreshMode: mode } }),
    });
  };

  const handleRestorePerformanceFactory = async () => {
    await executePsevj({
      action: 'Restaurar ajustes de rendimiento a fábrica',
      moduleId: 'atlas.performance_reset',
      command: 'atlas performance reset-factory',
      risk: 'Seguro',
      skipAllowlist: true,
      keyPath: 'profile.snapshot',
      beforeValue: {
        animationScale: state.settings.animationScale,
        refreshMode: state.settings.refreshMode,
        fixedPerformance: state.settings.fixedPerformance,
        lowPower: state.settings.lowPower,
        cachedFreezer: state.settings.cachedFreezer,
      },
      afterValue: { animationScale: '1.0', refreshMode: '120', fixedPerformance: false, lowPower: false, cachedFreezer: 'device_default' },
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({
        ...s,
        activeProfileId: 'equilibrado',
        preferredAnimationScale: null,
        settings: {
          ...s.settings,
          animationScale: '1.0',
          refreshMode: '120',
          fixedPerformance: false,
          lowPower: false,
          cachedFreezer: 'device_default',
        },
      }),
    });
  };

  const executeAutoDnsSwitch = async (profile: DnsProfileSpec) => {
    await executePsevj({
      action: `Filtro de internet → ${humanizeForBeginners(profile.name, isBeginner)}`,
      moduleId: 'atlas.dns',
      command: 'settings put global private_dns_mode opportunistic',
      risk: 'Normal',
      requiresUid2000: false,
      keyPath: 'settings.privateDnsHost',
      beforeValue: state.settings.privateDnsHost,
      afterValue: '',
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({
        ...s,
        settings: {
          ...s.settings,
          selectedDnsProfileId: profile.id,
          privateDnsHost: '',
          privateDnsProtected: false,
        },
      }),
    });
    setDnsDraft('');
  };

  const applyDnsProfile = async (profile: DnsProfileSpec) => {
    if (profile.mode === 'automatic') {
      if (state.settings.privateDnsHost.trim()) {
        setPendingAutoDns(profile);
        return;
      }
      await executeAutoDnsSwitch(profile);
      return;
    }

    await executePsevj({
      action: `Filtro de internet → ${humanizeForBeginners(profile.name, isBeginner)}`,
      moduleId: 'atlas.dns',
      command: `settings put global private_dns_specifier ${profile.hostname}`,
      risk: 'Normal',
      requiresUid2000: false,
      keyPath: 'settings.privateDnsHost',
      beforeValue: state.settings.privateDnsHost,
      afterValue: profile.hostname,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({
        ...s,
        settings: {
          ...s.settings,
          selectedDnsProfileId: profile.id,
          privateDnsHost: profile.hostname,
          privateDnsProtected: true,
        },
      }),
    });
    setDnsDraft(profile.hostname);
  };

  const probeDnsLatency = async (profile: DnsProfileSpec) => {
    if (!profile.hostname) {
      setDnsLatency((prev) => ({ ...prev, [profile.id]: 'Automático del operador' }));
      return;
    }
    setDnsLatency((prev) => ({ ...prev, [profile.id]: 'Midiendo…' }));
    const t0 = performance.now();
    try {
      await fetch(`https://cloudflare-dns.com/dns-query?name=${encodeURIComponent(profile.hostname)}&type=A`, {
        headers: { Accept: 'application/dns-json' },
      });
      const ms = Math.round(performance.now() - t0);
      setDnsLatency((prev) => ({ ...prev, [profile.id]: `Respuesta web ~${ms} ms (en Android mide directo)` }));
    } catch {
      setDnsLatency((prev) => ({ ...prev, [profile.id]: 'Solo medible en Android' }));
    }
  };

  const runBrowserBenchmark = async () => {
    setBenching(true);
    await new Promise((r) => setTimeout(r, 40));

    const t0 = performance.now();
    let acc = 0;
    for (let i = 1; i <= 250000; i++) {
      acc += Math.sqrt(i) * Math.sin(i * 0.001);
    }
    const cpuMs = Math.round((performance.now() - t0) * 100) / 100;

    const m0 = performance.now();
    const arr = new Float64Array(100000);
    for (let i = 0; i < arr.length; i++) arr[i] = i + acc * 0.000001;
    const memOps = Math.round(arr.length / Math.max(0.1, performance.now() - m0));

    const io0 = performance.now();
    const key = 'atlas_bench_tmp';
    const payload = JSON.stringify({ sample: 'x'.repeat(2048), ts: Date.now() });
    for (let i = 0; i < 40; i++) {
      localStorage.setItem(key, payload);
      localStorage.getItem(key);
    }
    localStorage.removeItem(key);
    const ioMs = Math.round((performance.now() - io0) * 100) / 100;

    setBenchResult({ cpuMs, memOps, ioMs, at: new Date().toLocaleTimeString() });
    setBenching(false);
    pushToast('Benchmark real en navegador completado.', 'ok');
  };

  const logEntries = state.journal.slice(0, 18).filter((j) => {
    if (!logFilter.trim()) return true;
    const q = logFilter.toLowerCase();
    return (
      j.command.toLowerCase().includes(q) ||
      j.status.toLowerCase().includes(q) ||
      j.moduleId.toLowerCase().includes(q)
    );
  });

  const meta = CATEGORY_TITLES[category];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">{meta.title}</h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            {isBeginner ? meta.subtitleBeginner : meta.subtitleAdv}
          </p>
        </div>

        <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
          {([
            { id: 'pantalla', label: 'Pantalla' },
            { id: 'rendimiento', label: 'Rendimiento' },
            { id: 'apps', label: 'Apps y permisos' },
            ...(isBeginner ? [] : [{ id: 'avanzado' as const, label: 'Avanzado' }]),
          ] as const).map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => setCategory(item.id)}
              className={`px-3 py-2 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[38px] whitespace-nowrap ac-focus ${
                category === item.id ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
              }`}
            >
              {item.label}
            </button>
          ))}
        </div>
      </div>

      {/* CATEGORÍA: PANTALLA */}
      {category === 'pantalla' && (
        <div className="space-y-6">
          <BankAndDisplayPanel mode="display" />

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            {/* Suavidad, desenfoque, luz cálida, toques y AOD */}
            <div className="ac-surface p-6 space-y-5">
              <div className="flex items-center justify-between gap-2">
                <h2 className="font-display text-lg font-semibold">
                  {isBeginner ? 'Suavidad y cuidado visual' : 'Refresco, blur y confort de pantalla'}
                </h2>
                <button
                  type="button"
                  onClick={handleRestorePerformanceFactory}
                  className="ac-btn-secondary px-2.5 py-1 text-[11px] font-medium inline-flex items-center gap-1 ac-focus"
                >
                  <RotateCcw className="w-3 h-3" />
                  Restaurar de fábrica
                </button>
              </div>

              <div className="space-y-2">
                <div className="flex items-center justify-between text-xs">
                  <span className="text-[var(--ac-ink-muted)]">
                    {isBeginner ? 'Suavidad de pantalla' : 'Tasa de refresco del panel (peak_refresh_rate)'}
                  </span>
                  <span className="font-mono-tabular font-semibold">
                    {isBeginner
                      ? state.settings.refreshMode === '60'
                        ? 'Ahorro'
                        : state.settings.refreshMode === '90'
                          ? 'Equilibrio'
                          : 'Alta'
                      : `${state.settings.refreshMode} Hz`}
                  </span>
                </div>
                <div className="grid grid-cols-3 gap-2">
                  {(['60', '90', '120'] as RefreshMode[]).map((hz) => (
                    <button
                      key={hz}
                      type="button"
                      onClick={() => setRefresh(hz)}
                      className={`py-2 text-xs rounded-[var(--ac-radius-sm)] border min-h-[40px] ac-focus ${
                        state.settings.refreshMode === hz
                          ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] font-semibold'
                          : 'border-[var(--ac-border)]'
                      }`}
                    >
                      {isBeginner ? (hz === '60' ? 'Ahorro' : hz === '90' ? 'Equilibrio' : 'Alta') : `${hz} Hz`}
                    </button>
                  ))}
                </div>
              </div>

              <div className="divide-y divide-[var(--ac-border)]">
                <label className="flex items-center justify-between gap-4 py-3 cursor-pointer">
                  <span className="text-sm">{isBeginner ? 'Desenfoque visual' : 'Blur de ventanas (API 31+)'}</span>
                  <input
                    type="checkbox"
                    checked={state.settings.windowBlur}
                    onChange={(e) => toggleBlur(e.target.checked)}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>
                <label className="flex items-center justify-between gap-4 py-3 cursor-pointer">
                  <span className="text-sm">Luz cálida / descanso visual</span>
                  <input
                    type="checkbox"
                    checked={state.settings.warmLight}
                    onChange={(e) => toggleSetting('Luz cálida', 'warmLight', 'settings put secure night_display_activated', e.target.checked)}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>
                <label className="flex items-center justify-between gap-4 py-3 cursor-pointer">
                  <span className="text-sm">Mostrar toques</span>
                  <input
                    type="checkbox"
                    checked={state.settings.showTouches}
                    onChange={(e) => toggleSetting('Mostrar toques', 'showTouches', 'settings put system show_touches', e.target.checked)}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>
                <label className="flex items-center justify-between gap-4 py-3 cursor-pointer">
                  <span className="text-sm">{isBeginner ? 'Pantalla siempre activa' : 'Always On Display'}</span>
                  <input
                    type="checkbox"
                    checked={state.settings.alwaysOnDisplay}
                    onChange={(e) => toggleSetting('Always On Display', 'alwaysOnDisplay', 'settings put secure doze_always_on', e.target.checked)}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>
              </div>

              {onNavigate && (
                <button
                  type="button"
                  onClick={() => onNavigate({ section: 'sistema' })}
                  className="ac-btn-secondary w-full py-2.5 text-xs font-semibold ac-focus"
                >
                  Abrir todos los temas Claro / Oscuro →
                </button>
              )}
            </div>

            {/* HUD Flotante + Mira para juegos */}
            <div className="ac-surface p-6 space-y-4">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <Crosshair className="w-4 h-4 text-[var(--ac-accent)]" />
                    <h2 className="font-display text-lg font-semibold">
                      {isBeginner ? 'Panel flotante y mira para juegos' : 'HUD Flotante Compose + Mira Táctica'}
                    </h2>
                  </div>
                  <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                    {isBeginner
                      ? 'Píldora compacta que puedes arrastrar sin tapar los controles ni las barras.'
                      : 'Píldora arrastrable + panel instantáneo + retícula central FLAG_NOT_TOUCHABLE.'}
                  </p>
                </div>
                <input
                  type="checkbox"
                  aria-label="Activar HUD flotante por defecto"
                  checked={state.apexConfig.overlayEnabled}
                  onChange={(e) => {
                    const next = e.target.checked;
                    setState((prev) => ({
                      ...prev,
                      apexConfig: { ...prev.apexConfig, overlayEnabled: next },
                    }));
                  }}
                  className="h-4 w-4 accent-[var(--ac-accent)] mt-1"
                />
              </div>

              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={() => {
                    executePsevj({
                      action: 'Mostrar panel flotante de juegos',
                      moduleId: 'atlas.hud',
                      command: 'atlas hud show',
                      risk: 'Seguro',
                      skipAllowlist: true,
                      keyPath: 'apex.overlayLiveVisible',
                      beforeValue: state.apexConfig.overlayLiveVisible,
                      afterValue: true,
                      probeStatus: 'VERIFIED_WITH_PROBE',
                      apply: (prev) => ({
                        ...prev,
                        apexConfig: { ...prev.apexConfig, overlayLiveVisible: true },
                      }),
                    });
                  }}
                  className="ac-btn-primary px-4 py-2 text-xs font-semibold min-h-[38px] ac-focus"
                >
                  Mostrar panel
                </button>
                <button
                  type="button"
                  onClick={() => {
                    executePsevj({
                      action: 'Ocultar panel flotante y mira',
                      moduleId: 'atlas.hud',
                      command: 'atlas hud hide',
                      risk: 'Seguro',
                      skipAllowlist: true,
                      keyPath: 'apex.overlayLiveVisible',
                      beforeValue: state.apexConfig.overlayLiveVisible,
                      afterValue: false,
                      probeStatus: 'VERIFIED_WITH_PROBE',
                      apply: (prev) => ({
                        ...prev,
                        apexConfig: {
                          ...prev.apexConfig,
                          overlayLiveVisible: false,
                          crosshair: { ...prev.apexConfig.crosshair, enabled: false },
                        },
                      }),
                    });
                  }}
                  className="ac-btn-secondary px-4 py-2 text-xs font-medium min-h-[38px] ac-focus"
                >
                  Desactivar panel
                </button>
              </div>

              <div className="pt-3 border-t border-[var(--ac-border)] space-y-3">
                <div className="space-y-1.5">
                  <span className="text-xs font-medium text-[var(--ac-ink-muted)] block">Modo del HUD</span>
                  <div className="grid grid-cols-3 gap-1 p-1 rounded-full bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
                    {([
                      { id: 'minimal', label: 'Píldora mínima' },
                      { id: 'compact', label: 'Compacto' },
                      { id: 'expanded', label: 'Expandido' },
                    ] as const).map((m) => {
                      const activeMode: HudDisplayMode = normalizeHudMode(
                        state.apexConfig.overlayDisplayMode,
                        state.apexConfig.overlayCollapsed,
                      );
                      return (
                        <button
                          key={m.id}
                          type="button"
                          onClick={() =>
                            setState((prev) => ({
                              ...prev,
                              apexConfig: {
                                ...prev.apexConfig,
                                overlayDisplayMode: m.id,
                                overlayCollapsed: m.id !== 'expanded',
                              },
                            }))
                          }
                          className={`px-2 py-1.5 rounded-full text-xs font-semibold transition-colors ac-focus ${
                            activeMode === m.id
                              ? 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)]'
                              : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                          }`}
                        >
                          {m.label}
                        </button>
                      );
                    })}
                  </div>
                </div>

                <label className="flex items-center justify-between gap-3 text-xs">
                  <span className="font-medium text-[var(--ac-ink)]">Tamaño real del HUD</span>
                  <div className="flex items-center gap-2">
                    <input
                      type="range"
                      min={HUD_MIN_SCALE}
                      max={HUD_MAX_SCALE}
                      step={0.05}
                      value={clampHudScale(state.apexConfig.overlayScale)}
                      aria-label="Tamaño real del HUD"
                      onChange={(e) => {
                        const next = clampHudScale(parseFloat(e.target.value));
                        setState((prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, overlayScale: next },
                        }));
                      }}
                      className="w-28 accent-[var(--ac-accent)]"
                    />
                    <span className="font-mono-tabular w-10 text-right">
                      {Math.round(clampHudScale(state.apexConfig.overlayScale) * 100)}%
                    </span>
                  </div>
                </label>

                <div className="flex items-center justify-between gap-3">
                  <span className="text-sm font-medium">
                    {isBeginner ? 'Imán en los bordes' : 'Ajuste magnético a bordes'}
                  </span>
                  <AtlasSwitch
                    checked={state.apexConfig.overlaySnapEdges ?? true}
                    label="Ajuste magnético a bordes del HUD"
                    onChange={(checked) =>
                      setState((prev) => ({
                        ...prev,
                        apexConfig: { ...prev.apexConfig, overlaySnapEdges: checked },
                      }))
                    }
                  />
                </div>

                <label className="flex items-center justify-between gap-3 cursor-pointer">
                  <span className="text-sm font-medium">{isBeginner ? 'Mira central para juegos' : 'Mira Táctica (Crosshair)'}</span>
                  <input
                    type="checkbox"
                    checked={state.apexConfig.crosshair.enabled}
                    onChange={(e) => {
                      const checked = e.target.checked;
                      setState((prev) => ({
                        ...prev,
                        apexConfig: {
                          ...prev.apexConfig,
                          crosshair: { ...prev.apexConfig.crosshair, enabled: checked },
                        },
                      }));
                    }}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>

                <div className="grid grid-cols-3 gap-2">
                  {([
                    { id: 'dot', label: 'Punto' },
                    { id: 'cross', label: 'Cruz' },
                    { id: 'circle', label: 'Círculo' },
                  ] as { id: CrosshairStyle; label: string }[]).map((st) => (
                    <button
                      key={st.id}
                      type="button"
                      onClick={() =>
                        setState((prev) => ({
                          ...prev,
                          apexConfig: {
                            ...prev.apexConfig,
                            crosshair: { ...prev.apexConfig.crosshair, style: st.id },
                          },
                        }))
                      }
                      className={`py-2 text-xs font-medium rounded-[var(--ac-radius-sm)] border min-h-[38px] ac-focus ${
                        state.apexConfig.crosshair.style === st.id
                          ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                          : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                      }`}
                    >
                      {st.label}
                    </button>
                  ))}
                </div>

                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div className="flex items-center gap-2">
                    <span className="text-xs text-[var(--ac-ink-muted)]">Color:</span>
                    {['#3DD6A4', '#FF4D4F', '#F5A524', '#38BDF8', '#FFFFFF'].map((hex) => (
                      <button
                        key={hex}
                        type="button"
                        aria-label={`Color ${hex}`}
                        onClick={() =>
                          setState((prev) => ({
                            ...prev,
                            apexConfig: {
                              ...prev.apexConfig,
                              crosshair: { ...prev.apexConfig.crosshair, colorHex: hex },
                            },
                          }))
                        }
                        className={`w-6 h-6 rounded-full border-2 ${
                          state.apexConfig.crosshair.colorHex === hex
                            ? 'border-[var(--ac-ink)] scale-110'
                            : 'border-[var(--ac-border)]'
                        }`}
                        style={{ backgroundColor: hex }}
                      />
                    ))}
                  </div>

                  <label className="flex items-center gap-2 text-xs text-[var(--ac-ink-muted)]">
                    <span>Tamaño: {state.apexConfig.crosshair.sizeDp}</span>
                    <input
                      type="range"
                      min={12}
                      max={48}
                      value={state.apexConfig.crosshair.sizeDp}
                      onChange={(e) => {
                        const sizeDp = Number(e.target.value);
                        setState((prev) => ({
                          ...prev,
                          apexConfig: {
                            ...prev.apexConfig,
                            crosshair: { ...prev.apexConfig.crosshair, sizeDp },
                          },
                        }));
                      }}
                      className="accent-[var(--ac-accent)]"
                    />
                  </label>
                </div>

                <label className="flex items-center justify-between gap-3 pt-2 border-t border-[var(--ac-border)] cursor-pointer">
                  <div>
                    <span className="text-sm font-medium block">
                      {isBeginner ? 'Cuidar pantalla de marcas fijas' : 'Protección OLED (Pixel Shift ±2 px)'}
                    </span>
                    <span className="text-[11px] text-[var(--ac-ink-muted)]">
                      Mueve suavemente el panel flotante cada poco tiempo para proteger la pantalla.
                    </span>
                  </div>
                  <input
                    type="checkbox"
                    checked={state.apexConfig.oledPixelShiftEnabled}
                    onChange={(e) => {
                      const checked = e.target.checked;
                      executePsevj({
                        action: `Protección de pantalla: ${checked ? 'activada' : 'desactivada'}`,
                        moduleId: 'atlas.hud_oled',
                        command: `atlas oled-shift ${checked ? '1' : '0'}`,
                        risk: 'Seguro',
                        skipAllowlist: true,
                        keyPath: 'apex.oledPixelShiftEnabled',
                        beforeValue: state.apexConfig.oledPixelShiftEnabled,
                        afterValue: checked,
                        probeStatus: 'VERIFIED_WITH_PROBE',
                        apply: (prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, oledPixelShiftEnabled: checked },
                        }),
                      });
                    }}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>
              </div>
            </div>
          </div>

          {/* Renderizado GPU HWUI, controladores propietarios honestos y Servicios en ejecución */}
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            <div className="lg:col-span-7 ac-surface p-6 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <Cpu className="w-4 h-4 text-[var(--ac-accent)]" />
                  <h2 className="font-display text-lg font-semibold">Renderizado GPU (HWUI) y controladores</h2>
                </div>
                <span className="text-[11px] font-mono-tabular px-2.5 py-0.5 rounded-full bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
                  {state.settings.hwuiRendererOverride ?? 'Predeterminado'}
                </span>
              </div>

              <div className="p-3.5 rounded-[14px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] text-xs space-y-1">
                <p>
                  Familia detectada: <strong>{gpuProbe.gpuFamily}</strong> ·{' '}
                  <span className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)]">{gpuProbe.webglVersion}</span>
                </p>
                <p className="text-[11px] text-[var(--ac-ink-muted)] break-all">
                  Renderizador actual (navegador): <span className="text-[var(--ac-ink)]">{gpuProbe.rendererText}</span>
                </p>
                <p className="text-[11px] text-[var(--ac-warn)] leading-snug pt-1">
                  {gpuProbe.proprietaryDriverNotice}
                </p>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                {HWUI_RENDERER_OPTIONS.map((opt) => {
                  const active = (state.settings.hwuiRendererOverride ?? null) === opt.propValue;
                  return (
                    <button
                      key={opt.id}
                      type="button"
                      onClick={() => {
                        if (opt.propValue === null) {
                          executePsevj({
                            action: 'Restaurar renderizador GPU predeterminado del fabricante',
                            moduleId: 'atlas.hwui_renderer',
                            command: 'atlas hwui default',
                            risk: 'Normal',
                            skipAllowlist: true,
                            keyPath: 'settings.hwuiRendererOverride',
                            beforeValue: state.settings.hwuiRendererOverride ?? null,
                            afterValue: null,
                            probeStatus: 'NOT_APPLICABLE',
                            apply: (s) => ({
                              ...s,
                              settings: { ...s.settings, hwuiRendererOverride: null },
                            }),
                          });
                        } else {
                          setPendingHwui(opt);
                        }
                      }}
                      className={`p-3 rounded-[14px] border text-left transition-colors ac-focus ${
                        active
                          ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                          : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] hover:border-[var(--ac-border-strong)]'
                      }`}
                    >
                      <p className="text-xs font-semibold text-[var(--ac-ink)]">{opt.label}</p>
                      <p className="text-[11px] text-[var(--ac-ink-muted)] mt-0.5 leading-snug">{opt.description}</p>
                      <p className="text-[10px] font-mono-tabular text-[var(--ac-accent)] mt-1">{opt.requirementNote}</p>
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="lg:col-span-5 ac-surface p-6 flex flex-col justify-between gap-4">
              <div className="space-y-2.5">
                <div className="flex items-center gap-2">
                  <Activity className="w-4 h-4 text-[var(--ac-accent)]" />
                  <h2 className="font-display text-lg font-semibold">Servicios y Opciones avanzadas</h2>
                </div>
                <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                  Abre el monitor real de <strong>Servicios en ejecución</strong> de Android o entra al registro de <strong>Opciones de desarrollador</strong> dividido en 9 áreas con valores Normal, Óptimo y Revertir.
                </p>
              </div>
              <div className="flex flex-col gap-2">
                <button
                  type="button"
                  onClick={() =>
                    pushToast(
                      'En Android abre directamente RunningServices (Servicios en ejecución) o hace respaldo seguro a Opciones de desarrollador.',
                      'info',
                    )
                  }
                  className="ac-btn-secondary px-4 py-2.5 text-xs font-semibold min-h-[40px] inline-flex items-center justify-center gap-1.5 ac-focus"
                >
                  <Activity className="w-3.5 h-3.5" />
                  <span>Abrir Servicios en ejecución (Android)</span>
                </button>
                {onNavigate && (
                  <button
                    type="button"
                    onClick={() => onNavigate({ section: 'desarrollador' })}
                    className="ac-btn-primary px-4 py-2.5 text-xs font-bold min-h-[40px] ac-focus"
                  >
                    Abrir Opciones de desarrollador (9 áreas) →
                  </button>
                )}
              </div>
            </div>
          </div>
        </div>
      )}

      {/* CATEGORÍA: RENDIMIENTO */}
      {category === 'rendimiento' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-7 space-y-6">
            <div className="ac-surface p-6 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="font-display text-lg font-semibold">
                  {isBeginner ? 'Velocidad visual de ventanas' : 'Escalas de animación (3 claves)'}
                </h2>
                <button
                  type="button"
                  onClick={handleRestorePerformanceFactory}
                  className="ac-btn-secondary px-3 py-1.5 text-xs font-medium inline-flex items-center gap-1 ac-focus"
                >
                  <RotateCcw className="w-3.5 h-3.5" />
                  Restaurar de fábrica
                </button>
              </div>

              <div className="grid grid-cols-5 gap-2">
                {(['0.0', '0.1', '0.2', '0.5', '1.0'] as AnimationScale[]).map((sc) => (
                  <button
                    key={sc}
                    type="button"
                    onClick={() => setAnimation(sc)}
                    className={`py-2 text-xs rounded-[var(--ac-radius-sm)] border min-h-[40px] ac-focus ${
                      state.settings.animationScale === sc
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] font-semibold'
                        : 'border-[var(--ac-border)]'
                    }`}
                  >
                    {isBeginner
                      ? sc === '1.0'
                        ? 'Normal'
                        : sc === '0.5'
                          ? 'Ágil'
                          : sc === '0.2'
                            ? 'Rápida'
                            : sc === '0.1'
                              ? 'Muy rápida'
                              : 'Instant.'
                      : `${sc}x`}
                  </button>
                ))}
              </div>
            </div>

            <div className="ac-surface p-6 space-y-4">
              <div>
                <h2 className="font-display text-lg font-semibold">
                  {isBeginner ? 'Ajustes de batería y fluidez' : 'Potencia fija, ahorro y mantenimiento'}
                </h2>
                <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                  Todos los interruptores pueden encenderse, apagarse y revertirse desde el Diario.
                </p>
              </div>

              {state.settings.lowPower && state.settings.fixedPerformance && (
                <p className="text-xs text-[var(--ac-warn)] font-medium">
                  Anti-conflictos: Ahorro y Rendimiento fijo estaban activos al mismo tiempo; desactiva uno para evitar calor innecesario.
                </p>
              )}

              <div className="divide-y divide-[var(--ac-border)]">
                <label className="flex items-center justify-between gap-4 py-3 cursor-pointer">
                  <div>
                    <span className="text-sm font-medium block">
                      {isBeginner ? 'Pausar apps inactivas automáticamente' : 'App Freezer (cached_apps_freezer)'}
                    </span>
                  </div>
                  <input
                    type="checkbox"
                    checked={state.settings.cachedFreezer === 'enabled'}
                    onChange={(e) => {
                      const next = e.target.checked ? 'enabled' : 'device_default';
                      executePsevj({
                        action: `Pausar apps inactivas → ${e.target.checked ? 'Activado' : 'Automático'}`,
                        moduleId: 'atlas.system_actions',
                        command: `settings put global cached_apps_freezer ${next}`,
                        risk: 'Normal',
                        requiresUid2000: false,
                        keyPath: 'settings.cachedFreezer',
                        beforeValue: state.settings.cachedFreezer,
                        afterValue: next,
                        probeStatus: 'APPLIED_NO_PROBE',
                        apply: (s) => ({ ...s, settings: { ...s.settings, cachedFreezer: next } }),
                      });
                    }}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>

                <label className="flex items-center justify-between gap-4 py-3 cursor-pointer">
                  <div>
                    <span className="text-sm font-medium block">
                      {isBeginner ? 'Potencia fija al jugar' : 'Rendimiento fijo sostenido'}
                    </span>
                  </div>
                  <input
                    type="checkbox"
                    checked={state.settings.fixedPerformance}
                    onChange={(e) => {
                      const next = e.target.checked;
                      executePsevj({
                        action: `Potencia fija → ${next ? 'Activada' : 'Desactivada'}`,
                        moduleId: 'atlas.system_actions',
                        command: `cmd power set-fixed-performance-mode-enabled ${next}`,
                        risk: 'Avanzado',
                        requiresUid2000: false,
                        keyPath: 'settings.fixedPerformance',
                        beforeValue: state.settings.fixedPerformance,
                        afterValue: next,
                        probeStatus: 'APPLIED_NO_PROBE',
                        apply: (s) => ({
                          ...s,
                          settings: { ...s.settings, fixedPerformance: next, lowPower: next ? false : s.settings.lowPower },
                        }),
                      });
                    }}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>

                <label className="flex items-center justify-between gap-4 py-3 cursor-pointer">
                  <div>
                    <span className="text-sm font-medium block">
                      {isBeginner ? 'Ahorro de batería del sistema' : 'Ahorro sistema (low_power)'}
                    </span>
                  </div>
                  <input
                    type="checkbox"
                    checked={state.settings.lowPower}
                    onChange={(e) => {
                      const next = e.target.checked;
                      executePsevj({
                        action: `Ahorro de batería → ${next ? 'Activado' : 'Desactivado'}`,
                        moduleId: 'atlas.system_actions',
                        command: `settings put global low_power ${next ? '1' : '0'}`,
                        risk: 'Normal',
                        requiresUid2000: false,
                        keyPath: 'settings.lowPower',
                        beforeValue: state.settings.lowPower,
                        afterValue: next,
                        probeStatus: 'APPLIED_NO_PROBE',
                        apply: (s) => ({
                          ...s,
                          settings: { ...s.settings, lowPower: next, fixedPerformance: next ? false : s.settings.fixedPerformance },
                        }),
                      });
                    }}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>

                <label className="flex items-center justify-between gap-4 py-3 cursor-pointer">
                  <span className="text-sm font-medium">Reducir escaneo Wi-Fi en espera</span>
                  <input
                    type="checkbox"
                    checked={state.settings.wifiScanThrottling}
                    onChange={(e) => toggleSetting('Limitación de escaneo Wi-Fi', 'wifiScanThrottling', 'settings put global wifi_scan_throttle_enabled', e.target.checked)}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>
              </div>

              <div className="flex flex-wrap gap-2 pt-2">
                {onNavigate && (
                  <button
                    type="button"
                    onClick={() => onNavigate({ section: 'limpiar', limpiarTab: 'memoria' })}
                    className="ac-btn-primary px-4 py-2 text-xs font-semibold min-h-[38px] ac-focus"
                  >
                    Ir a Liberar memoria RAM →
                  </button>
                )}
                <button
                  type="button"
                  onClick={() =>
                    executePsevj({
                      action: 'Optimización de aplicaciones (solo en Android)',
                      moduleId: 'atlas.system_actions',
                      command: 'cmd package bg-dexopt-job',
                      risk: 'Avanzado',
                      requiresUid2000: false,
                      reversible: false,
                      probeStatus: 'APPLIED_NO_PROBE',
                      apply: (s) => s,
                    })
                  }
                  className="ac-btn-secondary px-4 py-2 text-xs font-medium min-h-[38px] ac-focus"
                >
                  {isBeginner ? 'Optimizar apps en carga' : 'Compilar ART (bg-dexopt)'}
                </button>
                <button
                  type="button"
                  onClick={() =>
                    executePsevj({
                      action: 'Contraer panel superior',
                      moduleId: 'atlas.system_actions',
                      command: 'cmd statusbar collapse',
                      risk: 'Seguro',
                      requiresUid2000: false,
                      reversible: false,
                      probeStatus: 'APPLIED_NO_PROBE',
                      apply: (s) => s,
                    })
                  }
                  className="ac-btn-secondary px-4 py-2 text-xs font-medium min-h-[38px] ac-focus"
                >
                  Contraer cortina
                </button>
              </div>
            </div>
          </div>

          <div className="lg:col-span-5 space-y-6">
            {/* Benchmark + Conexión para juegos */}
            <div className="ac-surface p-6 space-y-4">
              <div className="flex items-center gap-2">
                <Activity className="w-4 h-4 text-[var(--ac-accent)]" />
                <h2 className="font-display text-lg font-semibold">Medición real de rendimiento</h2>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                Ejecuta una medición real de cálculo, memoria y almacenamiento en este dispositivo sin inventar puntuaciones.
              </p>
              <button
                type="button"
                onClick={runBrowserBenchmark}
                disabled={benching}
                className="ac-btn-primary px-5 py-2.5 text-sm font-medium min-h-[44px] ac-focus"
              >
                {benching ? 'Midiendo…' : 'Ejecutar medición real'}
              </button>

              {benchResult && (
                <div className="grid grid-cols-3 gap-3 pt-2">
                  <div className="ac-surface-muted p-3">
                    <p className="text-[11px] text-[var(--ac-ink-muted)]">Cálculo</p>
                    <p className="font-mono-tabular text-base font-semibold mt-0.5">{benchResult.cpuMs} ms</p>
                  </div>
                  <div className="ac-surface-muted p-3">
                    <p className="text-[11px] text-[var(--ac-ink-muted)]">Memoria</p>
                    <p className="font-mono-tabular text-base font-semibold mt-0.5">{benchResult.memOps} k/ms</p>
                  </div>
                  <div className="ac-surface-muted p-3">
                    <p className="text-[11px] text-[var(--ac-ink-muted)]">Guardado</p>
                    <p className="font-mono-tabular text-base font-semibold mt-0.5">{benchResult.ioMs} ms</p>
                  </div>
                </div>
              )}
            </div>

            <div className="ac-surface p-6 space-y-3">
              <div className="flex items-center gap-2">
                <Wifi className="w-4 h-4 text-[var(--ac-accent)]" />
                <h2 className="font-display text-lg font-semibold">
                  {isBeginner ? 'Conexión estable y No Molestar al jugar' : 'Wi-Fi Baja Latencia, DND y Game Overlay'}
                </h2>
              </div>
              <div className="divide-y divide-[var(--ac-border)]">
                <label className="flex items-center justify-between gap-4 py-2.5 cursor-pointer">
                  <span className="text-sm font-medium">{isBeginner ? 'Wi-Fi estable para juegos' : 'WifiLock Baja Latencia'}</span>
                  <input
                    type="checkbox"
                    checked={state.apexConfig.wifiLowLatencyEnabled}
                    onChange={(e) => {
                      const checked = e.target.checked;
                      executePsevj({
                        action: `Wi-Fi estable para juegos: ${checked ? 'activado' : 'desactivado'}`,
                        moduleId: 'atlas.apex_wifi',
                        command: `atlas wifi-low-latency ${checked ? '1' : '0'}`,
                        risk: 'Seguro',
                        skipAllowlist: true,
                        keyPath: 'apex.wifiLowLatencyEnabled',
                        beforeValue: state.apexConfig.wifiLowLatencyEnabled,
                        afterValue: checked,
                        probeStatus: 'APPLIED_NO_PROBE',
                        apply: (prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, wifiLowLatencyEnabled: checked },
                        }),
                      });
                    }}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>

                <label className="flex items-center justify-between gap-4 py-2.5 cursor-pointer">
                  <span className="text-sm font-medium">{isBeginner ? 'Silenciar avisos al jugar' : 'Política DND en partida'}</span>
                  <input
                    type="checkbox"
                    checked={state.apexConfig.dndPolicyInGameEnabled}
                    onChange={(e) => {
                      const checked = e.target.checked;
                      executePsevj({
                        action: `Silenciar avisos al jugar: ${checked ? 'activado' : 'desactivado'}`,
                        moduleId: 'atlas.apex_dnd',
                        command: `atlas game-dnd ${checked ? '1' : '0'}`,
                        risk: 'Seguro',
                        skipAllowlist: true,
                        keyPath: 'apex.dndPolicyInGameEnabled',
                        beforeValue: state.apexConfig.dndPolicyInGameEnabled,
                        afterValue: checked,
                        probeStatus: 'APPLIED_NO_PROBE',
                        apply: (prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, dndPolicyInGameEnabled: checked },
                        }),
                      });
                    }}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>

                <label className="flex items-center justify-between gap-4 py-2.5 cursor-pointer">
                  <span className="text-sm font-medium">{isBeginner ? 'Ajustar gráficos del juego sin encoger teclado' : 'Preferir Game Overlay 3D nativo'}</span>
                  <input
                    type="checkbox"
                    checked={state.apexConfig.preferNativeGameOverlay}
                    onChange={(e) => {
                      const checked = e.target.checked;
                      executePsevj({
                        action: `Gráficos del juego sin encoger teclado: ${checked ? 'activado' : 'desactivado'}`,
                        moduleId: 'atlas.apex_game_overlay',
                        command: `atlas game-overlay ${checked ? '1' : '0'}`,
                        risk: 'Seguro',
                        skipAllowlist: true,
                        keyPath: 'apex.preferNativeGameOverlay',
                        beforeValue: state.apexConfig.preferNativeGameOverlay,
                        afterValue: checked,
                        probeStatus: 'APPLIED_NO_PROBE',
                        apply: (prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, preferNativeGameOverlay: checked },
                        }),
                      });
                    }}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* CATEGORÍA: APPS Y PERMISOS */}
      {category === 'apps' && (
        <div className="space-y-6">
          <BankAndDisplayPanel mode="bank" />

          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            <div className="lg:col-span-7 space-y-6">
              {/* Cortafuegos por app y pausar apps */}
              <div className="ac-surface p-6 space-y-4">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <div className="flex items-center gap-2">
                      <Shield className="w-4 h-4 text-[var(--ac-accent)]" />
                      <h2 className="font-display text-lg font-semibold">
                        {isBeginner ? 'Bloquear internet a otras apps y pausarlas' : 'Cortafuegos VPN Local e Hibernación'}
                      </h2>
                    </div>
                    <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                      {isBeginner
                        ? 'Elige apps secundarias para cortar su internet mientras juegas o ponerlas en pausa. En Android cubre IPv4 e IPv6 y nunca toca tus juegos.'
                        : 'En Android usa túnel local dual-stack (10.0.0.2/32 + fd00:4154::2/128, rutas 0.0.0.0/0 y ::/0 con DNS local). En esta vista previa web no existe túnel real.'}
                    </p>
                  </div>
                  {onNavigate && (
                    <button
                      type="button"
                      onClick={() => onNavigate({ section: 'auditoria' })}
                      className="text-xs font-semibold text-[var(--ac-accent)] hover:underline shrink-0 ac-focus"
                    >
                      Permisos por app →
                    </button>
                  )}
                </div>

                <div className="space-y-2.5">
                  <div className="flex items-center justify-between gap-2 text-xs">
                    <span>
                      Apps sin internet: <strong>{state.apexConfig.firewallPackages.length}</strong> ·{' '}
                      <span className={state.apexConfig.firewallActive ? 'text-[var(--ac-warn)] font-semibold' : 'text-[var(--ac-ink-muted)]'}>
                        {state.apexConfig.firewallActive ? 'Configurado (solo se aplica en Android)' : 'Desactivado'}
                      </span>
                    </span>
                    <button
                      type="button"
                      onClick={() => setShowFirewallPicker((v) => !v)}
                      className="ac-btn-secondary px-3 py-1.5 text-xs ac-focus"
                    >
                      {showFirewallPicker ? 'Ocultar' : 'Elegir apps'}
                    </button>
                  </div>

                  {showFirewallPicker && (
                    <div className="ac-surface-muted p-3 space-y-1.5">
                      {safeUserCandidates.map((app) => {
                        const checked = state.apexConfig.firewallPackages.includes(app.packageName);
                        return (
                          <label key={app.id} className="flex items-center gap-2.5 text-xs cursor-pointer">
                            <input
                              type="checkbox"
                              checked={checked}
                              onChange={() =>
                                setState((prev) => ({
                                  ...prev,
                                  apexConfig: {
                                    ...prev.apexConfig,
                                    firewallPackages: checked
                                      ? prev.apexConfig.firewallPackages.filter((p) => p !== app.packageName)
                                      : [...prev.apexConfig.firewallPackages, app.packageName],
                                  },
                                }))
                              }
                              className="h-4 w-4 accent-[var(--ac-accent)]"
                            />
                            <span>{app.label}</span>
                            {!isBeginner && (
                              <span className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)]">{app.packageName}</span>
                            )}
                          </label>
                        );
                      })}
                    </div>
                  )}

                  <div className="flex gap-2">
                    <button
                      type="button"
                      disabled={state.apexConfig.firewallPackages.length === 0}
                      onClick={() => {
                        executePsevj({
                          action: `Activar cortafuegos para ${state.apexConfig.firewallPackages.length} app(s)`,
                          moduleId: 'atlas.firewall',
                          command: 'atlas firewall enable',
                          risk: 'Seguro',
                          skipAllowlist: true,
                          keyPath: 'apex.firewallActive',
                          beforeValue: state.apexConfig.firewallActive,
                          afterValue: true,
                          probeStatus: 'APPLIED_NO_PROBE',
                          apply: (prev) => ({
                            ...prev,
                            apexConfig: { ...prev.apexConfig, firewallActive: true },
                          }),
                        });
                      }}
                      className="ac-btn-primary px-4 py-2 text-xs font-semibold min-h-[38px] flex-1 disabled:opacity-50 ac-focus"
                    >
                      Activar cortafuegos
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        executePsevj({
                          action: 'Desactivar cortafuegos por app',
                          moduleId: 'atlas.firewall',
                          command: 'atlas firewall disable',
                          risk: 'Seguro',
                          skipAllowlist: true,
                          keyPath: 'apex.firewallActive',
                          beforeValue: state.apexConfig.firewallActive,
                          afterValue: false,
                          probeStatus: 'APPLIED_NO_PROBE',
                          apply: (prev) => ({
                            ...prev,
                            apexConfig: { ...prev.apexConfig, firewallActive: false },
                          }),
                        });
                      }}
                      className="ac-btn-secondary px-4 py-2 text-xs font-medium min-h-[38px] flex-1 ac-focus"
                    >
                      Desactivar
                    </button>
                  </div>
                </div>

                <div className="pt-3 border-t border-[var(--ac-border)] space-y-2.5">
                  <div className="flex items-center justify-between gap-2 text-xs">
                    <span>
                      Apps elegidas para pausar: <strong>{state.apexConfig.hibernationPackages.length}</strong>
                    </span>
                    <button
                      type="button"
                      onClick={() => setShowHibernationPicker((v) => !v)}
                      className="ac-btn-secondary px-3 py-1.5 text-xs ac-focus"
                    >
                      {showHibernationPicker ? 'Ocultar' : 'Elegir apps'}
                    </button>
                  </div>

                  {showHibernationPicker && (
                    <div className="ac-surface-muted p-3 space-y-1.5">
                      {safeUserCandidates.map((app) => {
                        const checked = state.apexConfig.hibernationPackages.includes(app.packageName);
                        return (
                          <label key={app.id} className="flex items-center gap-2.5 text-xs cursor-pointer">
                            <input
                              type="checkbox"
                              checked={checked}
                              onChange={() =>
                                setState((prev) => ({
                                  ...prev,
                                  apexConfig: {
                                    ...prev.apexConfig,
                                    hibernationPackages: checked
                                      ? prev.apexConfig.hibernationPackages.filter((p) => p !== app.packageName)
                                      : [...prev.apexConfig.hibernationPackages, app.packageName],
                                  },
                                }))
                              }
                              className="h-4 w-4 accent-[var(--ac-accent)]"
                            />
                            <span>{app.label}</span>
                          </label>
                        );
                      })}
                    </div>
                  )}

                  <button
                    type="button"
                    disabled={state.apexConfig.hibernationPackages.length === 0}
                    onClick={() => setConfirmIrreversiblePause(true)}
                    className="ac-btn-secondary w-full py-2 text-xs font-medium min-h-[38px] disabled:opacity-50 ac-focus"
                  >
                    Pausar apps elegidas (No se puede deshacer en curso)
                  </button>
                </div>
              </div>

              <OemAndDhizukuPanel />
            </div>

            {/* Filtro de internet seguro / DNS privado */}
            <div className="lg:col-span-5 space-y-6">
              <div className="ac-surface p-6 space-y-3">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <Lock className="w-4 h-4 text-[var(--ac-accent)]" />
                    <h3 className="font-display text-lg font-semibold">
                      {isBeginner ? 'Filtro de internet protegido' : 'DNS privado protegido'}
                    </h3>
                  </div>
                  <button
                    type="button"
                    onClick={() => setShowDnsInput((v) => !v)}
                    className="text-xs text-[var(--ac-accent)] hover:underline ac-focus"
                  >
                    {showDnsInput ? 'Ocultar' : 'Ver'}
                  </button>
                </div>
                <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                  Tu filtro de internet permanece oculto por defecto y nunca se cambia sin avisarte.
                </p>
                <input
                  type={showDnsInput ? 'text' : 'password'}
                  value={dnsDraft}
                  onChange={(e) => setDnsDraft(e.target.value)}
                  placeholder={isBeginner ? 'Dirección del filtro seguro' : 'dns.quad9.net'}
                  className="w-full px-3 py-2.5 text-sm font-mono-tabular rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                />
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => setConfirmDns(true)}
                    className="ac-btn-secondary flex-1 py-2.5 text-xs font-medium min-h-[42px] ac-focus"
                  >
                    {isBeginner ? 'Cambiar filtro' : 'Solicitar cambio DNS'}
                  </button>
                  <button
                    type="button"
                    onClick={() => setPendingAutoDns(DNS_PROFILES[0])}
                    className="ac-btn-secondary px-3 py-2.5 text-xs font-medium min-h-[42px] ac-focus"
                  >
                    Restaurar automático
                  </button>
                </div>
              </div>

              <div className="ac-surface p-6 space-y-3">
                <div className="flex items-center gap-2">
                  <Wifi className="w-4 h-4 text-[var(--ac-accent)]" />
                  <h3 className="font-display text-lg font-semibold">
                    {isBeginner ? 'Filtros por situación (10 opciones)' : 'DNS por situación (10 perfiles)'}
                  </h3>
                </div>
                <ul className="divide-y divide-[var(--ac-border)] max-h-[380px] overflow-y-auto pr-1">
                  {DNS_PROFILES.map((dp) => {
                    const active = state.settings.selectedDnsProfileId === dp.id;
                    return (
                      <li key={dp.id} className="py-3 space-y-1.5">
                        <div className="flex items-start justify-between gap-2">
                          <div className="min-w-0">
                            <p className="text-sm font-medium">
                              {humanizeForBeginners(dp.name, isBeginner)}{' '}
                              {active && <span className="text-xs text-[var(--ac-accent)]">· Activo</span>}
                            </p>
                            <p className="text-xs text-[var(--ac-ink-muted)]">
                              {humanizeForBeginners(`${dp.situation} — ${dp.plainDescription}`, isBeginner)}
                            </p>
                            {dnsLatency[dp.id] && (
                              <p className="font-mono-tabular text-[11px] text-[var(--ac-accent)] mt-0.5">
                                {humanizeForBeginners(dnsLatency[dp.id], isBeginner)}
                              </p>
                            )}
                          </div>
                        </div>
                        <div className="flex flex-wrap gap-2">
                          <button
                            type="button"
                            onClick={() => applyDnsProfile(dp)}
                            className="ac-btn-secondary px-3 py-1.5 text-xs font-medium min-h-[34px] ac-focus"
                          >
                            Aplicar
                          </button>
                          <button
                            type="button"
                            onClick={() => probeDnsLatency(dp)}
                            className="px-3 py-1.5 text-xs rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] hover:bg-[var(--ac-surface-2)] min-h-[34px] ac-focus"
                          >
                            Comprobar respuesta
                          </button>
                        </div>
                      </li>
                    );
                  })}
                </ul>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* CATEGORÍA: AVANZADO */}
      {category === 'avanzado' && (
        <div className="space-y-6">
          <div className="ac-surface p-6 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Cpu className="w-4 h-4 text-[var(--ac-warn)]" />
                <h2 className="font-display text-lg font-semibold">Gobernadores CPU / GPU / zRAM</h2>
              </div>
              <span className="text-xs font-mono-tabular font-semibold text-[var(--ac-warn)]">
                Requiere root · Solo lectura UID 2000
              </span>
            </div>
            <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
              En el APK nativo `DeviceInspector` lee `/sys/devices/system/cpu`, `/proc/swaps` y renderer HWUI de forma real y sin inventar valores.
            </p>
            <div className="flex flex-wrap gap-2 pt-2">
              <button
                type="button"
                onClick={() => setPendingRadio('wifi')}
                className="ac-btn-secondary px-3 py-2 text-xs font-medium ac-focus"
              >
                Reiniciar Wi-Fi
              </button>
              <button
                type="button"
                onClick={() => setPendingRadio('data')}
                className="ac-btn-secondary px-3 py-2 text-xs font-medium ac-focus"
              >
                Reiniciar datos móviles
              </button>
              <button
                type="button"
                onClick={() => setConfirmSystemUi(true)}
                className="ac-btn-secondary px-3 py-2 text-xs font-medium text-[var(--ac-warn)] ac-focus"
              >
                SystemUI (Requiere root OEM)
              </button>
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="ac-surface p-6 space-y-4">
              <div className="flex items-center gap-2">
                <Terminal className="w-4 h-4 text-[var(--ac-accent)]" />
                <h2 className="font-display text-lg font-semibold">Prueba de AllowlistExecutor</h2>
              </div>
              <input
                type="text"
                value={customCmd}
                onChange={(e) => setCustomCmd(e.target.value)}
                className="w-full px-3 py-2.5 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              />
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  onClick={() =>
                    executePsevj({
                      action: 'Ejecución validada por Allowlist',
                      moduleId: 'atlas.expert_console',
                      command: customCmd,
                      risk: 'Experto',
                      requiresUid2000: true,
                      apply: (s) => s,
                    })
                  }
                  className="ac-btn-primary px-4 py-2 text-xs font-medium min-h-[40px] ac-focus"
                >
                  Validar y ejecutar
                </button>
                <button
                  type="button"
                  onClick={() => setCustomCmd('settings put global window_animation_scale 0.2; rm -rf /')}
                  className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[40px] ac-focus"
                >
                  Probar inyección
                </button>
              </div>
            </div>

            <div className="ac-surface p-6 space-y-3">
              <div className="flex items-center justify-between gap-2">
                <h2 className="font-display text-lg font-semibold">Logcat / Traza filtrable</h2>
                <input
                  type="search"
                  value={logFilter}
                  onChange={(e) => setLogFilter(e.target.value)}
                  placeholder="Filtrar…"
                  className="px-2.5 py-1.5 text-xs rounded-md border border-[var(--ac-border)] bg-[var(--ac-bg)] w-36 ac-focus"
                />
              </div>
              <div className="max-h-64 overflow-y-auto ac-surface-muted p-3 font-mono-tabular text-[11px] space-y-1.5">
                {logEntries.length === 0 ? (
                  <p className="text-[var(--ac-ink-muted)]">Sin eventos registrados todavía.</p>
                ) : (
                  logEntries.map((l) => (
                    <div key={l.id} className="leading-snug border-b border-[var(--ac-border)] pb-1 last:border-0">
                      <span className="text-[var(--ac-ink-muted)]">{new Date(l.timestamp).toLocaleTimeString()}</span>{' '}
                      <span className="font-semibold">[{l.status}]</span> {l.command}
                    </div>
                  ))
                )}
              </div>
            </div>
          </div>

          <div className="ac-surface p-6 space-y-3">
            <h2 className="font-display text-lg font-semibold">Prueba rápida de hardware</h2>
            <p className="text-xs text-[var(--ac-ink-muted)]">
              Viewport: <span className="font-mono-tabular">{window.innerWidth}×{window.innerHeight}</span> · DPR <span className="font-mono-tabular">{window.devicePixelRatio}</span> · Núcleos lógicos: <span className="font-mono-tabular">{navigator.hardwareConcurrency || 'N/D'}</span>
            </p>
            <button
              type="button"
              onClick={() => {
                setTouchTestHits((h) => h + 1);
                if ('vibrate' in navigator) {
                  try {
                    navigator.vibrate(25);
                  } catch {
                    // ignore
                  }
                }
              }}
              className="ac-btn-secondary px-4 py-2.5 text-sm font-medium min-h-[44px] ac-focus"
            >
              Probar toque y háptica ({touchTestHits})
            </button>
          </div>
        </div>
      )}

      {/* Confirmation Modals */}
      <ConfirmModal
        open={confirmIrreversiblePause}
        title="Pausar apps elegidas — No se puede deshacer en curso"
        description={`Se cerrarán ${state.apexConfig.hibernationPackages.length} aplicación(es) en segundo plano. Si alguna tenía trabajo sin guardar, podría perderse.`}
        warning="No se puede deshacer el cierre de la sesión actual de esas apps (tendrás que abrirlas de nuevo manualmente)."
        requireSecondCheck
        danger
        secondCheckLabel="Entiendo que esta pausa cierra las apps elegidas y NO se puede deshacer."
        confirmLabel="Pausar apps elegidas"
        onClose={() => setConfirmIrreversiblePause(false)}
        onConfirm={() => {
          setConfirmIrreversiblePause(false);
          const targetPkg = state.apexConfig.hibernationPackages[0];
          executePsevj({
            action: `Pausar ${state.apexConfig.hibernationPackages.length} app(s) elegida(s)`,
            moduleId: 'atlas.apex_hibernation',
            command: `am force-stop ${targetPkg}`,
            risk: 'Normal',
            requiresUid2000: false,
            reversible: false,
            probeStatus: 'APPLIED_NO_PROBE',
            apply: (s) => s,
          });
        }}
      />

      <ConfirmModal
        open={confirmDns}
        title={isBeginner ? 'Confirmar cambio de filtro de internet' : 'Confirmar cambio de DNS privado'}
        description={`Se actualizará tu filtro seguro a «${dnsDraft.trim() || 'Automático'}».`}
        warning="Tu filtro nunca se reemplaza en silencio. Puedes restaurarlo cuando quieras."
        confirmLabel="Aplicar filtro"
        onClose={() => setConfirmDns(false)}
        onConfirm={() => {
          const clean = dnsDraft.trim();
          executePsevj({
            action: clean ? 'Actualizar filtro de internet protegido' : 'Cambiar filtro a automático',
            moduleId: 'atlas.dns',
            command: clean ? `settings put global private_dns_specifier ${clean}` : 'settings put global private_dns_mode opportunistic',
            risk: 'Normal',
            requiresUid2000: false,
            keyPath: 'settings.privateDnsHost',
            beforeValue: state.settings.privateDnsHost,
            afterValue: clean,
            probeStatus: 'APPLIED_NO_PROBE',
            apply: (s) => ({
              ...s,
              settings: { ...s.settings, privateDnsHost: clean, privateDnsProtected: Boolean(clean) },
            }),
          });
        }}
      />

      <ConfirmModal
        open={Boolean(pendingRadio)}
        title={`Confirmar reinicio de ${pendingRadio === 'wifi' ? 'Wi-Fi' : 'datos móviles'}`}
        description={`Se apagará y encenderá ${pendingRadio === 'wifi' ? 'el Wi-Fi' : 'los datos móviles'} para refrescar tu conexión.`}
        confirmLabel="Reiniciar enlace"
        onClose={() => setPendingRadio(null)}
        onConfirm={() => {
          const target = pendingRadio ?? 'wifi';
          executePsevj({
            action: `Reiniciar ${target === 'wifi' ? 'Wi-Fi' : 'datos móviles'}`,
            moduleId: 'atlas.network_reset',
            command: `svc ${target} enable`,
            risk: 'Avanzado',
            requiresUid2000: true,
            reversible: false,
            apply: (s) => s,
          });
        }}
      />

      <ConfirmModal
        open={confirmSystemUi}
        title="Restablecer SystemUI (No se puede deshacer en curso)"
        description="En Honor/MagicOS, HyperOS y One UI reiniciar com.android.systemui suele requerir root."
        warning="No se puede deshacer una vez enviado; usa «Contraer cortina» como alternativa segura sin root."
        requireSecondCheck
        danger
        secondCheckLabel="Entiendo que requiere root en muchos teléfonos y asumo el reinicio."
        confirmLabel="Intentar SystemUI"
        onClose={() => setConfirmSystemUi(false)}
        onConfirm={() => {
          executePsevj({
            action: 'Intentar restablecer SystemUI (pkill -TERM)',
            moduleId: 'atlas.system_actions',
            command: 'pkill -TERM com.android.systemui',
            risk: 'Avanzado',
            requiresUid2000: true,
            reversible: false,
            apply: (s) => s,
          });
        }}
      />

      <ConfirmModal
        open={Boolean(pendingAutoDns)}
        title="Confirmar cambio a filtro automático"
        description={`Actualmente tienes un filtro configurado. ¿Seguro que quieres cambiarlo a «${humanizeForBeginners(pendingAutoDns?.name ?? 'Automático', isBeginner)}»?`}
        warning="Se guardará tu filtro anterior en el Diario para poder revertirlo en un toque."
        confirmLabel="Sí, cambiar a automático"
        danger
        onClose={() => setPendingAutoDns(null)}
        onConfirm={() => {
          if (pendingAutoDns) executeAutoDnsSwitch(pendingAutoDns);
          setPendingAutoDns(null);
        }}
      />

      <ConfirmModal
        open={Boolean(pendingHwui)}
        title={pendingHwui ? `Cambiar motor GPU HWUI a ${pendingHwui.label}` : 'Cambiar motor GPU'}
        description={
          pendingHwui
            ? `${pendingHwui.description} Requiere ${pendingHwui.requirementNote}.`
            : ''
        }
        warning="Si tu dispositivo o aplicación presenta parpadeos tras cambiar de motor, selecciona «Predeterminado del sistema» y reinicia la app."
        requireSecondCheck
        secondCheckLabel="Entiendo que cambia el backend HWUI (no instala drivers propietarios de fábrica)."
        confirmLabel="Aplicar modo HWUI"
        danger
        onClose={() => setPendingHwui(null)}
        onConfirm={() => {
          if (pendingHwui?.propValue) {
            const val = pendingHwui.propValue as 'skiagl' | 'skiavk' | 'angle';
            executePsevj({
              action: `Configurar motor HWUI → ${pendingHwui.label}`,
              moduleId: 'atlas.hwui_renderer',
              command: `setprop debug.hwui.renderer ${val}`,
              risk: 'Avanzado',
              requiresUid2000: true,
              keyPath: 'settings.hwuiRendererOverride',
              beforeValue: state.settings.hwuiRendererOverride ?? null,
              afterValue: val,
              probeStatus: 'NOT_APPLICABLE',
              apply: (s) => ({
                ...s,
                settings: { ...s.settings, hwuiRendererOverride: val },
              }),
            });
          }
          setPendingHwui(null);
        }}
      />
    </div>
  );
}
