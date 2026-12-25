import React, { useEffect, useMemo, useState } from 'react';
import {
  Activity,
  BatteryCharging,
  Blocks,
  BookLock,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Cpu,
  ExternalLink,
  Gamepad2,
  Gauge,
  MemoryStick,
  MessageSquare,
  Mic,
  Monitor,
  Moon,
  PauseCircle,
  PlayCircle,
  Plus,
  RotateCcw,
  ShieldCheck,
  Sun,
  Thermometer,
  Trash2,
} from 'lucide-react';
import { useAtlas, resolveUseDark } from '../core/AtlasContext';
import { computeHealthScore } from '../core/allowlist';
import { OEM_COMPAT_MATRIX, THEME_PRESETS, V4_PALETTES, resolveTodoListoTarget } from '../core/defaults';
import { humanizeForBeginners, humanizeProfile } from '../core/antiJargon';
import {
  evaluateThermalGuard,
  getCheckStatusMeta,
  RealBenchmarkRun,
  runRealSystemChecks,
  runRepeatableBenchmark,
  SystemCheckItem,
} from '../core/diagnosticsAndBench';
import { AtlasProfile, AtlasRoute, DarkModePreference, NavSection, PrivilegeMode, V4ThemePalette } from '../types/atlas';

interface InicioViewProps {
  onNavigate: (target: NavSection | AtlasRoute) => void;
}

function LilithAvatar() {
  return (
    <div
      className="relative w-20 h-20 sm:w-24 sm:h-24 shrink-0 rounded-[24px] flex items-center justify-center overflow-hidden border border-[var(--ac-border-strong)]"
      style={{
        background:
          'radial-gradient(circle at 30% 25%, rgba(0, 229, 255, 0.28), rgba(16, 23, 34, 0.96) 62%, rgba(52, 211, 153, 0.22) 100%)',
      }}
      aria-hidden="true"
    >
      <svg viewBox="0 0 96 96" className="w-full h-full" fill="none">
        <defs>
          <linearGradient id="lilithGrad" x1="14" y1="12" x2="84" y2="86" gradientUnits="userSpaceOnUse">
            <stop stopColor="#00E5FF" />
            <stop offset="1" stopColor="#34D399" />
          </linearGradient>
          <linearGradient id="lilithCore" x1="30" y1="30" x2="66" y2="70" gradientUnits="userSpaceOnUse">
            <stop stopColor="#0B2230" />
            <stop offset="1" stopColor="#081620" />
          </linearGradient>
        </defs>
        <circle cx="48" cy="48" r="40" stroke="url(#lilithGrad)" strokeOpacity="0.28" strokeWidth="1.2" strokeDasharray="6 4" />
        <circle cx="48" cy="48" r="32" stroke="url(#lilithGrad)" strokeOpacity="0.45" strokeWidth="1.5" />
        <path
          d="M22 80C24 66 34 59 48 59C62 59 72 66 74 80"
          stroke="url(#lilithGrad)"
          strokeWidth="2.5"
          strokeLinecap="round"
          fill="rgba(0, 229, 255, 0.08)"
        />
        <path
          d="M48 22C36.5 22 29 30.5 29 42C29 52.5 36.2 60 48 60C59.8 60 67 52.5 67 42C67 30.5 59.5 22 48 22Z"
          fill="url(#lilithCore)"
          stroke="url(#lilithGrad)"
          strokeWidth="2.2"
        />
        <path
          d="M31 35C35 28 42 25 48 25C56 25 62 29 65 36"
          stroke="url(#lilithGrad)"
          strokeWidth="2"
          strokeLinecap="round"
        />
        <path d="M37 43C38.5 40.5 41.5 40.5 43 43" stroke="#00E5FF" strokeWidth="2.6" strokeLinecap="round" />
        <path d="M53 43C54.5 40.5 57.5 40.5 59 43" stroke="#34D399" strokeWidth="2.6" strokeLinecap="round" />
        <path d="M43 51C45.2 53.2 50.8 53.2 53 51" stroke="url(#lilithGrad)" strokeWidth="2" strokeLinecap="round" />
        <path d="M48 13L51.5 18L48 23L44.5 18L48 13Z" fill="url(#lilithGrad)" />
      </svg>
    </div>
  );
}

const BENCH_STORAGE_KEY = 'atlas_core_real_bench_v1';

function loadBenchHistory(): RealBenchmarkRun[] {
  try {
    const raw = window.localStorage.getItem(BENCH_STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed.slice(0, 5) : [];
  } catch {
    return [];
  }
}

export function InicioView({ onNavigate }: InicioViewProps) {
  const { state, setState, executePsevj, applyProfile, exitActiveProfile, pushToast } = useAtlas();
  const [todoMsg, setTodoMsg] = useState<string | null>(null);
  const [runningTodo, setRunningTodo] = useState(false);
  const [checkProgress, setCheckProgress] = useState<{ done: number; total: number; current: string } | null>(null);
  const [checkItems, setCheckItems] = useState<SystemCheckItem[]>([]);
  const [showCheckTech, setShowCheckTech] = useState(false);

  const [runningBench, setRunningBench] = useState(false);
  const [benchHistory, setBenchHistory] = useState<RealBenchmarkRun[]>(() =>
    typeof window !== 'undefined' ? loadBenchHistory() : [],
  );

  const [showTechDetails, setShowTechDetails] = useState(false);
  const [showAdbGuide, setShowAdbGuide] = useState(false);
  const [showNewProfile, setShowNewProfile] = useState(false);
  const [newProfileName, setNewProfileName] = useState('');
  const [newProfileDesc, setNewProfileDesc] = useState('');

  const isBeginner = state.uxMode === 'principiante';
  const useDark = resolveUseDark(state.darkModePreference);
  const thermalGuard = evaluateThermalGuard(state.telemetry.tempC);
  const todoTargetScale = resolveTodoListoTarget(state);
  const heavyPaused = Boolean(state.heavyTasksPausedByThermal) || thermalGuard.shouldPauseHeavyTasks;

  const cpuCores =
    typeof navigator !== 'undefined' && typeof navigator.hardwareConcurrency === 'number' && navigator.hardwareConcurrency > 0
      ? navigator.hardwareConcurrency
      : null;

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

  // Auto-pause heavy tasks and notify Lilith when temperature crosses caution/critical threshold
  useEffect(() => {
    if (thermalGuard.shouldPauseHeavyTasks && !state.heavyTasksPausedByThermal) {
      const alertText =
        thermalGuard.level === 'critical'
          ? 'Aviso de calor alto: pausamos tareas pesadas automáticamente para cuidar tu teléfono.'
          : 'Aviso de temperatura: el equipo se está calentando y pausamos tareas pesadas por precaución.';
      setState((prev) => ({
        ...prev,
        heavyTasksPausedByThermal: true,
        aiMessages: [
          ...prev.aiMessages,
          {
            id: `lilith_thermal_${Date.now()}`,
            role: 'local',
            text: alertText,
            at: new Date().toISOString(),
            model: 'Lilith IA v4.2.2',
          },
        ],
      }));
      pushToast(alertText, thermalGuard.level === 'critical' ? 'danger' : 'warn');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [thermalGuard.level, thermalGuard.shouldPauseHeavyTasks]);

  const handleToggleThermalPause = async () => {
    const nextPaused = !state.heavyTasksPausedByThermal;
    if (!nextPaused && thermalGuard.shouldPauseHeavyTasks) {
      pushToast('No conviene reanudar tareas pesadas mientras la temperatura siga alta.', 'warn');
      return;
    }
    setState((prev) => ({
      ...prev,
      heavyTasksPausedByThermal: nextPaused,
      aiMessages: [
        ...prev.aiMessages,
        {
          id: `lilith_pause_${Date.now()}`,
          role: 'local',
          text: nextPaused
            ? 'Entendido: pausé las pruebas y tareas exigentes para proteger tu equipo.'
            : 'Tareas pesadas reanudadas. Seguiré vigilando la temperatura.',
          at: new Date().toISOString(),
          model: 'Lilith IA v4.2.2',
        },
      ],
    }));
    await executePsevj({
      action: nextPaused
        ? 'Protección térmica: tareas pesadas en pausa'
        : 'Protección térmica: tareas pesadas reanudadas',
      moduleId: 'atlas.thermal_guard',
      command: nextPaused ? 'thermal pause' : 'thermal resume',
      risk: 'Seguro',
      skipAllowlist: true,
      reversible: true,
      probeStatus: state.telemetry.tempC !== null && !state.telemetry.isSimulatedTemp ? 'VERIFIED_WITH_PROBE' : 'APPLIED_NO_PROBE',
      apply: (s) => ({ ...s, heavyTasksPausedByThermal: nextPaused }),
    });
  };

  const handleTodo = async () => {
    setRunningTodo(true);
    setCheckItems([]);
    setShowCheckTech(false);
    setCheckProgress({ done: 0, total: 6, current: 'Iniciando…' });

    const items = await runRealSystemChecks(state, (doneItems, currentLabel, done, total) => {
      setCheckItems(doneItems);
      setCheckProgress({ done, total, current: currentLabel });
    });

    const verifiedCount = items.filter((i) => i.status === 'VERIFIED_WITH_PROBE').length;
    const unavailableCount = items.filter((i) => i.status === 'UNAVAILABLE').length;
    const failedCount = items.filter((i) => i.status === 'FAILED').length;
    const summary =
      failedCount > 0
        ? `Comprobación lista: ${failedCount} punto(s) requieren atención, ${verifiedCount} verificado(s), ${unavailableCount} no disponible(s) aquí.`
        : `Comprobación lista: ${verifiedCount} verificado(s), ${items.length - verifiedCount - unavailableCount} revisado(s) sin sonda, ${unavailableCount} no disponible(s) en web.`;

    setTodoMsg(summary);
    setCheckProgress(null);
    setRunningTodo(false);

    await executePsevj({
      action: 'Comprobación general del equipo',
      moduleId: 'atlas.panel_checks',
      command: 'panel check-all',
      risk: 'Seguro',
      skipAllowlist: true,
      reversible: false,
      probeStatus: verifiedCount > 0 ? 'VERIFIED_WITH_PROBE' : 'APPLIED_NO_PROBE',
      apply: (s) => s,
    });
  };

  const handleRunBenchmark = async () => {
    if (heavyPaused) {
      pushToast('Prueba en pausa por protección térmica. Espera a que el equipo enfríe o reanuda el control térmico.', 'warn');
      return;
    }
    setRunningBench(true);
    try {
      const run = await runRepeatableBenchmark();
      setBenchHistory((prev) => {
        const next = [run, ...prev].slice(0, 5);
        try {
          window.localStorage.setItem(BENCH_STORAGE_KEY, JSON.stringify(next));
        } catch {
          // ignore storage quota errors
        }
        return next;
      });
      pushToast('Prueba real completada sin puntuaciones inventadas.', 'ok');
    } catch {
      pushToast('No se pudo completar la prueba en este navegador.', 'danger');
    } finally {
      setRunningBench(false);
    }
  };

  const handleQuickVoiceCheck = () => {
    const win = window as unknown as {
      SpeechRecognition?: new () => {
        lang: string;
        onresult: (e: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void;
        onerror: () => void;
        start: () => void;
      };
      webkitSpeechRecognition?: new () => {
        lang: string;
        onresult: (e: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void;
        onerror: () => void;
        start: () => void;
      };
    };
    const SpeechRec = win.SpeechRecognition || win.webkitSpeechRecognition;
    if (!SpeechRec) {
      pushToast('Micrófono de voz no compatible en este navegador. Puedes escribir «Código 12» en Lilith IA.', 'info');
      onNavigate('ia');
      return;
    }
    try {
      const rec = new SpeechRec();
      rec.lang = state.locale === 'en' ? 'en-US' : 'es-ES';
      pushToast('Escuchando comando de voz… di «Código 12».', 'info');
      rec.onresult = (e) => {
        const transcript = e.results[0]?.[0]?.transcript ?? '';
        if (/c[oó]digo\s*12|code\s*12/i.test(transcript)) {
          handleTodo();
        } else {
          pushToast(`Lilith escuchó: «${transcript}». Abriendo chat.`, 'info');
          onNavigate('ia');
        }
      };
      rec.onerror = () => {
        pushToast('No se pudo activar el micrófono. Abriendo Lilith IA para escribir.', 'warn');
        onNavigate('ia');
      };
      rec.start();
    } catch {
      onNavigate('ia');
    }
  };

  const handleSelectMode = (pref: DarkModePreference) => {
    const beforeSnapshot = {
      darkModePreference: state.darkModePreference,
      v4Palette: state.v4Palette,
      useV4ExpressiveTheme: state.useV4ExpressiveTheme,
      activeCustomThemeId: state.activeCustomThemeId,
      oledBlackEnabled: state.oledBlackEnabled,
      theme: state.theme,
    };
    const label = pref === 'dark' ? 'Tema Oscuro' : pref === 'light' ? 'Tema Claro' : 'Tema Automático';
    executePsevj({
      action: `Cambiar modo visual a ${label}`,
      moduleId: 'atlas.theme',
      command: `theme mode ${pref}`,
      risk: 'Seguro',
      skipAllowlist: true,
      reversible: true,
      keyPath: 'theme.snapshot',
      beforeValue: beforeSnapshot,
      afterValue: { ...beforeSnapshot, darkModePreference: pref },
      apply: (prev) => ({ ...prev, darkModePreference: pref }),
    });
  };

  const handleSelectPalette = (paletteId: V4ThemePalette) => {
    const beforeSnapshot = {
      darkModePreference: state.darkModePreference,
      v4Palette: state.v4Palette,
      useV4ExpressiveTheme: state.useV4ExpressiveTheme,
      activeCustomThemeId: state.activeCustomThemeId,
      oledBlackEnabled: state.oledBlackEnabled,
      theme: state.theme,
    };
    const found = V4_PALETTES.find((p) => p.id === paletteId);
    executePsevj({
      action: `Estilo «${found?.name ?? paletteId}» activado`,
      moduleId: 'atlas.theme',
      command: `theme palette ${paletteId}`,
      risk: 'Seguro',
      skipAllowlist: true,
      reversible: true,
      keyPath: 'theme.snapshot',
      beforeValue: beforeSnapshot,
      afterValue: { ...beforeSnapshot, v4Palette: paletteId, useV4ExpressiveTheme: true, activeCustomThemeId: null },
      apply: (prev) => ({
        ...prev,
        v4Palette: paletteId,
        useV4ExpressiveTheme: true,
        activeCustomThemeId: null,
      }),
    });
  };

  const handleRestoreFactoryTheme = () => {
    const beforeSnapshot = {
      darkModePreference: state.darkModePreference,
      v4Palette: state.v4Palette,
      useV4ExpressiveTheme: state.useV4ExpressiveTheme,
      activeCustomThemeId: state.activeCustomThemeId,
      oledBlackEnabled: state.oledBlackEnabled,
      theme: state.theme,
    };
    executePsevj({
      action: 'Restaurar tema de fábrica (Carbono oscuro)',
      moduleId: 'atlas.theme',
      command: 'theme reset factory',
      risk: 'Seguro',
      skipAllowlist: true,
      reversible: true,
      keyPath: 'theme.snapshot',
      beforeValue: beforeSnapshot,
      afterValue: {
        darkModePreference: 'dark' as DarkModePreference,
        v4Palette: 'apex_cyber' as V4ThemePalette,
        useV4ExpressiveTheme: true,
        activeCustomThemeId: null,
        oledBlackEnabled: false,
        theme: THEME_PRESETS[0],
      },
      apply: (prev) => ({
        ...prev,
        darkModePreference: 'dark',
        v4Palette: 'apex_cyber',
        useV4ExpressiveTheme: true,
        activeCustomThemeId: null,
        oledBlackEnabled: false,
        theme: THEME_PRESETS[0],
      }),
    });
  };

  const handleSetPrivilege = (mode: PrivilegeMode) => {
    setState((prev) => ({ ...prev, privilegeMode: mode }));
    const label =
      mode === 'none'
        ? 'Modo solo lectura activo.'
        : mode === 'shizuku'
          ? 'Asistente de permisos seleccionado.'
          : mode === 'wss'
            ? 'Permiso de ajustes protegidos seleccionado.'
            : 'AxManager seleccionado (se valida en el APK).';
    pushToast(isBeginner ? label : `Modo de privilegio: ${mode}`, 'info');
  };

  const handleCreateProfile = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newProfileName.trim()) return;
    const custom: AtlasProfile = {
      id: `custom_${Date.now()}`,
      name: newProfileName.trim(),
      description: newProfileDesc.trim() || 'Perfil personalizado con tus ajustes actuales.',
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

  const activePaletteId: V4ThemePalette | null =
    state.useV4ExpressiveTheme !== false && !state.activeCustomThemeId ? (state.v4Palette ?? null) : null;

  const latestBench = benchHistory[0] ?? null;
  const onlineModulesCount = state.modules.filter((m) => m.enabled).length;
  const hudOn = state.apexConfig.overlayLiveVisible || state.activeGameSession?.overlayActive === true;

  const statusToneStyle = (tone: 'ok' | 'warn' | 'muted' | 'danger'): React.CSSProperties => {
    if (tone === 'ok') return { color: 'var(--ac-ok)', borderColor: 'var(--ac-ok)' };
    if (tone === 'warn') return { color: 'var(--ac-warn)', borderColor: 'var(--ac-warn)' };
    if (tone === 'danger') return { color: 'var(--ac-danger)', borderColor: 'var(--ac-danger)' };
    return { color: 'var(--ac-ink-muted)', borderColor: 'var(--ac-border)' };
  };

  return (
    <div className="space-y-7">
      {/* 1. Hero Lilith IA */}
      <section className="ac-hero-glow p-6 sm:p-8">
        <div className="flex flex-col sm:flex-row sm:items-center gap-5 sm:gap-6">
          <LilithAvatar />
          <div className="min-w-0 flex-1 space-y-2">
            <div className="flex flex-wrap items-center gap-2 text-xs text-[var(--ac-ink-muted)]">
              <span className="font-medium text-[var(--ac-accent)]">Lilith IA</span>
              <span aria-hidden="true">·</span>
              <span>Asistente local privada</span>
              <span aria-hidden="true">·</span>
              <span>Atlas Core v4.2.2</span>
            </div>
            <h1 className="font-display text-2xl sm:text-3xl font-bold tracking-tight text-[var(--ac-ink)] text-balance">
              Hola, soy Lilith. Tu equipo está listo para cuidarse.
            </h1>
            <p className="text-sm text-[var(--ac-ink-muted)] leading-relaxed max-w-2xl">
              {isBeginner
                ? 'Te ayudo a mantener la batería, la temperatura y la fluidez en buen estado sin palabras técnicas ni riesgos innecesarios.'
                : 'Supervisión local en tu dispositivo con comprobaciones seguras, respaldo previo y verificación honesta de cada cambio.'}
            </p>
            <div className="flex flex-wrap items-center gap-2.5 pt-2">
              <button
                type="button"
                onClick={() => onNavigate('ia')}
                className="ac-btn-secondary px-4 py-2.5 text-xs font-semibold min-h-[42px] inline-flex items-center gap-2 ac-focus"
              >
                <MessageSquare className="w-4 h-4 text-[var(--ac-accent)] shrink-0" />
                <span>Hablar con Lilith</span>
              </button>
              <button
                type="button"
                onClick={handleQuickVoiceCheck}
                className="ac-btn-secondary px-4 py-2.5 text-xs font-semibold min-h-[42px] inline-flex items-center gap-2 ac-focus"
                aria-label="Usar voz Código 12"
              >
                <Mic className="w-4 h-4 text-[var(--ac-accent-secondary,var(--ac-ok))] shrink-0" />
                <span>Voz · Código 12</span>
              </button>
              <button
                type="button"
                onClick={() => onNavigate('diario')}
                className="px-3 py-2 text-xs font-medium text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)] min-h-[42px] transition-colors ac-focus"
              >
                Ver diario ({state.journal.length})
              </button>
            </div>
          </div>
        </div>
      </section>

      {/* 2. Tarjeta «Todo listo» con CPU / RAM / Batería + Botón «Comprobar todo» paso a paso */}
      <section className="ac-card-expressive p-6 sm:p-7 space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-xl sm:text-2xl font-bold tracking-tight">Todo listo</h2>
            <p className="text-xs sm:text-sm text-[var(--ac-ink-muted)] mt-0.5">
              {health.score !== null
                ? `Lecturas disponibles en rango (${health.knownFactors} dato${health.knownFactors === 1 ? '' : 's'} real${health.knownFactors === 1 ? '' : 'es'}).`
                : 'En el navegador solo mostramos los datos reales disponibles; nunca inventamos lecturas.'}
            </p>
          </div>
          {!isBeginner && (
            <span className="text-xs font-medium text-[var(--ac-ink-muted)] tabular-nums">
              Escala objetivo: {todoTargetScale}x
            </span>
          )}
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div className="p-4 rounded-[18px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] flex flex-col gap-1.5">
            <div className="flex items-center justify-between text-[var(--ac-ink-muted)]">
              <span className="text-xs font-medium">CPU</span>
              <Cpu className="w-4 h-4 text-[var(--ac-accent)] shrink-0" />
            </div>
            <p className="font-display text-2xl font-bold tabular-nums">
              {cpuCores !== null ? `${cpuCores} núcleos` : 'No disponible'}
            </p>
            <p className="text-xs text-[var(--ac-ink-muted)]">
              {cpuCores !== null ? 'Dato real del navegador' : 'No expuesto en esta vista'}
            </p>
          </div>

          <div className="p-4 rounded-[18px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] flex flex-col gap-1.5">
            <div className="flex items-center justify-between text-[var(--ac-ink-muted)]">
              <span className="text-xs font-medium">RAM</span>
              <MemoryStick className="w-4 h-4 text-[var(--ac-accent-secondary,var(--ac-ok))] shrink-0" />
            </div>
            <p className="font-display text-2xl font-bold tabular-nums">
              {state.telemetry.ramTotalGb !== null
                ? state.telemetry.ramUsedGb !== null
                  ? `${state.telemetry.ramUsedGb}/${state.telemetry.ramTotalGb} GB`
                  : `~${state.telemetry.ramTotalGb} GB`
                : 'No disponible'}
            </p>
            <p className="text-xs text-[var(--ac-ink-muted)]">
              {state.telemetry.ramTotalGb !== null ? 'Memoria reportada' : 'Solo visible en la app Android'}
            </p>
          </div>

          <div className="p-4 rounded-[18px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] flex flex-col gap-1.5">
            <div className="flex items-center justify-between text-[var(--ac-ink-muted)]">
              <span className="text-xs font-medium">Batería</span>
              <BatteryCharging className="w-4 h-4 text-[var(--ac-ok)] shrink-0" />
            </div>
            <p className="font-display text-2xl font-bold tabular-nums">
              {state.telemetry.batteryPct !== null ? `${state.telemetry.batteryPct}%` : 'No disponible'}
            </p>
            <p className="text-xs text-[var(--ac-ink-muted)]">
              {state.telemetry.batteryPct !== null
                ? state.telemetry.charging
                  ? 'Cargando ahora'
                  : 'En uso normal'
                : 'No expuesta por el navegador'}
            </p>
          </div>
        </div>

        <div className="flex flex-col sm:flex-row sm:items-center gap-4">
          <button
            type="button"
            onClick={handleTodo}
            disabled={runningTodo}
            className="ac-btn-gradient w-full sm:w-auto sm:min-w-[260px] px-7 py-4 text-base font-bold min-h-[54px] inline-flex items-center justify-center gap-2.5 ac-focus"
          >
            <CheckCircle2 className="w-5 h-5 shrink-0" />
            <span>{runningTodo ? 'Comprobando…' : 'Comprobar todo'}</span>
          </button>
          {todoMsg && (
            <p className="text-sm font-medium text-[var(--ac-accent)]" role="status">
              {todoMsg}
            </p>
          )}
        </div>

        {/* Per-step progress bar */}
        {checkProgress && (
          <div className="space-y-2" aria-live="polite">
            <div className="flex items-center justify-between text-xs text-[var(--ac-ink-muted)]">
              <span>Revisando: {checkProgress.current}</span>
              <span className="tabular-nums">
                {checkProgress.done}/{checkProgress.total}
              </span>
            </div>
            <div className="h-2 rounded-full bg-[var(--ac-surface-2)] overflow-hidden">
              <div
                className="h-full rounded-full transition-all duration-200"
                style={{
                  width: `${Math.round((checkProgress.done / Math.max(1, checkProgress.total)) * 100)}%`,
                  background: 'linear-gradient(90deg, #00E5FF, #34D399)',
                }}
              />
            </div>
          </div>
        )}

        {/* Structured honest check results */}
        {checkItems.length > 0 && (
          <div className="space-y-3 pt-2 border-t border-[var(--ac-border)]">
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2.5">
              {checkItems.map((item) => {
                const meta = getCheckStatusMeta(item.status);
                return (
                  <div
                    key={item.id}
                    className="p-3.5 rounded-[16px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] space-y-1.5"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-xs font-semibold text-[var(--ac-ink)]">{item.label}</span>
                      <span
                        className="text-[10px] font-semibold px-2 py-0.5 rounded-full border shrink-0"
                        style={statusToneStyle(meta.tone)}
                      >
                        {isBeginner ? meta.labelBeginner : meta.labelAdvanced}
                      </span>
                    </div>
                    <p className="text-sm font-display font-semibold tabular-nums text-[var(--ac-ink)]">
                      {item.valueText}
                    </p>
                    <p className="text-[11px] text-[var(--ac-ink-muted)] leading-snug">
                      {isBeginner ? humanizeForBeginners(item.plainSummary, true) : item.plainSummary}
                    </p>
                    {!isBeginner && showCheckTech && (
                      <p className="text-[10px] font-mono-tabular text-[var(--ac-ink-muted)] pt-1 border-t border-[var(--ac-border)] break-all">
                        {item.techDetail}
                      </p>
                    )}
                  </div>
                );
              })}
            </div>

            {!isBeginner && (
              <button
                type="button"
                onClick={() => setShowCheckTech((v) => !v)}
                className="text-xs font-medium text-[var(--ac-accent)] hover:underline inline-flex items-center gap-1 ac-focus"
              >
                {showCheckTech ? <ChevronUp className="w-3.5 h-3.5" /> : <ChevronDown className="w-3.5 h-3.5" />}
                <span>{showCheckTech ? 'Ocultar detalle técnico' : 'Ver detalle técnico'}</span>
              </button>
            )}
          </div>
        )}
      </section>

      {/* 2b. Accesos rápidos solicitados (Limpiar, Pantalla, Modo Banco, Memoria, Diario, Comprobar todo) */}
      <section className="space-y-3" aria-label="Accesos rápidos">
        <div className="flex items-center justify-between gap-2">
          <h2 className="font-display text-lg font-bold">Accesos rápidos</h2>
          <span className="text-xs text-[var(--ac-ink-muted)]">Todo a la mano en un toque</span>
        </div>
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-2.5">
          {[
            { id: 'limpiar', label: 'Limpiar', desc: 'Espacio y restos', icon: Trash2, action: () => onNavigate({ section: 'limpiar', limpiarTab: 'archivos' }) },
            { id: 'pantalla', label: 'Pantalla', desc: 'Resolución y panel', icon: Monitor, action: () => onNavigate({ section: 'herramientas', category: 'pantalla' }) },
            { id: 'banco', label: 'Modo Banco', desc: 'Proteger apps banco', icon: ShieldCheck, action: () => onNavigate({ section: 'herramientas', category: 'apps' }) },
            { id: 'memoria', label: 'Memoria', desc: 'Liberar RAM segura', icon: MemoryStick, action: () => onNavigate({ section: 'limpiar', limpiarTab: 'memoria' }) },
            { id: 'diario', label: 'Diario', desc: 'Historial y revertir', icon: BookLock, action: () => onNavigate({ section: 'ia', iaSub: 'diario' }) },
            { id: 'comprobar', label: 'Comprobar todo', desc: 'Revisión guiada', icon: CheckCircle2, action: () => handleTodo() },
          ].map((qa) => {
            const Icon = qa.icon;
            return (
              <button
                key={qa.id}
                type="button"
                onClick={qa.action}
                className="ac-card-expressive p-3.5 text-left flex flex-col gap-1.5 hover:border-[var(--ac-accent)] transition-colors ac-focus"
              >
                <Icon className="w-4 h-4 text-[var(--ac-accent)] shrink-0" />
                <span className="text-sm font-semibold text-[var(--ac-ink)] leading-tight">{qa.label}</span>
                <span className="text-[11px] text-[var(--ac-ink-muted)] leading-snug">{qa.desc}</span>
              </button>
            );
          })}
        </div>
      </section>

      {/* 3. Perfiles — un solo Activo, sin Hz ni 0.2x en Principiante */}
      <section className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-xl font-bold">Perfiles</h2>
            <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
              Elige cómo quieres usar tu teléfono hoy. Solo un perfil permanece activo.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            {state.exitProfileSnapshot && (
              <button
                type="button"
                onClick={exitActiveProfile}
                className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                Restaurar anterior
              </button>
            )}
            {state.activeProfileId !== 'equilibrado' && (
              <button
                type="button"
                onClick={() => applyProfile('equilibrado')}
                className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
              >
                Restaurar de fábrica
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
          <form onSubmit={handleCreateProfile} className="ac-card-expressive p-5 flex flex-col sm:flex-row gap-3 items-end">
            <div className="flex-1 w-full">
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Nombre del perfil</label>
              <input
                type="text"
                value={newProfileName}
                onChange={(e) => setNewProfileName(e.target.value)}
                placeholder="Ej. Lectura nocturna"
                className="w-full px-3 py-2.5 text-sm rounded-[14px] border border-[var(--ac-border)] bg-[var(--ac-bg)] text-[var(--ac-ink)] ac-focus"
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
                className="w-full px-3 py-2.5 text-sm rounded-[14px] border border-[var(--ac-border)] bg-[var(--ac-bg)] text-[var(--ac-ink)] ac-focus"
              />
            </div>
            <button
              type="submit"
              className="ac-btn-gradient px-5 py-2.5 text-sm font-bold min-h-[42px] whitespace-nowrap ac-focus"
            >
              Guardar
            </button>
          </form>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
          {state.profiles.map((p) => {
            const active = state.activeProfileId === p.id;
            const info = humanizeProfile(p, isBeginner);
            return (
              <button
                key={p.id}
                type="button"
                onClick={() => applyProfile(p.id)}
                className={`p-4 rounded-[20px] border text-left flex flex-col justify-between min-h-[110px] transition-all ac-focus ${
                  active
                    ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                    : 'border-[var(--ac-border)] bg-[var(--ac-surface)] hover:border-[var(--ac-border-strong)]'
                }`}
              >
                <div className="flex items-center justify-between gap-2 w-full">
                  <span className="font-display font-semibold text-base text-[var(--ac-ink)]">{p.name}</span>
                  {active ? (
                    <span className="px-2.5 py-0.5 text-[11px] font-bold rounded-full bg-[var(--ac-accent)] text-[var(--ac-accent-ink)] shrink-0">
                      Activo
                    </span>
                  ) : (
                    <span className={`text-[11px] text-[var(--ac-ink-muted)] shrink-0 ${isBeginner ? '' : 'font-mono-tabular'}`}>
                      {info.badge}
                    </span>
                  )}
                </div>
                <p className="text-xs text-[var(--ac-ink-muted)] mt-2 leading-snug">{info.description}</p>
              </button>
            );
          })}
        </div>
      </section>

      {/* 4. Guardas térmicas, HUD gaming, Benchmark real y Módulos en línea */}
      <section className="space-y-4">
        <h2 className="font-display text-xl font-bold">Protección y rendimiento</h2>
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {/* Guardas térmicas accionables */}
          <div className="ac-card-expressive p-5 space-y-4">
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 rounded-[14px] bg-[var(--ac-accent-soft)] flex items-center justify-center shrink-0">
                  <Thermometer className="w-5 h-5 text-[var(--ac-accent)]" />
                </div>
                <div>
                  <h3 className="font-display text-base font-semibold text-[var(--ac-ink)]">Guardas térmicas</h3>
                  <p className="text-xs text-[var(--ac-ink-muted)]">
                    {state.telemetry.tempC !== null
                      ? `${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (prueba)' : ''} · ${thermalGuard.label}`
                      : 'Temperatura no disponible en web'}
                  </p>
                </div>
              </div>
              <span
                className="text-[11px] font-semibold px-2.5 py-1 rounded-full border shrink-0"
                style={statusToneStyle(
                  thermalGuard.level === 'critical'
                    ? 'danger'
                    : thermalGuard.level === 'caution' || heavyPaused
                      ? 'warn'
                      : thermalGuard.level === 'normal'
                        ? 'ok'
                        : 'muted',
                )}
              >
                {heavyPaused ? 'En pausa' : thermalGuard.label}
              </span>
            </div>

            <div className="grid grid-cols-3 gap-2 text-[11px] text-center">
              <div className="p-2 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
                <span className="font-semibold text-[var(--ac-ok)] block">≤38 °C</span>
                <span className="text-[var(--ac-ink-muted)]">Normal</span>
              </div>
              <div className="p-2 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
                <span className="font-semibold text-[var(--ac-warn)] block">39–41 °C</span>
                <span className="text-[var(--ac-ink-muted)]">Precaución</span>
              </div>
              <div className="p-2 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
                <span className="font-semibold text-[var(--ac-danger)] block">≥42 °C</span>
                <span className="text-[var(--ac-ink-muted)]">Crítico</span>
              </div>
            </div>

            <p className="text-xs text-[var(--ac-ink-muted)] leading-snug">{thermalGuard.plainAdvice}</p>

            <div className="flex flex-wrap items-center gap-2.5">
              <button
                type="button"
                onClick={handleToggleThermalPause}
                className="ac-btn-secondary px-4 py-2 text-xs font-semibold min-h-[40px] inline-flex items-center gap-2 ac-focus"
              >
                {state.heavyTasksPausedByThermal ? (
                  <>
                    <PlayCircle className="w-4 h-4 text-[var(--ac-ok)]" />
                    <span>Reanudar tareas pesadas</span>
                  </>
                ) : (
                  <>
                    <PauseCircle className="w-4 h-4 text-[var(--ac-warn)]" />
                    <span>Pausar tareas pesadas</span>
                  </>
                )}
              </button>
              <button
                type="button"
                onClick={() => onNavigate({ section: 'herramientas', category: 'rendimiento' })}
                className="text-xs font-medium text-[var(--ac-accent)] hover:underline px-2 py-2 ac-focus"
              >
                Pantalla y rendimiento →
              </button>
            </div>
          </div>

          {/* Benchmark real y repetible */}
          <div className="ac-card-expressive p-5 space-y-4">
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 rounded-[14px] bg-[var(--ac-accent-soft)] flex items-center justify-center shrink-0">
                  <Gauge className="w-5 h-5 text-[var(--ac-accent)]" />
                </div>
                <div>
                  <h3 className="font-display text-base font-semibold text-[var(--ac-ink)]">Benchmark real</h3>
                  <p className="text-xs text-[var(--ac-ink-muted)]">
                    Mediciones reales repetibles sin puntuaciones inventadas.
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={handleRunBenchmark}
                disabled={runningBench || heavyPaused}
                className="ac-btn-gradient px-4 py-2 text-xs font-bold min-h-[40px] shrink-0 ac-focus"
              >
                {runningBench ? 'Midiendo…' : 'Ejecutar prueba real'}
              </button>
            </div>

            {latestBench ? (
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-xs font-mono-tabular">
                <div className="p-2.5 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
                  <span className="text-[10px] text-[var(--ac-ink-muted)] block font-sans">Cálculo</span>
                  <span className="font-semibold">{latestBench.cpuMs} ms</span>
                </div>
                <div className="p-2.5 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
                  <span className="text-[10px] text-[var(--ac-ink-muted)] block font-sans">Memoria</span>
                  <span className="font-semibold">
                    {latestBench.memoryMbPerSec !== null ? `${latestBench.memoryMbPerSec} MB/s` : 'N/D'}
                  </span>
                </div>
                <div className="p-2.5 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
                  <span className="text-[10px] text-[var(--ac-ink-muted)] block font-sans">Almacenamiento</span>
                  <span className="font-semibold">
                    {latestBench.storageIoMs !== null ? `${latestBench.storageIoMs} ms` : 'N/D'}
                  </span>
                </div>
                <div className="p-2.5 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
                  <span className="text-[10px] text-[var(--ac-ink-muted)] block font-sans">Fluidez web</span>
                  <span className="font-semibold">
                    {latestBench.frameCadenceFps !== null ? `${latestBench.frameCadenceFps} FPS` : 'N/D'}
                  </span>
                </div>
              </div>
            ) : (
              <p className="text-xs text-[var(--ac-ink-muted)] p-3 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
                Aún no has ejecutado una prueba real. Pulsa «Ejecutar prueba real» para medir CPU, memoria, guardado y fluidez de esta vista.
              </p>
            )}

            {benchHistory.length > 1 && (
              <p className="text-[11px] text-[var(--ac-ink-muted)]">
                Historial guardado: {benchHistory.length} ejecuciones · Anterior: {benchHistory[1].cpuMs} ms
              </p>
            )}
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          {/* HUD gaming */}
          <div className="ac-card-expressive p-5 flex flex-col justify-between gap-3">
            <div className="flex items-center justify-between w-full">
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 rounded-[14px] bg-[var(--ac-ok-soft)] flex items-center justify-center shrink-0">
                  <Gamepad2 className="w-5 h-5 text-[var(--ac-ok)]" />
                </div>
                <div>
                  <h3 className="font-display text-base font-semibold text-[var(--ac-ink)]">HUD gaming</h3>
                  <p className="text-xs text-[var(--ac-ink-muted)]">
                    Compacto, arrastrable y sin tapar botones ni barras.
                  </p>
                </div>
              </div>
              <span className="text-xs font-medium text-[var(--ac-ink-muted)]">{hudOn ? 'Activo' : 'Apagado'}</span>
            </div>
            <div className="flex flex-wrap items-center gap-2.5">
              <button
                type="button"
                onClick={() =>
                  setState((prev) => ({
                    ...prev,
                    apexConfig: {
                      ...prev.apexConfig,
                      overlayLiveVisible: !hudOn,
                      overlayCollapsed: true,
                    },
                  }))
                }
                className="ac-btn-secondary px-4 py-2 text-xs font-semibold min-h-[40px] ac-focus"
              >
                {hudOn ? 'Ocultar HUD' : 'Abrir vista previa HUD'}
              </button>
              <button
                type="button"
                onClick={() => onNavigate('juegos')}
                className="text-xs font-medium text-[var(--ac-accent)] hover:underline px-2 py-2 ac-focus"
              >
                Configurar juegos →
              </button>
            </div>
          </div>

          {/* Módulos en línea */}
          <button
            type="button"
            onClick={() => onNavigate('modulos')}
            className="ac-card-expressive p-5 text-left flex flex-col justify-between gap-3 ac-focus"
          >
            <div className="flex items-center justify-between w-full">
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 rounded-[14px] bg-[var(--ac-ok-soft)] flex items-center justify-center shrink-0">
                  <Blocks className="w-5 h-5 text-[var(--ac-ok)]" />
                </div>
                <div>
                  <h3 className="font-display text-base font-semibold text-[var(--ac-ink)]">Módulos en línea</h3>
                  <p className="text-xs text-[var(--ac-ink-muted)]">
                    Complementos oficiales verificados para ampliar funciones seguras.
                  </p>
                </div>
              </div>
              <span className="text-xs font-mono-tabular text-[var(--ac-ink-muted)]">
                {onlineModulesCount}/{state.modules.length}
              </span>
            </div>
          </button>
        </div>
      </section>

      {/* 5. Temas Claro / Oscuro con mini vista previa y UN SOLO Activo */}
      <section className="ac-card-expressive p-6 space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-xl font-bold">Temas Claro y Oscuro</h2>
            <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
              Cambia cuando quieras entre modo oscuro carbono y modo claro nítido.
            </p>
          </div>
          <div className="flex items-center gap-1.5 p-1 ac-surface-muted w-fit">
            {([
              { id: 'dark', label: 'Oscuro', icon: Moon },
              { id: 'light', label: 'Claro', icon: Sun },
              { id: 'auto', label: 'Auto', icon: Activity },
            ] as const).map((opt) => {
              const Icon = opt.icon;
              const active = state.darkModePreference === opt.id;
              return (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => handleSelectMode(opt.id)}
                  className={`px-3.5 py-2 text-xs font-semibold rounded-[12px] min-h-[38px] inline-flex items-center gap-1.5 transition-all ac-focus ${
                    active
                      ? 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)]'
                      : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                  }`}
                >
                  <Icon className="w-3.5 h-3.5 shrink-0" />
                  <span>{opt.label}</span>
                </button>
              );
            })}
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
          {V4_PALETTES.map((pal) => {
            const active = activePaletteId === pal.id;
            const previewBg = useDark ? pal.bgDark : '#F4F7F9';
            const previewCard = useDark ? '#141D2A' : '#FFFFFF';
            return (
              <button
                key={pal.id}
                type="button"
                onClick={() => handleSelectPalette(pal.id)}
                className={`p-3.5 rounded-[20px] border text-left transition-all ac-focus ${
                  active
                    ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                    : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]/50 hover:border-[var(--ac-border-strong)]'
                }`}
              >
                <div
                  className="h-16 rounded-[12px] p-2.5 flex flex-col justify-between border border-white/10 mb-3"
                  style={{ backgroundColor: previewBg }}
                  aria-hidden="true"
                >
                  <div className="flex items-center justify-between">
                    <span className="h-1.5 w-10 rounded-full" style={{ backgroundColor: pal.primary }} />
                    <span className="h-2.5 w-2.5 rounded-full" style={{ backgroundColor: pal.secondary }} />
                  </div>
                  <div className="flex gap-1.5">
                    <div className="h-5 flex-1 rounded-md" style={{ backgroundColor: previewCard }} />
                    <div className="h-5 w-10 rounded-md" style={{ backgroundColor: pal.primary }} />
                  </div>
                </div>

                <div className="flex items-center justify-between gap-2">
                  <span className="font-display text-sm font-semibold text-[var(--ac-ink)]">{pal.name}</span>
                  {active && (
                    <span className="px-2 py-0.5 text-[10px] font-bold rounded-full bg-[var(--ac-accent)] text-[var(--ac-accent-ink)] shrink-0">
                      Activo
                    </span>
                  )}
                </div>
                <p className="text-[11px] text-[var(--ac-ink-muted)] mt-1 leading-snug">
                  {useDark ? pal.subtitleDark : pal.subtitleLight}
                </p>
              </button>
            );
          })}
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 pt-2 border-t border-[var(--ac-border)]">
          <p className="text-xs text-[var(--ac-ink-muted)]">
            {THEME_PRESETS.length} estilos clásicos adicionales disponibles en Mi teléfono.
          </p>
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={handleRestoreFactoryTheme}
              className="ac-btn-secondary px-3 py-1.5 text-xs font-medium inline-flex items-center gap-1.5 ac-focus"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Restaurar tema de fábrica
            </button>
            <button
              type="button"
              onClick={() => onNavigate({ section: 'ia', iaSub: 'sistema' })}
              className="text-xs font-semibold text-[var(--ac-accent)] hover:underline ac-focus"
            >
              Ver todos los temas →
            </button>
          </div>
        </div>
      </section>

      {/* 6. Detalle técnico colapsable SOLO en modo Avanzado */}
      {!isBeginner && (
        <section className="ac-card-expressive overflow-hidden">
          <button
            type="button"
            onClick={() => setShowTechDetails((v) => !v)}
            className="w-full px-6 py-4 flex items-center justify-between gap-3 text-left ac-focus"
          >
            <div>
              <h2 className="font-display text-base font-semibold">Ver detalle técnico</h2>
              <p className="text-xs text-[var(--ac-ink-muted)]">
                Privilegios Shizuku/UID 2000, simulador térmico web, estado de verificación y matriz OEM.
              </p>
            </div>
            {showTechDetails ? (
              <ChevronUp className="w-5 h-5 text-[var(--ac-accent)] shrink-0" />
            ) : (
              <ChevronDown className="w-5 h-5 text-[var(--ac-accent)] shrink-0" />
            )}
          </button>

          {showTechDetails && (
            <div className="px-6 pb-6 pt-2 border-t border-[var(--ac-border)] space-y-6">
              <div className="space-y-3">
                <p className="text-sm font-semibold">Modo de privilegios (UID 2000 / sin root)</p>
                <div className="flex flex-wrap gap-2 p-1 ac-surface-muted w-fit">
                  {([
                    { id: 'shizuku', label: 'Shizuku' },
                    { id: 'axmanager', label: 'AxManager' },
                    { id: 'wss', label: 'WRITE_SECURE_SETTINGS' },
                    { id: 'none', label: 'Solo lectura' },
                  ] as { id: PrivilegeMode; label: string }[]).map((opt) => (
                    <button
                      key={opt.id}
                      type="button"
                      onClick={() => handleSetPrivilege(opt.id)}
                      className={`px-3 py-1.5 text-xs font-medium rounded-[10px] min-h-[36px] ac-focus ${
                        state.privilegeMode === opt.id
                          ? 'bg-[var(--ac-surface)] text-[var(--ac-ink)] shadow-sm'
                          : 'text-[var(--ac-ink-muted)]'
                      }`}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>
                <div className="flex flex-wrap items-center gap-3 text-xs">
                  <a
                    href="https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api"
                    target="_blank"
                    rel="noreferrer"
                    className="ac-btn-secondary px-3 py-2 inline-flex items-center gap-1.5 ac-focus"
                  >
                    Shizuku Play Store
                    <ExternalLink className="w-3.5 h-3.5" />
                  </a>
                  <button
                    type="button"
                    onClick={() => setShowAdbGuide((v) => !v)}
                    className="text-[var(--ac-accent)] hover:underline ac-focus"
                  >
                    Guía ADB inalámbrico
                  </button>
                </div>
                {showAdbGuide && (
                  <ol className="p-4 ac-surface-muted space-y-1.5 text-xs list-decimal list-inside">
                    <li>Activa Opciones de desarrollador y Depuración inalámbrica.</li>
                    <li>En Shizuku, elige Emparejar e introduce el código de 6 dígitos.</li>
                    <li>Inicia el servicio Shizuku y autoriza UID 2000 en Atlas Core.</li>
                  </ol>
                )}
              </div>

              <div className="space-y-3">
                <p className="text-sm font-semibold">Simulador térmico web (solo pruebas)</p>
                <div className="grid grid-cols-2 sm:grid-cols-5 gap-2">
                  <button
                    type="button"
                    onClick={() =>
                      setState((prev) => ({
                        ...prev,
                        heavyTasksPausedByThermal: false,
                        telemetry: { ...prev.telemetry, tempC: null, isSimulatedTemp: false },
                      }))
                    }
                    className={`py-2 px-2 text-xs rounded-[12px] border min-h-[40px] ac-focus ${
                      state.telemetry.tempC === null
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                        : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                    }`}
                  >
                    Real (N/D)
                  </button>
                  {[
                    { label: 'Normal', temp: 34 },
                    { label: 'Precaución', temp: 40 },
                    { label: 'Degradar', temp: 41.5 },
                    { label: 'Crítico', temp: 44.5 },
                  ].map((preset) => (
                    <button
                      key={preset.label}
                      type="button"
                      onClick={() =>
                        setState((prev) => ({
                          ...prev,
                          heavyTasksPausedByThermal: preset.temp >= 39,
                          telemetry: { ...prev.telemetry, tempC: preset.temp, isSimulatedTemp: true },
                        }))
                      }
                      className={`py-2 px-2 text-xs rounded-[12px] border min-h-[40px] ac-focus ${
                        state.telemetry.tempC !== null && Math.abs(state.telemetry.tempC - preset.temp) < 0.6
                          ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                          : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                      }`}
                    >
                      {preset.label} · {preset.temp}° (prueba)
                    </button>
                  ))}
                </div>
                <label className="flex items-center justify-between gap-3 cursor-pointer text-xs text-[var(--ac-ink-muted)] pt-2">
                  <span>Probar fallo de verificación P-S-E-V-J (FAILED_VERIFICATION + rollback)</span>
                  <input
                    type="checkbox"
                    checked={state.simulateVerifyFailure}
                    onChange={(e) => setState((prev) => ({ ...prev, simulateVerifyFailure: e.target.checked }))}
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>
              </div>

              <div className="space-y-2">
                <p className="text-sm font-semibold">Compatibilidad OEM honesta</p>
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2.5">
                  {OEM_COMPAT_MATRIX.map((row) => (
                    <div key={row.oem} className="p-3 rounded-[14px] bg-[var(--ac-surface-2)] space-y-1">
                      <p className="text-xs font-semibold">{row.oem}</p>
                      <p className="text-[11px] text-[var(--ac-ink-muted)] leading-snug">{row.note}</p>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          )}
        </section>
      )}

      {/* Créditos visibles John / Lilith */}
      <footer className="pt-4 border-t border-[var(--ac-border)] flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-[var(--ac-ink-muted)]">
        <p>
          Espejo web honesto: los sensores y ajustes exclusivos del teléfono solo se ejecutan en la app Android.
        </p>
        <p className="font-medium text-[var(--ac-ink)]">
          Créditos: John (Arquitecto) · Lilith (IA local) · Atlas Core v4.2.2
        </p>
      </footer>
    </div>
  );
}
