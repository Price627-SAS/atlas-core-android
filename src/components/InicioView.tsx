import React, { useMemo, useState } from 'react';
import {
  BatteryCharging,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Cpu,
  Eye,
  EyeOff,
  ExternalLink,
  HardDrive,
  Lock,
  Plus,
  RotateCcw,
  ShieldCheck,
  Sliders,
  Sparkles,
  Thermometer,
  Wifi,
} from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { computeHealthScore, getThermalZone } from '../core/allowlist';
import { OEM_COMPAT_MATRIX, resolveTodoListoTarget } from '../core/defaults';
import { AtlasProfile, NavSection, PrivilegeMode } from '../types/atlas';
import { UI_TEXT } from '../core/i18n';

interface InicioViewProps {
  onNavigate: (section: NavSection) => void;
}

export function InicioView({ onNavigate }: InicioViewProps) {
  const { state, setState, runTodoListo, applyProfile, exitActiveProfile, executePsevj, pushToast } = useAtlas();
  const [todoMsg, setTodoMsg] = useState<string | null>(null);
  const [runningTodo, setRunningTodo] = useState(false);
  const [showAdbGuide, setShowAdbGuide] = useState(false);
  const [showDnsHost, setShowDnsHost] = useState(false);
  const [showNewProfile, setShowNewProfile] = useState(false);
  const [newProfileName, setNewProfileName] = useState('');
  const [newProfileDesc, setNewProfileDesc] = useState('');

  const t = UI_TEXT[state.locale];
  const thermal = getThermalZone(state.telemetry.tempC);
  const todoTargetScale = resolveTodoListoTarget(state);

  const health = useMemo(
    () =>
      computeHealthScore({
        tempC: state.telemetry.tempC,
        batteryPct: state.telemetry.batteryPct,
        charging: state.telemetry.charging,
        ramUsedGb: state.telemetry.ramUsedGb,
        ramTotalGb: state.telemetry.ramTotalGb,
        storageUsedGb: state.telemetry.storageUsedGb,
        storageTotalGb: state.telemetry.storageTotalGb,
        privilegeMode: state.privilegeMode,
      }),
    [state],
  );

  const handleTodo = async () => {
    setRunningTodo(true);
    const res = await runTodoListo();
    setTodoMsg(res.message);
    setRunningTodo(false);
  };

  const handleSetPrivilege = (mode: PrivilegeMode) => {
    setState((prev) => ({ ...prev, privilegeMode: mode }));
    const label =
      mode === 'none'
        ? 'Modo sin Shizuku activo: diagnóstico, IA local y temas disponibles.'
        : mode === 'shizuku'
          ? 'Modo Shizuku (UID 2000) seleccionado.'
          : mode === 'wss'
            ? 'Modo WRITE_SECURE_SETTINGS seleccionado.'
            : 'AxManager seleccionado (en APK verifica si el paquete está instalado).';
    pushToast(label, 'info');
  };

  const handleGrantWss = async () => {
    await executePsevj({
      action: 'Conceder WRITE_SECURE_SETTINGS vía Shizuku',
      moduleId: 'atlas.privileges',
      command: 'pm grant com.atlascore.android android.permission.WRITE_SECURE_SETTINGS',
      risk: 'Normal',
      requiresUid2000: true,
      reversible: false,
      beforeValue: state.hasWriteSecureSettings,
      afterValue: true,
      apply: (s) => ({ ...s, hasWriteSecureSettings: true }),
    });
  };

  const handleCreateProfile = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newProfileName.trim()) return;
    const custom: AtlasProfile = {
      id: `custom_${Date.now()}`,
      name: newProfileName.trim(),
      description: newProfileDesc.trim() || 'Perfil personalizado con snapshot actual.',
      isBuiltIn: false,
      target: {
        animationScale: state.settings.animationScale,
        refreshMode: state.settings.refreshMode,
        wifiScanThrottling: state.settings.wifiScanThrottling,
        warmLight: state.settings.warmLight,
      },
    };
    setState((prev) => ({ ...prev, profiles: [...prev.profiles, custom] }));
    setNewProfileName('');
    setNewProfileDesc('');
    setShowNewProfile(false);
    pushToast(`Perfil «${custom.name}» guardado.`, 'ok');
  };

  const maskedDns = state.settings.privateDnsHost
    ? showDnsHost
      ? state.settings.privateDnsHost
      : '•••••.••• (oculto)'
    : 'Automático del operador';

  const hasScore = health.score !== null;
  const circumference = 2 * Math.PI * 54;
  const dashOffset = hasScore ? circumference - (health.score! / 100) * circumference : circumference;

  return (
    <div className="space-y-8">
      {/* Hero Salud + Todo listo */}
      <section className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
        <div className="lg:col-span-7 ac-surface p-6 sm:p-8 flex flex-col justify-between">
          <div className="flex flex-col sm:flex-row items-start sm:items-center gap-6">
            <div className="relative w-32 h-32 shrink-0 flex items-center justify-center">
              <svg viewBox="0 0 128 128" className="w-full h-full -rotate-90" aria-hidden="true">
                <circle
                  cx="64"
                  cy="64"
                  r="54"
                  fill="none"
                  stroke="var(--ac-surface-2)"
                  strokeWidth="10"
                />
                {hasScore && (
                  <circle
                    cx="64"
                    cy="64"
                    r="54"
                    fill="none"
                    stroke={health.score! >= 85 ? 'var(--ac-ok)' : health.score! >= 65 ? 'var(--ac-warn)' : 'var(--ac-danger)'}
                    strokeWidth="10"
                    strokeLinecap="round"
                    strokeDasharray={circumference}
                    strokeDashoffset={dashOffset}
                    className="transition-all duration-300"
                  />
                )}
              </svg>
              <div className="absolute inset-0 flex flex-col items-center justify-center">
                <span className="font-display text-3xl font-bold tabular-nums leading-none">
                  {hasScore ? health.score : 'N/D'}
                </span>
                <span className="text-[11px] text-[var(--ac-ink-muted)] mt-1 text-center px-2">
                  {hasScore ? `${health.knownFactors} métrica(s)` : 'sin sensores'}
                </span>
              </div>
            </div>

            <div className="min-w-0 flex-1">
              <p className="text-xs text-[var(--ac-ink-muted)]">
                {t.healthTitle} · Atlas Core v4.0.3 · P-S-E-V-J
              </p>
              <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight mt-1 text-balance">
                {!hasScore
                  ? 'Sensores del sistema no disponibles en web'
                  : health.score! >= 88
                    ? 'Métricas disponibles en buen estado'
                    : health.score! >= 68
                      ? 'Hay mejoras seguras disponibles'
                      : 'Atención térmica o de seguridad requerida'}
              </h1>
              <p className="text-sm text-[var(--ac-ink-muted)] mt-2 leading-relaxed max-w-xl">
                {t.tagline} Todo listo respeta tu perfil actual ({todoTargetScale}x) sin imponer 0.5x ni inventar lecturas cuando el navegador no las expone.
              </p>
            </div>
          </div>

          <div className="mt-6 pt-5 border-t border-[var(--ac-border)] flex flex-col sm:flex-row sm:items-center gap-4 justify-between">
            <div className="flex flex-wrap items-center gap-3">
              <button
                type="button"
                onClick={handleTodo}
                disabled={runningTodo}
                className="ac-btn-primary px-5 py-3 text-sm font-semibold min-h-[44px] inline-flex items-center gap-2 whitespace-nowrap ac-focus"
              >
                <CheckCircle2 className="w-4 h-4 shrink-0" />
                {runningTodo ? 'Verificando…' : `${t.todoListo} (${todoTargetScale}x)`}
              </button>
              <button
                type="button"
                onClick={() => onNavigate('diario')}
                className="ac-btn-secondary px-4 py-3 text-sm font-medium min-h-[44px] whitespace-nowrap ac-focus"
              >
                Ver diario ({state.journal.length})
              </button>
              <button
                type="button"
                onClick={() => onNavigate('diario')}
                className="ac-btn-secondary px-4 py-3 text-sm font-medium min-h-[44px] whitespace-nowrap border-[var(--ac-accent)]/50 text-[var(--ac-accent)] ac-focus"
              >
                Prueba / Diagnóstico
              </button>
            </div>
            {todoMsg && (
              <p className="text-sm font-medium text-[var(--ac-accent)]" role="status">
                {todoMsg}
              </p>
            )}
          </div>
        </div>

        {/* Deducciones explicadas */}
        <div className="lg:col-span-5 ac-surface p-6 flex flex-col">
          <div className="flex items-baseline justify-between gap-2 pb-3 border-b border-[var(--ac-border)]">
            <h2 className="font-display text-lg font-semibold">Deducciones explicadas</h2>
            <span className="text-xs text-[var(--ac-ink-muted)] tabular-nums">
              {health.deductions.length} {health.deductions.length === 1 ? 'factor' : 'factores'}
            </span>
          </div>

          {health.deductions.length === 0 ? (
            <div className="flex-1 flex flex-col justify-center py-8 text-center">
              <p className="text-sm font-medium">
                {hasScore ? 'Sin deducciones activas.' : 'Sin lecturas suficientes para puntuar.'}
              </p>
              <p className="text-xs text-[var(--ac-ink-muted)] mt-1">
                {hasScore
                  ? 'Las métricas disponibles están dentro de rango óptimo.'
                  : 'En el APK nativo se leen batería, temperatura, RAM y almacenamiento reales.'}
              </p>
            </div>
          ) : (
            <ul className="divide-y divide-[var(--ac-border)] flex-1">
              {health.deductions.map((d) => (
                <li key={d.label} className="py-3 flex items-start justify-between gap-4">
                  <div className="min-w-0">
                    <p className="text-sm font-medium leading-snug">{d.label}</p>
                    <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5 leading-snug">{d.fixHint}</p>
                  </div>
                  <span className="font-mono-tabular text-xs font-semibold text-[var(--ac-warn)] shrink-0 mt-0.5">
                    {d.points} pts
                  </span>
                </li>
              ))}
            </ul>
          )}
        </div>
      </section>

      {state.activeGameSession?.active && (
        <section className="ac-surface p-4 flex flex-wrap items-center justify-between gap-3 border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]">
          <div className="min-w-0">
            <p className="text-sm font-semibold">
              Sesión Apex activa: {state.activeGameSession.gameName}
              {state.activeGameSession.thermalDegraded ? ' · Degradado térmico' : ''}
            </p>
            <p className="text-xs text-[var(--ac-ink-muted)]">
              Rollback restaurará animación {state.activeGameSession.prevAnimationScale}x, wm size/density reset, DND, sincronización y cerrará HUD/VPN.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => onNavigate('juegos')}
              className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] ac-focus"
            >
              Ir a Juegos
            </button>
            <button
              type="button"
              onClick={() => {
                const snap = state.activeGameSession!;
                executePsevj({
                  action: `Auto-reparación Apex post-partida (${snap.gameName})`,
                  moduleId: 'atlas.apex_engine',
                  command: `wm size reset`,
                  risk: 'Seguro',
                  requiresUid2000: true,
                  beforeValue: state.settings.animationScale,
                  afterValue: snap.prevAnimationScale,
                  apply: (s) => ({
                    ...s,
                    activeGameSession: null,
                    apexConfig: {
                      ...s.apexConfig,
                      overlayLiveVisible: false,
                      firewallActive: false,
                    },
                    settings: {
                      ...s.settings,
                      animationScale: snap.prevAnimationScale,
                      dndActive: snap.prevDndActive,
                      fixedPerformance: snap.prevFixedPerformance,
                      wmSizeOverride: snap.prevWmSizeOverride ?? null,
                      refreshMode: snap.prevRefreshMode ?? s.settings.refreshMode,
                    },
                  }),
                });
              }}
              className="ac-btn-primary px-3.5 py-2 text-xs font-semibold min-h-[38px] ac-focus"
            >
              Rollback Apex ahora
            </button>
          </div>
        </section>
      )}

      {/* 4-column core hardware & DNS strip + Display/Anim strip */}
      <section className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="ac-surface p-5">
          <div className="flex items-center justify-between text-[var(--ac-ink-muted)]">
            <span className="text-xs">Batería</span>
            <BatteryCharging className="w-4 h-4 shrink-0" />
          </div>
          <p className="font-display text-2xl font-semibold tabular-nums mt-2">
            {state.telemetry.batteryPct !== null ? `${state.telemetry.batteryPct}%` : 'No disponible'}
          </p>
          <p className="text-xs text-[var(--ac-ink-muted)] mt-1">
            {state.telemetry.batteryPct !== null
              ? `${state.telemetry.charging ? 'Cargando' : 'En descarga'} · Real (navegador)`
              : 'API no expuesta · Real en APK'}
          </p>
        </div>

        <div className="ac-surface p-5">
          <div className="flex items-center justify-between text-[var(--ac-ink-muted)]">
            <span className="text-xs">Temperatura</span>
            <Thermometer className="w-4 h-4 shrink-0" />
          </div>
          <p className="font-display text-2xl font-semibold tabular-nums mt-2">
            {state.telemetry.tempC !== null ? `${state.telemetry.tempC} °C` : 'No disponible'}
          </p>
          <p
            className="text-xs mt-1 font-medium"
            style={{
              color:
                state.telemetry.tempC === null
                  ? 'var(--ac-ink-muted)'
                  : thermal === 'normal'
                    ? 'var(--ac-ok)'
                    : thermal === 'caution'
                      ? 'var(--ac-warn)'
                      : 'var(--ac-danger)',
            }}
          >
            {state.telemetry.tempC === null
              ? 'Sensor real solo en APK nativo'
              : `${state.telemetry.isSimulatedTemp ? 'Simulado · ' : ''}${
                  thermal === 'normal'
                    ? 'Normal (≤38 °C)'
                    : thermal === 'caution'
                      ? 'Precaución (39–41 °C)'
                      : 'Crítico (≥42 °C)'
                }`}
          </p>
        </div>

        <div className="ac-surface p-5">
          <div className="flex items-center justify-between text-[var(--ac-ink-muted)]">
            <span className="text-xs">RAM · Almacenamiento</span>
            <HardDrive className="w-4 h-4 shrink-0" />
          </div>
          <p className="font-display text-2xl font-semibold tabular-nums mt-2">
            {state.telemetry.ramTotalGb !== null
              ? state.telemetry.ramUsedGb !== null
                ? `${state.telemetry.ramUsedGb}/${state.telemetry.ramTotalGb} GB`
                : `~${state.telemetry.ramTotalGb} GB total`
              : 'RAM N/D'}
          </p>
          <p className="text-xs text-[var(--ac-ink-muted)] mt-1 tabular-nums">
            {state.telemetry.storageTotalGb !== null
              ? `Cuota web ${state.telemetry.storageUsedGb ?? 0}/${state.telemetry.storageTotalGb} GB (real)`
              : 'Almacenamiento físico solo en APK'}
          </p>
        </div>

        <div className="ac-surface p-5">
          <div className="flex items-center justify-between text-[var(--ac-ink-muted)]">
            <span className="text-xs">Red y DNS privado</span>
            <button
              type="button"
              onClick={() => setShowDnsHost((v) => !v)}
              aria-label={showDnsHost ? 'Ocultar DNS privado' : 'Mostrar DNS privado'}
              className="p-1 rounded hover:bg-[var(--ac-surface-2)] ac-focus"
            >
              {showDnsHost ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
            </button>
          </div>
          <p className="font-mono-tabular text-sm font-semibold truncate mt-2.5 flex items-center gap-1.5">
            <Lock className="w-3.5 h-3.5 text-[var(--ac-accent)] shrink-0" />
            <span className="truncate">{maskedDns}</span>
          </p>
          <p className="text-xs text-[var(--ac-ink-muted)] mt-1.5">
            {state.settings.privateDnsProtected ? 'Protegido (enmascarado)' : 'Sin fijar'} · {state.telemetry.networkLabel.split(' · ')[0]}
          </p>
        </div>
      </section>

      {/* Display & Animation strip (1:1 with InicioScreen) */}
      <section className="ac-surface px-5 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-center gap-3 min-w-0">
          <Sliders className="w-4 h-4 text-[var(--ac-accent)] shrink-0" />
          <div className="min-w-0">
            <p className="text-xs text-[var(--ac-ink-muted)]">Pantalla y escalas activas (3 claves)</p>
            <p className="font-mono-tabular text-sm font-semibold truncate">
              w={state.settings.animationScale}x · t={state.settings.animationScale}x · a={state.settings.animationScale}x · {state.settings.refreshMode} Hz · Blur {state.settings.windowBlur ? 'ON' : 'OFF'}
            </p>
          </div>
        </div>
        <div className="flex flex-wrap gap-2 shrink-0">
          <button
            type="button"
            onClick={() => onNavigate('herramientas')}
            className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] whitespace-nowrap ac-focus"
          >
            Ajustar escalas / Hz
          </button>
          <button
            type="button"
            onClick={() => onNavigate('sistema')}
            className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] whitespace-nowrap ac-focus"
          >
            Temas y permisos
          </button>
        </div>
      </section>

      {/* Shizuku / Privileges + Thermal guard tester */}
      <section className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-7 ac-surface p-6 space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div>
              <h2 className="font-display text-lg font-semibold">{t.shizukuTitle}</h2>
              <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                UID 2000 sin root obligatorio. Modo completo sin Shizuku para diagnóstico, IA local y temas.
              </p>
            </div>
            <span className="text-xs font-mono-tabular text-[var(--ac-ink-muted)] shrink-0">
              {state.privilegeMode === 'none'
                ? 'Solo lectura UID 2000'
                : state.privilegeMode === 'wss'
                  ? 'WRITE_SECURE_SETTINGS'
                  : state.privilegeMode === 'axmanager'
                    ? state.axManagerInstalled ? 'AxManager activo' : 'AxManager no instalado'
                    : 'Shizuku UID 2000'}
            </span>
          </div>

          <div className="flex flex-wrap gap-2 p-1 ac-surface-muted w-fit">
            {([
              { id: 'shizuku', label: 'Shizuku' },
              { id: 'axmanager', label: 'AxManager' },
              { id: 'wss', label: 'WSS' },
              { id: 'none', label: 'Sin Shizuku' },
            ] as { id: PrivilegeMode; label: string }[]).map((opt) => (
              <button
                key={opt.id}
                type="button"
                onClick={() => handleSetPrivilege(opt.id)}
                className={`px-3.5 py-2 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[40px] whitespace-nowrap transition-colors ac-focus ${
                  state.privilegeMode === opt.id
                    ? 'bg-[var(--ac-surface)] text-[var(--ac-ink)] shadow-sm'
                    : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>

          {state.privilegeMode === 'axmanager' && !state.axManagerInstalled && (
            <p className="text-xs text-[var(--ac-warn)] leading-relaxed">
              AxManager no detectado en este equipo (en el APK se valida con PackageManager; usa Shizuku UID 2000 o WRITE_SECURE_SETTINGS).
            </p>
          )}

          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={handleGrantWss}
              className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] whitespace-nowrap ac-focus"
            >
              {state.hasWriteSecureSettings ? 'WSS concedido (UID 2000)' : 'Conceder WRITE_SECURE_SETTINGS'}
            </button>
            <a
              href="https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api"
              target="_blank"
              rel="noreferrer"
              className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
            >
              Shizuku Play Store
              <ExternalLink className="w-3.5 h-3.5" />
            </a>
            <a
              href="https://github.com/RikkaApps/Shizuku/releases"
              target="_blank"
              rel="noreferrer"
              className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
            >
              GitHub
              <ExternalLink className="w-3.5 h-3.5" />
            </a>
            <button
              type="button"
              onClick={() => setShowAdbGuide((v) => !v)}
              className="text-xs font-medium text-[var(--ac-accent)] hover:underline inline-flex items-center gap-1 min-h-[40px] px-2 ac-focus"
            >
              Guía ADB inalámbrico
              {showAdbGuide ? <ChevronUp className="w-3.5 h-3.5" /> : <ChevronDown className="w-3.5 h-3.5" />}
            </button>
          </div>

          <div className="flex flex-wrap items-center gap-2 pt-1">
            <button
              type="button"
              onClick={() => onNavigate('juegos')}
              className={`px-3 py-1.5 text-xs font-medium rounded-lg border ac-focus ${
                state.apexConfig.zeroTouchEnabled
                  ? 'border-[var(--ac-ok)] bg-[var(--ac-accent-soft)] text-[var(--ac-ok)]'
                  : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)]'
              }`}
            >
              Automatización Zero-Touch: {state.apexConfig.zeroTouchEnabled ? 'Activa' : 'Inactiva'}
            </button>
            <button
              type="button"
              onClick={() => onNavigate('herramientas')}
              className={`px-3 py-1.5 text-xs font-medium rounded-lg border ac-focus ${
                state.apexConfig.overlayEnabled || state.apexConfig.overlayLiveVisible
                  ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                  : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)]'
              }`}
            >
              HUD Flotante: {state.apexConfig.overlayEnabled || state.apexConfig.overlayLiveVisible ? 'Listo' : 'Apagado'}
            </button>
          </div>

          {showAdbGuide && (
            <ol className="p-4 ac-surface-muted space-y-2 text-xs leading-relaxed text-[var(--ac-ink)] list-decimal list-inside">
              <li>Activa Opciones de desarrollador tocando 7 veces en Número de compilación.</li>
              <li>Conecta a una red Wi-Fi y activa Depuración inalámbrica.</li>
              <li>En Shizuku, elige Emparejar e introduce el código de 6 dígitos en la notificación.</li>
              <li>Inicia el servicio Shizuku y vuelve a Atlas Core para verificar UID 2000.</li>
            </ol>
          )}
        </div>

        {/* Thermal guard web simulator */}
        <div className="lg:col-span-5 ac-surface p-6 flex flex-col justify-between">
          <div>
            <h2 className="font-display text-lg font-semibold">Simulador térmico web</h2>
            <p className="text-xs text-[var(--ac-ink-muted)] mt-1 leading-relaxed">
              En el APK lee el sensor real de batería/dispositivo. Normal ≤38 °C · Degradar Apex &gt;41 °C · Rollback Apex &gt;44 °C.
            </p>
            <div className="mt-4 grid grid-cols-2 sm:grid-cols-5 gap-2">
              <button
                type="button"
                onClick={() =>
                  setState((prev) => ({
                    ...prev,
                    telemetry: { ...prev.telemetry, tempC: null, isSimulatedTemp: false },
                  }))
                }
                className={`py-2.5 px-2 text-xs font-medium rounded-[var(--ac-radius-sm)] border min-h-[44px] transition-colors ac-focus ${
                  state.telemetry.tempC === null
                    ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-ink)]'
                    : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)]'
                }`}
              >
                Real (N/D)
              </button>
              {[
                { label: 'Normal', temp: 34 },
                { label: 'Precaución', temp: 40 },
                { label: 'Degradar', temp: 41.5 },
                { label: 'Rollback', temp: 44.5 },
              ].map((preset) => (
                <button
                  key={preset.label}
                  type="button"
                  onClick={() =>
                    setState((prev) => ({
                      ...prev,
                      telemetry: { ...prev.telemetry, tempC: preset.temp, isSimulatedTemp: true },
                    }))
                  }
                  className={`py-2.5 px-2 text-xs font-medium rounded-[var(--ac-radius-sm)] border min-h-[44px] transition-colors ac-focus ${
                    state.telemetry.tempC !== null && Math.abs(state.telemetry.tempC - preset.temp) < 0.6
                      ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-ink)]'
                      : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)]'
                  }`}
                >
                  {preset.label} · {preset.temp}° (sim)
                </button>
              ))}
            </div>
          </div>

          <label className="mt-5 pt-4 border-t border-[var(--ac-border)] flex items-center justify-between gap-3 cursor-pointer">
            <span className="text-xs text-[var(--ac-ink-muted)]">
              Probar estado <span className="font-mono-tabular">FAILED_VERIFICATION</span> (rollback automático)
            </span>
            <input
              type="checkbox"
              checked={state.simulateVerifyFailure}
              onChange={(e) =>
                setState((prev) => ({ ...prev, simulateVerifyFailure: e.target.checked }))
              }
              className="h-4 w-4 accent-[var(--ac-accent)] shrink-0"
            />
          </label>
        </div>
      </section>

      {/* 11 Perfiles situacionales */}
      <section className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-xl font-semibold">{t.profilesTitle} ({state.profiles.length})</h2>
            <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
              Cada perfil aplica cambios mediante P-S-E-V-J y restaura el snapshot exacto al salir.
            </p>
          </div>
          <div className="flex items-center gap-2">
            {state.exitProfileSnapshot && (
              <button
                type="button"
                onClick={exitActiveProfile}
                className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                Salir y restaurar
              </button>
            )}
            <button
              type="button"
              onClick={() => setShowNewProfile((v) => !v)}
              className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
            >
              <Plus className="w-3.5 h-3.5" />
              Nuevo perfil
            </button>
          </div>
        </div>

        {showNewProfile && (
          <form onSubmit={handleCreateProfile} className="ac-surface p-5 flex flex-col sm:flex-row gap-3 items-end">
            <div className="flex-1 w-full">
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Nombre del perfil</label>
              <input
                type="text"
                value={newProfileName}
                onChange={(e) => setNewProfileName(e.target.value)}
                placeholder="Ej. Lectura nocturna"
                className="w-full px-3 py-2.5 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                required
              />
            </div>
            <div className="flex-1 w-full">
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Descripción</label>
              <input
                type="text"
                value={newProfileDesc}
                onChange={(e) => setNewProfileDesc(e.target.value)}
                placeholder="Guarda tus ajustes actuales"
                className="w-full px-3 py-2.5 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              />
            </div>
            <button
              type="submit"
              className="ac-btn-primary px-4 py-2.5 text-sm font-medium min-h-[42px] whitespace-nowrap ac-focus"
            >
              Guardar perfil
            </button>
          </form>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
          {state.profiles.map((p) => {
            const active = state.activeProfileId === p.id;
            return (
              <button
                key={p.id}
                type="button"
                onClick={() => applyProfile(p.id)}
                className={`ac-surface p-4 text-left flex flex-col justify-between min-h-[112px] transition-colors ac-focus ${
                  active ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]' : 'hover:border-[var(--ac-border-strong)]'
                }`}
              >
                <div className="flex items-start justify-between gap-2 w-full">
                  <span className="font-display font-semibold text-base">{p.name}</span>
                  <span className="text-xs font-mono-tabular text-[var(--ac-ink-muted)]">
                    {active ? 'Activo' : `${p.target.animationScale}x · ${p.target.refreshMode} Hz`}
                  </span>
                </div>
                <p className="text-xs text-[var(--ac-ink-muted)] mt-2 leading-snug">{p.description}</p>
              </button>
            );
          })}
        </div>
      </section>

      {/* Compatibilidad OEM honesta */}
      <section className="space-y-3">
        <h2 className="font-display text-lg font-semibold">Compatibilidad OEM honesta</h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
          {OEM_COMPAT_MATRIX.map((row) => (
            <div key={row.oem} className="ac-surface p-4 space-y-1">
              <p className="text-sm font-semibold">{row.oem}</p>
              <p className="text-xs text-[var(--ac-ink-muted)] leading-snug">{row.note}</p>
            </div>
          ))}
        </div>
      </section>

      {/* Novedades y accesos directos */}
      <section className="space-y-3">
        <h2 className="font-display text-lg font-semibold">Novedades y accesos directos</h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
          {[
            { section: 'modulos' as NavSection, title: 'Lista blanca y negra', desc: 'Reglas AllowlistExecutor editables con firma HMAC.', icon: ShieldCheck },
            { section: 'ia' as NavSection, title: 'IA local anticipatoria', desc: 'Pronóstico sin API key y chat local persistente.', icon: Sparkles },
            { section: 'herramientas' as NavSection, title: 'EffectVerifier y CPU/IO', desc: 'Blur/Hz/cortina verificados y fstrim con guardas.', icon: Cpu },
            { section: 'sistema' as NavSection, title: 'Temas, QR y respaldo', desc: '9 temas (4 oscuros + 4 claros + Material You), QR y permisos.', icon: Wifi },
          ].map((item) => {
            const Icon = item.icon;
            return (
              <button
                key={item.title}
                type="button"
                onClick={() => onNavigate(item.section)}
                className="ac-surface p-4 text-left hover:border-[var(--ac-border-strong)] transition-colors ac-focus"
              >
                <Icon className="w-4 h-4 text-[var(--ac-accent)]" />
                <p className="font-medium text-sm mt-2">{item.title}</p>
                <p className="text-xs text-[var(--ac-ink-muted)] mt-1 leading-snug">{item.desc}</p>
              </button>
            );
          })}
        </div>
      </section>

      <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed pt-2 border-t border-[var(--ac-border)]">
        {t.honestPreviewNote}
      </p>
    </div>
  );
}
