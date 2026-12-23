import React, { useState } from 'react';
import { Activity, HardDrive, Lock, Play, Terminal, Trash2 } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { AnimationScale, RefreshMode } from '../types/atlas';
import { ConfirmModal } from './ConfirmModal';

export function HerramientasView() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const [tab, setTab] = useState<'ajustes' | 'almacenamiento' | 'experto' | 'laboratorio'>('ajustes');
  const [dnsDraft, setDnsDraft] = useState(state.settings.privateDnsHost);
  const [confirmDns, setConfirmDns] = useState(false);
  const [customCmd, setCustomCmd] = useState('settings put global window_animation_scale 0.5');
  const [logFilter, setLogFilter] = useState('');
  const [benchResult, setBenchResult] = useState<{ cpuMs: number; memOps: number; ioMs: number; at: string } | null>(null);
  const [benching, setBenching] = useState(false);
  const [touchTestHits, setTouchTestHits] = useState(0);

  const toggleSetting = async (
    label: string,
    key: keyof typeof state.settings,
    commandBase: string,
    nextVal: boolean,
    moduleId = 'atlas.telemetry_touch_storage_suite',
  ) => {
    const before = state.settings[key];
    await executePsevj({
      action: `${label}: ${nextVal ? 'activado' : 'desactivado'}`,
      moduleId,
      command: `${commandBase} ${nextVal ? '1' : '0'}`,
      risk: 'Seguro',
      requiresUid2000: true,
      keyPath: `settings.${key}`,
      beforeValue: before,
      afterValue: nextVal,
      apply: (s) => ({ ...s, settings: { ...s.settings, [key]: nextVal } }),
    });
  };

  const setAnimation = async (scale: AnimationScale) => {
    const before = state.settings.animationScale;
    await executePsevj({
      action: `Escala de animación → ${scale}x`,
      moduleId: 'atlas.animation_scale_override',
      command: `settings put global window_animation_scale ${scale}`,
      risk: 'Seguro',
      requiresUid2000: true,
      keyPath: 'settings.animationScale',
      beforeValue: before,
      afterValue: scale,
      apply: (s) => ({ ...s, settings: { ...s.settings, animationScale: scale } }),
    });
  };

  const setRefresh = async (mode: RefreshMode) => {
    const before = state.settings.refreshMode;
    await executePsevj({
      action: `Frecuencia de pantalla → ${mode === 'LTPO' ? 'LTPO' : `${mode} Hz`}`,
      moduleId: 'atlas.telemetry_touch_storage_suite',
      command: `settings put system peak_refresh_rate ${mode}`,
      risk: 'Seguro',
      requiresUid2000: true,
      keyPath: 'settings.refreshMode',
      beforeValue: before,
      afterValue: mode,
      apply: (s) => ({ ...s, settings: { ...s.settings, refreshMode: mode } }),
    });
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

  const runMacro = async (macro: typeof state.savedMacros[number]) => {
    for (const step of macro.steps) {
      if (step === 'cleanCache') {
        setState((prev) => ({
          ...prev,
          settings: { ...prev.settings, safeCacheLastCleaned: new Date().toISOString() },
          telemetry: { ...prev.telemetry, reclaimableCacheMb: 0 },
        }));
      } else if (step === 'warmLight:true') {
        await toggleSetting('Luz cálida', 'warmLight', 'settings put global wifi_scan_throttle_enabled', true);
      } else if (step === 'dndEnabled:true') {
        setState((prev) => ({ ...prev, settings: { ...prev.settings, dndEnabled: true } }));
      } else if (step === 'refreshMode:60') {
        await setRefresh('60');
      } else if (step === 'wifiScanThrottling:true') {
        await toggleSetting('Escaneo Wi-Fi optimizado', 'wifiScanThrottling', 'settings put global wifi_scan_throttle_enabled', true);
      } else if (step === 'animationScale:0.5') {
        await setAnimation('0.5');
      }
    }
    pushToast(`Macro «${macro.name}» ejecutada.`, 'ok');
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
    return j.command.toLowerCase().includes(q) || j.status.toLowerCase().includes(q) || j.moduleId.toLowerCase().includes(q);
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">Herramientas</h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            Controles del sistema protegidos por P-S-E-V-J, AllowlistExecutor y guardas térmicas.
          </p>
        </div>

        <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
          {([
            { id: 'ajustes', label: 'Ajustes' },
            { id: 'almacenamiento', label: 'Almacenamiento' },
            { id: 'experto', label: 'Experto' },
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
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-7 ac-surface p-6 space-y-5">
            <h2 className="font-display text-lg font-semibold">Pantalla, fluidez y conectividad</h2>

            <div className="space-y-2">
              <div className="flex items-center justify-between text-sm">
                <span>Escalas de animación globales</span>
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

            <div className="space-y-2 pt-3 border-t border-[var(--ac-border)]">
              <div className="flex items-center justify-between text-sm">
                <span>Tasa de refresco (Hz / LTPO)</span>
                <span className="font-mono-tabular text-xs text-[var(--ac-ink-muted)]">{state.settings.refreshMode}</span>
              </div>
              <div className="grid grid-cols-3 gap-2">
                {(['60', '120', 'LTPO'] as RefreshMode[]).map((hz) => (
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
                    {hz === 'LTPO' ? 'LTPO' : `${hz} Hz`}
                  </button>
                ))}
              </div>
            </div>

            <div className="space-y-2 pt-3 border-t border-[var(--ac-border)]">
              <div className="flex items-center justify-between text-sm">
                <span>Resolución reversible</span>
                <span className="font-mono-tabular text-xs text-[var(--ac-ink-muted)]">{state.settings.resolutionScale}</span>
              </div>
              <div className="grid grid-cols-3 gap-2">
                {(['100%', '85%', '75%'] as const).map((r) => (
                  <button
                    key={r}
                    type="button"
                    onClick={() =>
                      setState((prev) => ({ ...prev, settings: { ...prev.settings, resolutionScale: r } }))
                    }
                    className={`py-2 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border min-h-[40px] ac-focus ${
                      state.settings.resolutionScale === r
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] font-semibold'
                        : 'border-[var(--ac-border)]'
                    }`}
                  >
                    {r}
                  </button>
                ))}
              </div>
            </div>

            <div className="divide-y divide-[var(--ac-border)] pt-2">
              {[
                { label: 'Always On Display', key: 'alwaysOnDisplay' as const, cmd: 'settings put secure doze_always_on', val: state.settings.alwaysOnDisplay },
                { label: 'Blur de ventana', key: 'windowBlur' as const, cmd: 'settings put global disable_window_blurs', val: state.settings.windowBlur },
                { label: 'Limitación de escaneo Wi-Fi', key: 'wifiScanThrottling' as const, cmd: 'settings put global wifi_scan_throttle_enabled', val: state.settings.wifiScanThrottling },
                { label: 'Desactivar escaneo BLE en fondo', key: 'bleScanDisabled' as const, cmd: 'settings put global wifi_scan_throttle_enabled', val: state.settings.bleScanDisabled },
                { label: 'Luz cálida nocturna', key: 'warmLight' as const, cmd: 'settings put global wifi_scan_throttle_enabled', val: state.settings.warmLight },
                { label: 'Mostrar toques', key: 'showTouches' as const, cmd: 'settings put global wifi_scan_throttle_enabled', val: state.settings.showTouches },
                { label: 'No Molestar', key: 'dndEnabled' as const, cmd: 'settings put global wifi_scan_throttle_enabled', val: state.settings.dndEnabled },
                { label: 'Rendimiento fijo', key: 'fixedPerformance' as const, cmd: 'settings put global wifi_scan_throttle_enabled', val: state.settings.fixedPerformance },
              ].map((row) => (
                <label key={row.key} className="flex items-center justify-between gap-4 py-3 cursor-pointer">
                  <span className="text-sm">{row.label}</span>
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

          {/* DNS privado protegido + Macros */}
          <div className="lg:col-span-5 space-y-6">
            <div className="ac-surface p-6 space-y-3">
              <div className="flex items-center gap-2">
                <Lock className="w-4 h-4 text-[var(--ac-accent)]" />
                <h3 className="font-display text-lg font-semibold">DNS privado protegido</h3>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                Atlas Core nunca reemplaza tu DNS en silencio. Cualquier cambio exige confirmación explícita y se redacta automáticamente al exportar diagnósticos.
              </p>
              <input
                type="text"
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
                Solicitar cambio de DNS
              </button>
            </div>

            <div className="ac-surface p-6 space-y-3">
              <h3 className="font-display text-lg font-semibold">Macros simples</h3>
              <ul className="divide-y divide-[var(--ac-border)]">
                {state.savedMacros.map((mac) => (
                  <li key={mac.id} className="py-3 flex items-center justify-between gap-3">
                    <div className="min-w-0">
                      <p className="text-sm font-medium">{mac.name}</p>
                      <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">{mac.description}</p>
                    </div>
                    <button
                      type="button"
                      onClick={() => runMacro(mac)}
                      className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] inline-flex items-center gap-1 shrink-0 ac-focus"
                    >
                      <Play className="w-3.5 h-3.5" />
                      Ejecutar
                    </button>
                  </li>
                ))}
              </ul>
            </div>
          </div>
        </div>
      )}

      {tab === 'almacenamiento' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="ac-surface p-6 space-y-4">
            <div className="flex items-center gap-2">
              <HardDrive className="w-4 h-4 text-[var(--ac-accent)]" />
              <h2 className="font-display text-lg font-semibold">Analizador de almacenamiento</h2>
            </div>
            <div className="space-y-2">
              <div className="flex justify-between text-xs">
                <span className="text-[var(--ac-ink-muted)]">Uso estimado</span>
                <span className="font-mono-tabular">
                  {state.telemetry.storageUsedGb} GB / {state.telemetry.storageTotalGb} GB
                </span>
              </div>
              <div className="h-2.5 rounded-full bg-[var(--ac-surface-2)] overflow-hidden">
                <div
                  className="h-full rounded-full bg-[var(--ac-accent)]"
                  style={{ width: `${(state.telemetry.storageUsedGb / state.telemetry.storageTotalGb) * 100}%` }}
                />
              </div>
            </div>

            <div className="divide-y divide-[var(--ac-border)] pt-2">
              <div className="py-3 flex items-center justify-between gap-3">
                <div>
                  <p className="text-sm font-medium">Caché segura reclamable</p>
                  <p className="text-xs text-[var(--ac-ink-muted)] tabular-nums">
                    {state.telemetry.reclaimableCacheMb} MB · Última: {state.settings.safeCacheLastCleaned ? new Date(state.settings.safeCacheLastCleaned).toLocaleTimeString() : 'Pendiente'}
                  </p>
                </div>
                <button
                  type="button"
                  disabled={state.telemetry.reclaimableCacheMb === 0}
                  onClick={() => {
                    setState((prev) => ({
                      ...prev,
                      settings: { ...prev.settings, safeCacheLastCleaned: new Date().toISOString() },
                      telemetry: { ...prev.telemetry, reclaimableCacheMb: 0 },
                    }));
                    pushToast('Caché segura marcada como limpia.', 'ok');
                  }}
                  className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 disabled:opacity-40 ac-focus"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                  Limpiar
                </button>
              </div>
              <div className="py-3 flex items-center justify-between gap-3">
                <div>
                  <p className="text-sm font-medium">Archivos duplicados detectados</p>
                  <p className="text-xs text-[var(--ac-ink-muted)] tabular-nums">
                    {state.telemetry.duplicateFilesMb} MB (vista previa — nunca borra sin revisión)
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => pushToast('Revisión de duplicados disponible por SAF en el APK.', 'info')}
                  className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] ac-focus"
                >
                  Revisar
                </button>
              </div>
            </div>
          </div>

          <div className="ac-surface p-6 space-y-4">
            <h2 className="font-display text-lg font-semibold">Mantenimiento flash (sm fstrim)</h2>
            <p className="text-sm text-[var(--ac-ink-muted)] leading-relaxed">
              Exige temperatura Normal (≤38 °C) y batería ≥30% (o cargando). Actual: {state.telemetry.tempC} °C · {state.telemetry.batteryPct}% {state.telemetry.charging ? '(cargando)' : '(sin carga)'}.
            </p>
            <button
              type="button"
              onClick={runFstrim}
              className="ac-btn-primary px-5 py-2.5 text-sm font-medium min-h-[44px] ac-focus"
            >
              Ejecutar sm fstrim
            </button>
            {state.settings.lastFstrim && (
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Último registro: {new Date(state.settings.lastFstrim).toLocaleString()}
              </p>
            )}
          </div>
        </div>
      )}

      {tab === 'experto' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="ac-surface p-6 space-y-4">
            <div className="flex items-center gap-2">
              <Terminal className="w-4 h-4 text-[var(--ac-accent)]" />
              <h2 className="font-display text-lg font-semibold">Prueba de AllowlistExecutor</h2>
            </div>
            <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
              Introduce un comando para probar en vivo el filtro de prefijos exactos, detección de inyección (<span className="font-mono-tabular">; & | $</span>) y protección de Lista Negra.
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
                onClick={() => setCustomCmd('settings put global window_animation_scale 0.5; rm -rf /')}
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
              Resolución detectada: <span className="font-mono-tabular">{window.innerWidth}×{window.innerHeight}</span> · DPR <span className="font-mono-tabular">{window.devicePixelRatio}</span> · Núcleos lógicos: <span className="font-mono-tabular">{navigator.hardwareConcurrency || 'N/D'}</span>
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
        description={`Se actualizará el DNS privado protegido de «${state.settings.privateDnsHost}» a «${dnsDraft}» mediante P-S-E-V-J.`}
        warning="Tu DNS privado nunca se reemplaza silenciosamente. Si falla la verificación, se revierte automáticamente."
        confirmLabel="Aplicar DNS"
        onClose={() => setConfirmDns(false)}
        onConfirm={() => {
          const before = state.settings.privateDnsHost;
          executePsevj({
            action: `Actualizar DNS privado → ${dnsDraft}`,
            moduleId: 'atlas.dns',
            command: `settings put global private_dns_specifier ${dnsDraft.trim()}`,
            risk: 'Avanzado',
            requiresUid2000: true,
            keyPath: 'settings.privateDnsHost',
            beforeValue: before,
            afterValue: dnsDraft.trim(),
            apply: (s) => ({
              ...s,
              settings: { ...s.settings, privateDnsHost: dnsDraft.trim(), privateDnsProtected: true },
            }),
          });
        }}
      />
    </div>
  );
}
