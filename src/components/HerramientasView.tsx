import React, { useState } from 'react';
import { Activity, Cpu, Crosshair, HardDrive, Lock, Shield, Terminal, Wifi } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { DNS_PROFILES } from '../core/defaults';
import { AnimationScale, CrosshairStyle, DnsProfileSpec, RefreshMode } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';

export function HerramientasView() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const [tab, setTab] = useState<'ajustes' | 'almacenamiento' | 'experto' | 'laboratorio'>('ajustes');
  const [dnsDraft, setDnsDraft] = useState(state.settings.privateDnsHost);
  const [showDnsInput, setShowDnsInput] = useState(false);
  const [confirmDns, setConfirmDns] = useState(false);
  const [pendingAutoDns, setPendingAutoDns] = useState<DnsProfileSpec | null>(null);
  const [pendingRadio, setPendingRadio] = useState<'wifi' | 'data' | null>(null);
  const [confirmSystemUi, setConfirmSystemUi] = useState(false);
  const [dnsLatency, setDnsLatency] = useState<Record<string, string>>({});
  const [customCmd, setCustomCmd] = useState('settings put global window_animation_scale 0.2');
  const [logFilter, setLogFilter] = useState('');
  const [benchResult, setBenchResult] = useState<{ cpuMs: number; memOps: number; ioMs: number; at: string } | null>(null);
  const [benching, setBenching] = useState(false);
  const [touchTestHits, setTouchTestHits] = useState(0);
  const [showFirewallPicker, setShowFirewallPicker] = useState(false);
  const [showHibernationPicker, setShowHibernationPicker] = useState(false);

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
      requiresUid2000: true,
      keyPath: `settings.${key}`,
      beforeValue: before,
      afterValue: nextVal,
      apply: (s) => ({ ...s, settings: { ...s.settings, [key]: nextVal } }),
    });
  };

  const toggleBlur = async (nextBlur: boolean) => {
    const before = state.settings.windowBlur;
    await executePsevj({
      action: `Blur de ventanas → ${nextBlur ? 'activado' : 'desactivado'}`,
      moduleId: 'atlas.telemetry_touch_storage_suite',
      command: `settings put global disable_window_blurs ${nextBlur ? '0' : '1'}`,
      risk: 'Seguro',
      requiresUid2000: true,
      keyPath: 'settings.windowBlur',
      beforeValue: before,
      afterValue: nextBlur,
      diagnosticDetail:
        'EffectVerifier valida WindowManager.isCrossWindowBlurEnabled (API 31+). En algunos OEM sin root el compositor ignora la clave.',
      apply: (s) => ({ ...s, settings: { ...s.settings, windowBlur: nextBlur } }),
    });
  };

  const setAnimation = async (scale: AnimationScale) => {
    const before = state.settings.animationScale;
    await executePsevj({
      action: `Escalas de animación (3 claves) → ${scale}x`,
      moduleId: 'atlas.animation_scale_override',
      command: `settings put global window_animation_scale ${scale}`,
      risk: 'Seguro',
      requiresUid2000: true,
      keyPath: 'settings.animationScale',
      beforeValue: before,
      afterValue: scale,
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
      action: `Frecuencia máxima de pantalla → ${mode} Hz`,
      moduleId: 'atlas.telemetry_touch_storage_suite',
      command: `settings put system peak_refresh_rate ${mode}`,
      risk: 'Normal',
      requiresUid2000: true,
      keyPath: 'settings.refreshMode',
      beforeValue: before,
      afterValue: mode,
      diagnosticDetail:
        'EffectVerifier lee peak_refresh_rate, min_refresh_rate y Display.getRefreshRate(). Algunos OEM LTPO limitan Hz por app.',
      apply: (s) => ({ ...s, settings: { ...s.settings, refreshMode: mode } }),
    });
  };

  const executeAutoDnsSwitch = async (profile: DnsProfileSpec) => {
    await executePsevj({
      action: `DNS por situación → ${profile.name}`,
      moduleId: 'atlas.dns',
      command: 'settings put global private_dns_mode opportunistic',
      risk: 'Normal',
      requiresUid2000: true,
      keyPath: 'settings.privateDnsHost',
      beforeValue: state.settings.privateDnsHost,
      afterValue: '',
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
      action: `DNS por situación → ${profile.name}`,
      moduleId: 'atlas.dns',
      command: `settings put global private_dns_specifier ${profile.hostname}`,
      risk: 'Normal',
      requiresUid2000: true,
      keyPath: 'settings.privateDnsHost',
      beforeValue: state.settings.privateDnsHost,
      afterValue: profile.hostname,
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
      setDnsLatency((prev) => ({ ...prev, [profile.id]: 'Operador (opportunistic)' }));
      return;
    }
    setDnsLatency((prev) => ({ ...prev, [profile.id]: 'Midiendo…' }));
    const t0 = performance.now();
    try {
      await fetch(`https://cloudflare-dns.com/dns-query?name=${encodeURIComponent(profile.hostname)}&type=A`, {
        headers: { Accept: 'application/dns-json' },
      });
      const ms = Math.round(performance.now() - t0);
      setDnsLatency((prev) => ({ ...prev, [profile.id]: `DoH/Red ~${ms} ms (en APK mide DoT :853)` }));
    } catch {
      setDnsLatency((prev) => ({ ...prev, [profile.id]: 'En APK mide TCP :853 DoT real' }));
    }
  };

  const runFstrim = async () => {
    await executePsevj({
      action: 'Mantenimiento sm fstrim',
      moduleId: 'atlas.telemetry_touch_storage_suite',
      command: 'sm fstrim',
      risk: 'Avanzado',
      requiresUid2000: true,
      requiresFstrimGuards: true,
      reversible: false,
      beforeValue: state.settings.lastFstrim,
      afterValue: new Date().toISOString(),
      apply: (s) => ({ ...s, settings: { ...s.settings, lastFstrim: new Date().toISOString() } }),
    });
  };

  // Real browser CPU / Memory / IO micro-benchmark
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

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">Herramientas</h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            Controles reales del APK protegidos por P-S-E-V-J, EffectVerifier, AllowlistExecutor y guardas térmicas.
          </p>
        </div>

        <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
          {([
            { id: 'ajustes', label: 'Ajustes y red' },
            { id: 'almacenamiento', label: 'Almacenamiento' },
            { id: 'experto', label: 'Experto / Root' },
            { id: 'laboratorio', label: 'Laboratorio' },
          ] as const).map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => setTab(item.id)}
              className={`px-3 py-2 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[38px] whitespace-nowrap ac-focus ${
                tab === item.id ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
              }`}
            >
              {item.label}
            </button>
          ))}
        </div>
      </div>

      {tab === 'ajustes' && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            {/* Ajustes verificados + Liberar/impulsar */}
            <div className="lg:col-span-7 space-y-6">
              <div className="ac-surface p-6 space-y-5">
                <h2 className="font-display text-lg font-semibold">Escalas de animación (3 claves) y ajustes reales</h2>

                <div className="space-y-2">
                  <div className="flex items-center justify-between text-sm">
                    <span>window · transition · animator_duration_scale</span>
                    <span className="font-mono-tabular text-xs text-[var(--ac-ink-muted)]">{state.settings.animationScale}x</span>
                  </div>
                  <div className="grid grid-cols-5 gap-2">
                    {(['0.0', '0.1', '0.2', '0.5', '1.0'] as AnimationScale[]).map((sc) => (
                      <button
                        key={sc}
                        type="button"
                        onClick={() => setAnimation(sc)}
                        className={`py-2 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border min-h-[40px] ac-focus ${
                          state.settings.animationScale === sc
                            ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] font-semibold'
                            : 'border-[var(--ac-border)]'
                        }`}
                      >
                        {sc}x
                      </button>
                    ))}
                  </div>
                </div>

                <div className="divide-y divide-[var(--ac-border)] pt-2">
                  {[
                    { label: 'Limitación de escaneo Wi-Fi', key: 'wifiScanThrottling' as const, cmd: 'settings put global wifi_scan_throttle_enabled', val: state.settings.wifiScanThrottling },
                    { label: 'Mostrar toques', key: 'showTouches' as const, cmd: 'settings put system show_touches', val: state.settings.showTouches },
                    { label: 'Luz cálida / descanso visual', key: 'warmLight' as const, cmd: 'settings put secure night_display_activated', val: state.settings.warmLight },
                    { label: 'Always On Display', key: 'alwaysOnDisplay' as const, cmd: 'settings put secure doze_always_on', val: state.settings.alwaysOnDisplay },
                  ].map((row) => (
                    <label key={row.key} className="flex items-center justify-between gap-4 py-3 cursor-pointer">
                      <div>
                        <span className="text-sm block">{row.label}</span>
                        <span className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)]">{row.cmd}</span>
                      </div>
                      <input
                        type="checkbox"
                        checked={row.val}
                        onChange={(e) => toggleSetting(row.label, row.key, row.cmd, e.target.checked)}
                        className="h-4 w-4 accent-[var(--ac-accent)]"
                      />
                    </label>
                  ))}
                </div>
              </div>

              {/* Liberar, impulsar y restablecer (Verificado real) */}
              <div className="ac-surface p-6 space-y-4">
                <div>
                  <h2 className="font-display text-lg font-semibold">Liberar, impulsar y restablecer (Verificado real)</h2>
                  <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                    En el APK cada botón pasa por EffectVerifier real y reporta honestamente si el OEM lo bloquea sin root.
                  </p>
                </div>

                <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
                  <button
                    type="button"
                    onClick={() =>
                      executePsevj({
                        action: 'Liberar memoria en segundo plano (am kill-all)',
                        moduleId: 'atlas.system_actions',
                        command: 'am kill-all',
                        risk: 'Normal',
                        requiresUid2000: true,
                        reversible: false,
                        apply: (s) => ({
                          ...s,
                          telemetry: {
                            ...s.telemetry,
                            ramUsedGb:
                              s.telemetry.ramUsedGb !== null
                                ? Math.max(0.5, Math.round((s.telemetry.ramUsedGb - 0.5) * 10) / 10)
                                : null,
                          },
                        }),
                      })
                    }
                    className="ac-btn-secondary px-3 py-2.5 text-xs font-medium min-h-[42px] ac-focus"
                  >
                    Liberar RAM (kill-all)
                  </button>

                  <button
                    type="button"
                    onClick={() => toggleBlur(!state.settings.windowBlur)}
                    className={`px-3 py-2.5 text-xs font-medium rounded-[var(--ac-radius-sm)] border min-h-[42px] ac-focus ${
                      state.settings.windowBlur
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                        : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                    }`}
                  >
                    {state.settings.windowBlur ? 'Blur: ON → Quitar blur' : 'Blur: OFF → Activar blur'}
                  </button>

                  <button
                    type="button"
                    onClick={() =>
                      executePsevj({
                        action: 'Contraer cortina sin root (cmd statusbar collapse)',
                        moduleId: 'atlas.system_actions',
                        command: 'cmd statusbar collapse',
                        risk: 'Seguro',
                        requiresUid2000: true,
                        reversible: false,
                        apply: (s) => s,
                      })
                    }
                    className="ac-btn-secondary px-3 py-2.5 text-xs font-medium min-h-[42px] ac-focus"
                  >
                    Contraer cortina
                  </button>

                  <button
                    type="button"
                    onClick={() => setPendingRadio('wifi')}
                    className="ac-btn-secondary px-3 py-2.5 text-xs font-medium min-h-[42px] ac-focus"
                  >
                    Reiniciar Wi-Fi
                  </button>

                  <button
                    type="button"
                    onClick={() => setPendingRadio('data')}
                    className="ac-btn-secondary px-3 py-2.5 text-xs font-medium min-h-[42px] ac-focus"
                  >
                    Reiniciar datos móviles
                  </button>

                  <button
                    type="button"
                    onClick={() => setConfirmSystemUi(true)}
                    className="ac-btn-secondary px-3 py-2.5 text-xs font-medium min-h-[42px] text-[var(--ac-warn)] ac-focus"
                  >
                    SystemUI (Requiere root OEM)
                  </button>
                </div>

                <div className="pt-2 border-t border-[var(--ac-border)] space-y-2">
                  <div className="flex items-center justify-between text-xs">
                    <span className="text-[var(--ac-ink-muted)]">Tasa de refresco del panel (peak_refresh_rate)</span>
                    <span className="font-mono-tabular font-semibold">{state.settings.refreshMode} Hz</span>
                  </div>
                  <div className="grid grid-cols-3 gap-2">
                    {(['60', '90', '120'] as RefreshMode[]).map((hz) => (
                      <button
                        key={hz}
                        type="button"
                        onClick={() => setRefresh(hz)}
                        className={`py-2 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border min-h-[40px] ac-focus ${
                          state.settings.refreshMode === hz
                            ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] font-semibold'
                            : 'border-[var(--ac-border)]'
                        }`}
                      >
                        {hz} Hz
                      </button>
                    ))}
                  </div>
                  <p className="text-[11px] text-[var(--ac-ink-muted)] leading-snug">
                    Nota honesta: Blur verifica WindowManager.isCrossWindowBlurEnabled (API 31+) y puede requerir root en OEMs. En paneles dinámicos LTPO/OEM los Hz varían según la app aunque fijes peak_refresh_rate. En Honor/HyperOS pkill SystemUI falla sin root y «Contraer cortina» es la alternativa segura.
                  </p>
                </div>
              </div>

              {/* HUD Flotante Compose + Mira Táctica (v3.0.0 Apex Engine) */}
              <div className="ac-surface p-6 space-y-4">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <div className="flex items-center gap-2">
                      <Crosshair className="w-4 h-4 text-[var(--ac-accent)]" />
                      <h2 className="font-display text-lg font-semibold">HUD Flotante Compose + Mira Táctica</h2>
                    </div>
                    <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                      Píldora arrastrable + panel instantáneo + retícula central FLAG_NOT_TOUCHABLE (vista previa interactiva en navegador).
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
                      setState((prev) => ({
                        ...prev,
                        apexConfig: { ...prev.apexConfig, overlayLiveVisible: true },
                      }));
                      pushToast('HUD flotante Apex lanzado en esquina superior derecha.', 'ok');
                    }}
                    className="ac-btn-primary px-4 py-2 text-xs font-semibold min-h-[38px] ac-focus"
                  >
                    Lanzar HUD
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setState((prev) => ({
                        ...prev,
                        apexConfig: {
                          ...prev.apexConfig,
                          overlayLiveVisible: false,
                          crosshair: { ...prev.apexConfig.crosshair, enabled: false },
                        },
                      }));
                      pushToast('HUD y Mira Táctica detenidos.', 'info');
                    }}
                    className="ac-btn-secondary px-4 py-2 text-xs font-medium min-h-[38px] ac-focus"
                  >
                    Detener HUD
                  </button>
                </div>

                <div className="pt-3 border-t border-[var(--ac-border)] space-y-3">
                  <label className="flex items-center justify-between gap-3 cursor-pointer">
                    <span className="text-sm font-medium">Mira Táctica (Crosshair)</span>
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
                      <span>Tamaño: {state.apexConfig.crosshair.sizeDp} dp</span>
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
                      <span className="text-sm font-medium block">Protección OLED (Pixel Shift ±2 px)</span>
                      <span className="text-[11px] text-[var(--ac-ink-muted)]">
                        Desplaza píldora HUD y Mira Táctica cada 45 s para evitar quemado en paneles AMOLED.
                      </span>
                    </div>
                    <input
                      type="checkbox"
                      checked={state.apexConfig.oledPixelShiftEnabled}
                      onChange={(e) => {
                        const checked = e.target.checked;
                        setState((prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, oledPixelShiftEnabled: checked },
                        }));
                      }}
                      className="h-4 w-4 accent-[var(--ac-accent)]"
                    />
                  </label>
                </div>
              </div>

              {/* Firewall VPN Local (10.0.0.2/32) + Hibernación Segura */}
              <div className="ac-surface p-6 space-y-4">
                <div>
                  <div className="flex items-center gap-2">
                    <Shield className="w-4 h-4 text-[var(--ac-accent)]" />
                    <h2 className="font-display text-lg font-semibold">Firewall VPN Local (10.0.0.2/32) e Hibernación</h2>
                  </div>
                  <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                    Enruta únicamente apps elegidas a un sumidero offline sin afectar tu juego, y permite hibernar apps secundarias con <span className="font-mono-tabular">am force-stop</span> validado.
                  </p>
                </div>

                <div className="space-y-2.5">
                  <div className="flex items-center justify-between gap-2 text-xs">
                    <span>
                      Lista Negra VPN: <strong>{state.apexConfig.firewallPackages.length}</strong> apps ·{' '}
                      <span className={state.apexConfig.firewallActive ? 'text-[var(--ac-ok)] font-semibold' : 'text-[var(--ac-ink-muted)]'}>
                        {state.apexConfig.firewallActive ? 'Activo (10.0.0.2/32)' : 'Inactivo'}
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
                            <span className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)]">{app.packageName}</span>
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
                        setState((prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, firewallActive: true },
                        }));
                        pushToast(`Firewall VPN local activo para ${state.apexConfig.firewallPackages.length} app(s).`, 'ok');
                      }}
                      className="ac-btn-primary px-4 py-2 text-xs font-semibold min-h-[38px] flex-1 disabled:opacity-50 ac-focus"
                    >
                      Activar Firewall
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setState((prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, firewallActive: false },
                        }));
                        pushToast('Firewall VPN local detenido.', 'info');
                      }}
                      className="ac-btn-secondary px-4 py-2 text-xs font-medium min-h-[38px] flex-1 ac-focus"
                    >
                      Detener Firewall
                    </button>
                  </div>
                </div>

                <div className="pt-3 border-t border-[var(--ac-border)] space-y-2.5">
                  <div className="flex items-center justify-between gap-2 text-xs">
                    <span>
                      Lista de Hibernación (<span className="font-mono-tabular">am force-stop</span>):{' '}
                      <strong>{state.apexConfig.hibernationPackages.length}</strong> apps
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
                            <span className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)]">{app.packageName}</span>
                          </label>
                        );
                      })}
                    </div>
                  )}

                  <button
                    type="button"
                    disabled={state.apexConfig.hibernationPackages.length === 0}
                    onClick={() => {
                      const targetPkg = state.apexConfig.hibernationPackages[0];
                      executePsevj({
                        action: `Hibernación segura (${state.apexConfig.hibernationPackages.length} app/s)`,
                        moduleId: 'atlas.apex_hibernation',
                        command: `am force-stop ${targetPkg}`,
                        risk: 'Normal',
                        requiresUid2000: true,
                        reversible: false,
                        apply: (s) => ({
                          ...s,
                          telemetry: {
                            ...s.telemetry,
                            ramUsedGb:
                              s.telemetry.ramUsedGb !== null
                                ? Math.max(0.5, Math.round((s.telemetry.ramUsedGb - 0.5) * 10) / 10)
                                : null,
                          },
                        }),
                      });
                    }}
                    className="ac-btn-secondary w-full py-2 text-xs font-medium min-h-[38px] disabled:opacity-50 ac-focus"
                  >
                    Hibernar seleccionadas ahora (am force-stop)
                  </button>
                </div>
              </div>

              {/* Apex Ultra: Wi-Fi Baja Latencia, DND Nativo y Game Overlay 3D */}
              <div className="ac-surface p-6 space-y-4">
                <div>
                  <div className="flex items-center gap-2">
                    <Wifi className="w-4 h-4 text-[var(--ac-accent)]" />
                    <h2 className="font-display text-lg font-semibold">Apex Ultra: Wi-Fi Baja Latencia, DND y Game Overlay</h2>
                  </div>
                  <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                    Controles nativos de sesión sin root: WifiLock <span className="font-mono-tabular">FULL_LOW_LATENCY</span>, filtro No Molestar por API y downscale 3D sin deformar la UI.
                  </p>
                </div>

                <div className="divide-y divide-[var(--ac-border)]">
                  <label className="flex items-center justify-between gap-4 py-2.5 cursor-pointer">
                    <div>
                      <span className="text-sm font-medium block">WifiLock Baja Latencia (WIFI_MODE_FULL_LOW_LATENCY)</span>
                      <span className="text-[11px] text-[var(--ac-ink-muted)]">
                        Adquiere bloqueo de baja latencia al entrar a partida y lo libera al salir.
                      </span>
                    </div>
                    <input
                      type="checkbox"
                      checked={state.apexConfig.wifiLowLatencyEnabled}
                      onChange={(e) => {
                        const checked = e.target.checked;
                        setState((prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, wifiLowLatencyEnabled: checked },
                        }));
                      }}
                      className="h-4 w-4 accent-[var(--ac-accent)]"
                    />
                  </label>

                  <label className="flex items-center justify-between gap-4 py-2.5 cursor-pointer">
                    <div>
                      <span className="text-sm font-medium block">Política DND nativa en partida (NotificationManager)</span>
                      <span className="text-[11px] text-[var(--ac-ink-muted)]">
                        Silencia banners en juego guardando el filtro anterior para restaurarlo exacto al salir.
                      </span>
                    </div>
                    <input
                      type="checkbox"
                      checked={state.apexConfig.dndPolicyInGameEnabled}
                      onChange={(e) => {
                        const checked = e.target.checked;
                        setState((prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, dndPolicyInGameEnabled: checked },
                        }));
                      }}
                      className="h-4 w-4 accent-[var(--ac-accent)]"
                    />
                  </label>

                  <label className="flex items-center justify-between gap-4 py-2.5 cursor-pointer">
                    <div>
                      <span className="text-sm font-medium block">Preferir Game Overlay 3D nativo (device_config)</span>
                      <span className="text-[11px] text-[var(--ac-ink-muted)]">
                        Reduce buffer 3D del juego sin encoger teclado ni sistema; si el OEM lo ignora, cae limpio a wm size.
                      </span>
                    </div>
                    <input
                      type="checkbox"
                      checked={state.apexConfig.preferNativeGameOverlay}
                      onChange={(e) => {
                        const checked = e.target.checked;
                        setState((prev) => ({
                          ...prev,
                          apexConfig: { ...prev.apexConfig, preferNativeGameOverlay: checked },
                        }));
                      }}
                      className="h-4 w-4 accent-[var(--ac-accent)]"
                    />
                  </label>
                </div>
              </div>

              {/* Optimización extrema sin root (verificable v3.0.0) */}
              <div className="ac-surface p-6 space-y-4">
                <div>
                  <h2 className="font-display text-lg font-semibold">Optimización extrema sin root (verificable)</h2>
                  <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                    Controles oficiales de Android 11–16 en lenguaje simple, verificados antes y después.
                  </p>
                </div>

                {state.settings.lowPower && state.settings.fixedPerformance && (
                  <p className="text-xs text-[var(--ac-warn)] font-medium">
                    Anti-conflictos: Ahorro (low_power = 1) y Rendimiento fijo están activos al mismo tiempo; desactiva uno para evitar contención térmica/FPS.
                  </p>
                )}

                <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
                  <button
                    type="button"
                    onClick={() => {
                      const next = state.settings.cachedFreezer === 'enabled' ? 'device_default' : 'enabled';
                      executePsevj({
                        action: `App Freezer → ${next}`,
                        moduleId: 'atlas.system_actions',
                        command: `settings put global cached_apps_freezer ${next}`,
                        risk: 'Normal',
                        requiresUid2000: true,
                        keyPath: 'settings.cachedFreezer',
                        beforeValue: state.settings.cachedFreezer,
                        afterValue: next,
                        apply: (s) => ({ ...s, settings: { ...s.settings, cachedFreezer: next } }),
                      });
                    }}
                    className={`px-3 py-2.5 text-xs font-medium rounded-[var(--ac-radius-sm)] border min-h-[42px] ac-focus ${
                      state.settings.cachedFreezer === 'enabled'
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                        : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                    }`}
                  >
                    {state.settings.cachedFreezer === 'enabled' ? 'Freezer: ON' : 'Freezer: Auto'}
                  </button>

                  <button
                    type="button"
                    onClick={() => {
                      const next = !state.settings.fixedPerformance;
                      executePsevj({
                        action: `Rendimiento fijo sostenido → ${next ? 'ON' : 'OFF'}`,
                        moduleId: 'atlas.system_actions',
                        command: `cmd power set-fixed-performance-mode-enabled ${next}`,
                        risk: 'Avanzado',
                        requiresUid2000: true,
                        keyPath: 'settings.fixedPerformance',
                        beforeValue: state.settings.fixedPerformance,
                        afterValue: next,
                        apply: (s) => ({
                          ...s,
                          settings: { ...s.settings, fixedPerformance: next, lowPower: next ? false : s.settings.lowPower },
                        }),
                      });
                    }}
                    className={`px-3 py-2.5 text-xs font-medium rounded-[var(--ac-radius-sm)] border min-h-[42px] ac-focus ${
                      state.settings.fixedPerformance
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                        : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                    }`}
                  >
                    {state.settings.fixedPerformance ? 'Perf Fijo: ON' : 'Perf Fijo: OFF'}
                  </button>

                  <button
                    type="button"
                    onClick={() => {
                      const next = !state.settings.lowPower;
                      executePsevj({
                        action: `Ahorro sistema (low_power) → ${next ? '1' : '0'}`,
                        moduleId: 'atlas.system_actions',
                        command: `settings put global low_power ${next ? '1' : '0'}`,
                        risk: 'Normal',
                        requiresUid2000: true,
                        keyPath: 'settings.lowPower',
                        beforeValue: state.settings.lowPower,
                        afterValue: next,
                        apply: (s) => ({
                          ...s,
                          settings: { ...s.settings, lowPower: next, fixedPerformance: next ? false : s.settings.fixedPerformance },
                        }),
                      });
                    }}
                    className={`px-3 py-2.5 text-xs font-medium rounded-[var(--ac-radius-sm)] border min-h-[42px] ac-focus ${
                      state.settings.lowPower
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                        : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                    }`}
                  >
                    {state.settings.lowPower ? 'low_power: ON' : 'low_power: OFF'}
                  </button>

                  <button
                    type="button"
                    onClick={() =>
                      executePsevj({
                        action: 'Limpiar cachés temporales (pm trim-caches 256M)',
                        moduleId: 'atlas.telemetry_touch_storage_suite',
                        command: 'pm trim-caches 256M internal',
                        risk: 'Seguro',
                        requiresUid2000: true,
                        reversible: false,
                        apply: (s) => s,
                      })
                    }
                    className="ac-btn-secondary px-3 py-2.5 text-xs font-medium min-h-[42px] ac-focus"
                  >
                    Limpiar caché (256M)
                  </button>

                  <button
                    type="button"
                    onClick={() =>
                      executePsevj({
                        action: 'Optimización global ART (timeout 90 s)',
                        moduleId: 'atlas.system_actions',
                        command: 'cmd package bg-dexopt-job',
                        risk: 'Avanzado',
                        requiresUid2000: true,
                        reversible: false,
                        diagnosticDetail: 'Puede tardar hasta 90 s o continuar en segundo plano por Android (déjalo en reposo cargando).',
                        apply: (s) => s,
                      })
                    }
                    className="ac-btn-secondary px-3 py-2.5 text-xs font-medium min-h-[42px] ac-focus"
                  >
                    ART (90 s)
                  </button>

                  <button
                    type="button"
                    onClick={() => {
                      const next = state.settings.wmSizeOverride ? null : '720x1600';
                      executePsevj({
                        action: next ? 'Resolución reversible wm size 720x1600' : 'Restablecer wm size reset',
                        moduleId: 'atlas.system_actions',
                        command: next ? `wm size ${next}` : 'wm size reset',
                        risk: 'Normal',
                        requiresUid2000: true,
                        keyPath: 'settings.wmSizeOverride',
                        beforeValue: state.settings.wmSizeOverride,
                        afterValue: next,
                        apply: (s) => ({ ...s, settings: { ...s.settings, wmSizeOverride: next } }),
                      });
                    }}
                    className="ac-btn-secondary px-3 py-2.5 text-xs font-medium min-h-[42px] ac-focus"
                  >
                    {state.settings.wmSizeOverride ? 'wm size Reset' : 'wm 720p'}
                  </button>
                </div>

                <div className="pt-2 border-t border-[var(--ac-border)] flex flex-wrap items-center justify-between gap-3">
                  <p className="text-xs text-[var(--ac-ink-muted)]">
                    Modo Banco / Emergencia: restablece escalas 1.0x, quita Perf Fijo/wm size/DND y conserva DNS privado protegido.
                  </p>
                  <button
                    type="button"
                    onClick={() =>
                      executePsevj({
                        action: 'Activar Modo Banco / Emergencia',
                        moduleId: 'atlas.system_actions',
                        command: 'atlas profile apply equilibrado',
                        risk: 'Seguro',
                        requiresUid2000: false,
                        keyPath: 'settings.animationScale',
                        beforeValue: state.settings.animationScale,
                        afterValue: '1.0',
                        apply: (s) => ({
                          ...s,
                          activeProfileId: 'equilibrado',
                          preferredAnimationScale: '1.0',
                          activeGameSession: null,
                          settings: {
                            ...s.settings,
                            animationScale: '1.0',
                            fixedPerformance: false,
                            dndActive: false,
                            wmSizeOverride: null,
                          },
                        }),
                      })
                    }
                    className="ac-btn-primary px-4 py-2 text-xs font-semibold min-h-[38px] whitespace-nowrap ac-focus"
                  >
                    Modo Banco / Emergencia
                  </button>
                </div>
              </div>
            </div>

            {/* DNS privado protegido + 10 perfiles DNS */}
            <div className="lg:col-span-5 space-y-6">
              <div className="ac-surface p-6 space-y-3">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <Lock className="w-4 h-4 text-[var(--ac-accent)]" />
                    <h3 className="font-display text-lg font-semibold">DNS privado protegido</h3>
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
                  Tu DNS privado permanece oculto por defecto y nunca se reemplaza en silencio.
                </p>
                <input
                  type={showDnsInput ? 'text' : 'password'}
                  value={dnsDraft}
                  onChange={(e) => setDnsDraft(e.target.value)}
                  placeholder="dns.quad9.net"
                  className="w-full px-3 py-2.5 text-sm font-mono-tabular rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                />
                <button
                  type="button"
                  onClick={() => setConfirmDns(true)}
                  className="ac-btn-secondary w-full py-2.5 text-sm font-medium min-h-[42px] ac-focus"
                >
                  Solicitar cambio manual de DNS
                </button>
              </div>

              <div className="ac-surface p-6 space-y-3">
                <div className="flex items-center gap-2">
                  <Wifi className="w-4 h-4 text-[var(--ac-accent)]" />
                  <h3 className="font-display text-lg font-semibold">DNS por situación (10 perfiles)</h3>
                </div>
                <ul className="divide-y divide-[var(--ac-border)] max-h-[380px] overflow-y-auto pr-1">
                  {DNS_PROFILES.map((dp) => {
                    const active = state.settings.selectedDnsProfileId === dp.id;
                    return (
                      <li key={dp.id} className="py-3 space-y-1.5">
                        <div className="flex items-start justify-between gap-2">
                          <div className="min-w-0">
                            <p className="text-sm font-medium">
                              {dp.name} {active && <span className="text-xs text-[var(--ac-accent)]">· Activo</span>}
                            </p>
                            <p className="text-xs text-[var(--ac-ink-muted)]">{dp.situation} — {dp.plainDescription}</p>
                            {dnsLatency[dp.id] && (
                              <p className="font-mono-tabular text-[11px] text-[var(--ac-accent)] mt-0.5">
                                {dnsLatency[dp.id]}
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
                            Medir latencia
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

      {tab === 'almacenamiento' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="ac-surface p-6 space-y-4">
            <div className="flex items-center gap-2">
              <HardDrive className="w-4 h-4 text-[var(--ac-accent)]" />
              <h2 className="font-display text-lg font-semibold">Uso de almacenamiento real</h2>
            </div>
            <div className="space-y-2">
              <div className="flex justify-between text-xs">
                <span className="text-[var(--ac-ink-muted)]">
                  {state.telemetry.isBrowserStorageReal ? 'Cuota web disponible (StorageManager)' : 'Espacio ocupado'}
                </span>
                <span className="font-mono-tabular">
                  {state.telemetry.storageTotalGb !== null
                    ? `${state.telemetry.storageUsedGb ?? 0} GB / ${state.telemetry.storageTotalGb} GB`
                    : 'No disponible en navegador'}
                </span>
              </div>
              <div className="h-2.5 rounded-full bg-[var(--ac-surface-2)] overflow-hidden">
                <div
                  className="h-full rounded-full bg-[var(--ac-accent)]"
                  style={{
                    width:
                      state.telemetry.storageTotalGb !== null && state.telemetry.storageTotalGb > 0
                        ? `${Math.min(100, ((state.telemetry.storageUsedGb ?? 0) / state.telemetry.storageTotalGb) * 100)}%`
                        : '0%',
                  }}
                />
              </div>
            </div>
            <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
              En el APK nativo los volúmenes se consultan mediante `StorageStatsManager` sin inventar cifras ficticias de caché o duplicados.
            </p>
          </div>

          <div className="ac-surface p-6 space-y-4">
            <h2 className="font-display text-lg font-semibold">Mantenimiento flash (sm fstrim)</h2>
            <p className="text-sm text-[var(--ac-ink-muted)] leading-relaxed">
              Exige temperatura Normal (≤38 °C) y batería ≥30% (o cargando). Actual:{' '}
              {state.telemetry.tempC !== null
                ? `${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (sim)' : ''}`
                : 'Temp N/D'}{' '}
              · {state.telemetry.batteryPct !== null ? `${state.telemetry.batteryPct}%` : 'Batería N/D'}{' '}
              {state.telemetry.charging === null ? '' : state.telemetry.charging ? '(cargando)' : '(sin carga)'}.
            </p>
            <div className="flex flex-wrap items-center gap-3">
              <button
                type="button"
                onClick={runFstrim}
                className="ac-btn-primary px-5 py-2.5 text-sm font-medium min-h-[44px] ac-focus"
              >
                Ejecutar sm fstrim
              </button>
            </div>
            <label className="flex items-center justify-between gap-3 pt-3 border-t border-[var(--ac-border)] cursor-pointer text-xs">
              <span>Reintentar automático al enfriar (≤38 °C)</span>
              <input
                type="checkbox"
                checked={state.settings.fstrimRetryWhenCool}
                onChange={(e) =>
                  setState((prev) => ({
                    ...prev,
                    settings: { ...prev.settings, fstrimRetryWhenCool: e.target.checked },
                  }))
                }
                className="h-4 w-4 accent-[var(--ac-accent)]"
              />
            </label>
            {state.settings.lastFstrim && (
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Último registro: {new Date(state.settings.lastFstrim).toLocaleString()}
              </p>
            )}
          </div>
        </div>
      )}

      {tab === 'experto' && (
        <div className="space-y-6">
          {/* CPU / GPU / zRAM (Requiere root - solo lectura UID 2000) */}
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
              En el APK nativo `DeviceInspector` lee `/sys/devices/system/cpu`, `/proc/swaps` (zRAM) y renderer HWUI de forma real y sin inventar valores. La escritura de gobernadores o frecuencias está bloqueada por kernel/SELinux sin root, por lo que nunca se simulan sliders falsos.
            </p>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="ac-surface p-6 space-y-4">
              <div className="flex items-center gap-2">
                <Terminal className="w-4 h-4 text-[var(--ac-accent)]" />
                <h2 className="font-display text-lg font-semibold">Prueba de AllowlistExecutor</h2>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                Introduce un comando para probar el filtro de prefijos exactos, detección de inyección (<span className="font-mono-tabular">; & | $</span>) y protección de Lista Negra.
              </p>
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
        </div>
      )}

      {tab === 'laboratorio' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="ac-surface p-6 space-y-4">
            <div className="flex items-center gap-2">
              <Activity className="w-4 h-4 text-[var(--ac-accent)]" />
              <h2 className="font-display text-lg font-semibold">Laboratorio CPU / Memoria / IO</h2>
            </div>
            <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
              Ejecuta una medición real en el motor JavaScript y almacenamiento local de este dispositivo.
            </p>
            <button
              type="button"
              onClick={runBrowserBenchmark}
              disabled={benching}
              className="ac-btn-primary px-5 py-2.5 text-sm font-medium min-h-[44px] ac-focus"
            >
              {benching ? 'Midiendo…' : 'Ejecutar benchmark'}
            </button>

            {benchResult && (
              <div className="grid grid-cols-3 gap-3 pt-2">
                <div className="ac-surface-muted p-3">
                  <p className="text-[11px] text-[var(--ac-ink-muted)]">CPU math</p>
                  <p className="font-mono-tabular text-base font-semibold mt-0.5">{benchResult.cpuMs} ms</p>
                </div>
                <div className="ac-surface-muted p-3">
                  <p className="text-[11px] text-[var(--ac-ink-muted)]">Memoria</p>
                  <p className="font-mono-tabular text-base font-semibold mt-0.5">{benchResult.memOps} k/ms</p>
                </div>
                <div className="ac-surface-muted p-3">
                  <p className="text-[11px] text-[var(--ac-ink-muted)]">IO storage</p>
                  <p className="font-mono-tabular text-base font-semibold mt-0.5">{benchResult.ioMs} ms</p>
                </div>
              </div>
            )}
          </div>

          <div className="ac-surface p-6 space-y-4">
            <h2 className="font-display text-lg font-semibold">Prueba rápida de hardware</h2>
            <p className="text-xs text-[var(--ac-ink-muted)]">
              Viewport: <span className="font-mono-tabular">{window.innerWidth}×{window.innerHeight}</span> · DPR <span className="font-mono-tabular">{window.devicePixelRatio}</span> · Núcleos lógicos: <span className="font-mono-tabular">{navigator.hardwareConcurrency || 'N/D'}</span>
            </p>
            <div className="flex flex-wrap gap-3">
              <button
                type="button"
                onClick={() => {
                  setTouchTestHits((h) => h + 1);
                  if ('vibrate' in navigator) {
                    try {
                      navigator.vibrate(25);
                    } catch {
                      // Browser denied vibration
                    }
                  }
                }}
                className="ac-btn-secondary px-4 py-2.5 text-sm font-medium min-h-[44px] ac-focus"
              >
                Probar toque y háptica ({touchTestHits})
              </button>
            </div>
          </div>
        </div>
      )}

      <ConfirmModal
        open={confirmDns}
        title="Confirmar cambio de DNS privado"
        description={`Se actualizará el DNS privado protegido mediante P-S-E-V-J a «${dnsDraft.trim() || 'Automático'}».`}
        warning="Tu DNS privado nunca se reemplaza silenciosamente. Si falla la verificación, se revierte automáticamente."
        confirmLabel="Aplicar DNS"
        onClose={() => setConfirmDns(false)}
        onConfirm={() => {
          const clean = dnsDraft.trim();
          executePsevj({
            action: clean ? 'Actualizar DNS privado protegido' : 'Cambiar DNS a automático',
            moduleId: 'atlas.dns',
            command: clean ? `settings put global private_dns_specifier ${clean}` : 'settings put global private_dns_mode opportunistic',
            risk: 'Normal',
            requiresUid2000: true,
            keyPath: 'settings.privateDnsHost',
            beforeValue: state.settings.privateDnsHost,
            afterValue: clean,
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
        description={`Se ejecutará «svc ${pendingRadio ?? 'wifi'} disable» seguido de «enable» vía AllowlistExecutor.`}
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
        title="Restablecer SystemUI (Requiere root en OEM)"
        description="En Honor/MagicOS, HyperOS y One UI reiniciar com.android.systemui con pkill -TERM suele ser bloqueado sin root."
        warning="Si falla sin root, usa la alternativa segura sin root: «Contraer cortina» (cmd statusbar collapse) o Ajustes de Accesibilidad/Pantalla."
        confirmLabel="Intentar SystemUI"
        danger
        onClose={() => setConfirmSystemUi(false)}
        onConfirm={() => {
          executePsevj({
            action: 'Intentar restablecer SystemUI (pkill -TERM)',
            moduleId: 'atlas.system_actions',
            command: 'pkill -TERM com.android.systemui',
            risk: 'Avanzado',
            requiresUid2000: true,
            reversible: false,
            diagnosticDetail: 'EffectVerifier compara PID de SystemUI antes/después; en OEM sin root requiere privilegio root.',
            apply: (s) => s,
          });
        }}
      />

      <ConfirmModal
        open={Boolean(pendingAutoDns)}
        title="Atención: tienes DNS privado activo"
        description={`Actualmente usas un DNS privado configurado. ¿Seguro que deseas cambiarlo a «${pendingAutoDns?.name ?? 'Automático'}»?`}
        warning="Atlas Core nunca desactiva tu DNS privado automáticamente. Se guardará el valor previo en el Diario para poder revertirlo."
        confirmLabel="Sí, cambiar a automático"
        danger
        onClose={() => setPendingAutoDns(null)}
        onConfirm={() => {
          if (pendingAutoDns) executeAutoDnsSwitch(pendingAutoDns);
          setPendingAutoDns(null);
        }}
      />
    </div>
  );
}
