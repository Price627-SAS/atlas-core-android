import React, { useEffect, useState } from 'react';
import { AlertTriangle, ChevronDown, ChevronUp, Pause, Play, Plus, RotateCcw, Trash2, Zap } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { calculateProportionalScale, evaluateApexSessionThermal, isValidAndroidPackageName } from '../core/allowlist';
import { GameEntry, GameMode, RefreshMode, ResolutionScalePercent } from '../types/atlas';
import { AtlasGamesIcon, AtlasSearchIcon, AtlasShieldIcon } from './AtlasIcons';

export function JuegosView() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';
  const [query, setQuery] = useState('');
  const [showNotInstalled, setShowNotInstalled] = useState(
    () => state.games.filter((g) => g.installed).length === 0,
  );
  const [selectedId, setSelectedId] = useState<string>(
    state.games.find((g) => g.installed)?.id ?? state.games[0]?.id ?? '',
  );
  const [showAdd, setShowAdd] = useState(false);
  const [newName, setNewName] = useState('');
  const [newPkg, setNewPkg] = useState('');
  const [newRegion, setNewRegion] = useState('Global');
  const [newInstalledPreview, setNewInstalledPreview] = useState(true);
  const [hudRunning, setHudRunning] = useState(false);
  const [hudSeconds, setHudSeconds] = useState(0);
  const [aotCompilingPkg, setAotCompilingPkg] = useState<string | null>(null);

  useEffect(() => {
    if (!hudRunning) return;
    const t = window.setInterval(() => setHudSeconds((s) => s + 1), 1000);
    return () => window.clearInterval(t);
  }, [hudRunning]);

  const matchesQuery = (g: GameEntry) => {
    if (!query.trim()) return true;
    const q = query.toLowerCase();
    return (
      g.name.toLowerCase().includes(q) ||
      g.packageName.toLowerCase().includes(q) ||
      g.region.toLowerCase().includes(q)
    );
  };

  const installedGames = state.games.filter((g) => g.installed && matchesQuery(g));
  const notInstalledGames = state.games.filter((g) => !g.installed && matchesQuery(g));

  const selected =
    installedGames.find((g) => g.id === selectedId) ?? installedGames[0] ?? null;

  const formatTimer = (sec: number) => {
    const h = Math.floor(sec / 3600);
    const m = Math.floor((sec % 3600) / 60);
    const s = sec % 60;
    return [h, m, s].map((v) => String(v).padStart(2, '0')).join(':');
  };

  const updateGameMode = async (game: GameEntry, mode: GameMode) => {
    if (!game.installed) {
      pushToast(`${game.name} no está instalado en este equipo.`, 'warn');
      return;
    }
    await executePsevj({
      action: `GameManager ${game.name} → ${mode}`,
      moduleId: 'atlas.games',
      command: `cmd game mode ${mode} ${game.packageName}`,
      risk: 'Normal',
      requiresUid2000: true,
      beforeValue: game.mode,
      afterValue: mode,
      apply: (s) => ({
        ...s,
        games: s.games.map((g) => (g.id === game.id ? { ...g, mode } : g)),
      }),
    });
  };

  const applyGameIntervention = async (game: GameEntry, fps: number, downscale: number) => {
    if (!game.installed) {
      pushToast(`${game.name} no está instalado.`, 'warn');
      return;
    }
    await executePsevj({
      action: `Game Intervention ${game.name}: ${fps} FPS · ${downscale}x`,
      moduleId: 'atlas.games',
      command: `cmd game set --mode 2 --fps ${fps} --downscale ${downscale} ${game.packageName}`,
      risk: 'Normal',
      requiresUid2000: true,
      diagnosticDetail: 'En el APK nativo EffectVerifier valida `dumpsys game` antes de confirmar el ajuste.',
      beforeValue: `${game.targetFps} FPS / ${game.downscaleFactor ?? 1.0}x`,
      afterValue: `${fps} FPS / ${downscale}x`,
      apply: (s) => ({
        ...s,
        games: s.games.map((g) =>
          g.id === game.id ? { ...g, mode: 'performance', targetFps: fps, downscaleFactor: downscale } : g,
        ),
      }),
    });
  };

  const inspectGfxFrametime = async (game: GameEntry) => {
    if (!game.installed) return;
    await executePsevj({
      action: `Inspeccionar frametimes gfxinfo (${game.name})`,
      moduleId: 'atlas.games',
      command: `dumpsys gfxinfo ${game.packageName} framestats`,
      risk: 'Seguro',
      requiresUid2000: true,
      reversible: false,
      apply: (s) => ({
        ...s,
        games: s.games.map((g) =>
          g.id === game.id
            ? {
                ...g,
                lastGfxReport: `Vista previa web · en el APK lee Total frames / Janky frames / P90/P95/P99 real de ${game.packageName}.`,
              }
            : g,
        ),
      }),
    });
  };

  const updateGameApexProfile = (
    game: GameEntry,
    patch: Partial<Pick<GameEntry, 'resolutionPercent' | 'targetHz' | 'autoOverlay' | 'autoFirewall' | 'useGameOverlay'>>,
  ) => {
    setState((prev) => ({
      ...prev,
      games: prev.games.map((g) => (g.id === game.id ? { ...g, ...patch } : g)),
    }));
  };

  const downscaleForPercent = (pct: ResolutionScalePercent) =>
    pct <= 75 ? '0.75' : pct <= 85 ? '0.85' : '1.0';

  const startSessionWithDnd = async (game: GameEntry) => {
    if (!game.installed) return;
    const thermalDecision = evaluateApexSessionThermal(state.telemetry.tempC);
    if (thermalDecision.action === 'FORCE_ROLLBACK') {
      pushToast(thermalDecision.reason, 'danger');
      return;
    }
    if (state.settings.lowPower) {
      pushToast('Anti-conflictos: Ahorro (low_power) está activo y puede limitar FPS en sesión.', 'warn');
    }
    const resPct: ResolutionScalePercent = game.resolutionPercent ?? 100;
    const scalePlan = calculateProportionalScale(1080, 2400, 420, resPct);
    const degraded = thermalDecision.action === 'DEGRADE_TO_BALANCED';
    const numericMode = degraded ? '1' : game.mode === 'performance' ? '2' : game.mode === 'battery' ? '3' : '1';
    const overlayOn = Boolean(game.autoOverlay || state.apexConfig.overlayEnabled);
    const firewallOn = Boolean(game.autoFirewall && state.apexConfig.firewallPackages.length > 0);
    const useNativeOverlay =
      !degraded && resPct < 100 && state.apexConfig.preferNativeGameOverlay && (game.useGameOverlay ?? true);
    const dndOn = state.apexConfig.dndPolicyInGameEnabled;
    const wifiLockOn = state.apexConfig.wifiLowLatencyEnabled;

    const command = useNativeOverlay
      ? `device_config put game_overlay ${game.packageName} mode=2,downscaleFactor=${downscaleForPercent(resPct)},fps=${game.targetFps}:mode=3,downscaleFactor=0.65,fps=60`
      : resPct < 100 && !degraded
        ? scalePlan.wmSizeCommand
        : `cmd game set --mode ${numericMode} --fps ${game.targetFps} ${game.packageName}`;

    await executePsevj({
      action: `Iniciar sesión Apex Ultra (${game.name}${degraded ? ' · degradado térmico' : ''})`,
      moduleId: 'atlas.apex_engine',
      command,
      risk: 'Normal',
      requiresUid2000: true,
      beforeValue: state.settings.wmSizeOverride ?? '1080x2400',
      afterValue: useNativeOverlay
        ? `game_overlay ${downscaleForPercent(resPct)}x @ ${game.targetFps} FPS`
        : resPct < 100 && !degraded
          ? `${scalePlan.widthPx}x${scalePlan.heightPx} @ ${scalePlan.dpi}dpi`
          : `${game.targetHz}Hz`,
      apply: (s) => ({
        ...s,
        activeGameSession: {
          active: true,
          packageName: game.packageName,
          gameName: game.name,
          prevAnimationScale: s.settings.animationScale,
          prevDndActive: s.settings.dndActive,
          prevFixedPerformance: s.settings.fixedPerformance,
          prevWmSizeOverride: s.settings.wmSizeOverride,
          prevRefreshMode: s.settings.refreshMode,
          overlayActive: overlayOn,
          firewallActive: firewallOn,
          thermalDegraded: degraded,
          usedGameOverlay: useNativeOverlay,
          wifiLockHeld: wifiLockOn,
          startedAtIso: new Date().toISOString(),
        },
        apexConfig: {
          ...s.apexConfig,
          overlayLiveVisible: overlayOn ? true : s.apexConfig.overlayLiveVisible,
          firewallActive: firewallOn ? true : s.apexConfig.firewallActive,
        },
        settings: {
          ...s.settings,
          dndActive: dndOn ? true : s.settings.dndActive,
          refreshMode: game.targetHz,
          wmSizeOverride:
            !useNativeOverlay && resPct < 100 && !degraded
              ? `${scalePlan.widthPx}x${scalePlan.heightPx}`
              : s.settings.wmSizeOverride,
          fixedPerformance: !degraded && game.mode === 'performance',
        },
      }),
    });
    setHudRunning(true);
  };

  const endSessionAutoRepair = async () => {
    const snap = state.activeGameSession;
    if (!snap) return;
    await executePsevj({
      action: `Rollback Apex Ultra post-partida (${snap.gameName})`,
      moduleId: 'atlas.apex_engine',
      command: snap.usedGameOverlay ? `device_config delete game_overlay ${snap.packageName}` : 'wm size reset',
      risk: 'Seguro',
      requiresUid2000: true,
      beforeValue: snap.usedGameOverlay ? `game_overlay (${snap.packageName})` : state.settings.wmSizeOverride ?? 'activo',
      afterValue: 'restaurado',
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
    setHudRunning(false);
    setHudSeconds(0);
  };

  const compileArt = async (game: GameEntry, mode: 'speed-profile' | 'everything' = 'speed-profile') => {
    if (!game.installed) return;
    setAotCompilingPkg(game.packageName);
    try {
      await executePsevj({
        action: `Optimizar Código AOT ${mode} (${game.name})`,
        moduleId: 'atlas.games',
        command: `cmd package compile -m ${mode} -f ${game.packageName}`,
        risk: 'Avanzado',
        requiresUid2000: true,
        reversible: false,
        diagnosticDetail:
          'En el APK ejecuta sobre AtlasShellUserService (UID 2000) con timeout extendido de 60 s para reducir micro-tirones (stuttering).',
        beforeValue: game.aotCompiledMode ?? (game.artCompiled ? 'speed-profile' : 'pendiente'),
        afterValue: mode,
        apply: (s) => ({
          ...s,
          games: s.games.map((g) =>
            g.id === game.id ? { ...g, artCompiled: true, aotCompiledMode: mode } : g,
          ),
        }),
      });
    } finally {
      window.setTimeout(() => setAotCompilingPkg((curr) => (curr === game.packageName ? null : curr)), 450);
    }
  };

  const handleAddGame = (e: React.FormEvent) => {
    e.preventDefault();
    const cleanPkg = newPkg.trim();
    if (!newName.trim() || !cleanPkg) return;
    if (!isValidAndroidPackageName(cleanPkg)) {
      pushToast('Paquete inválido: usa formato reverso tipo com.estudio.juego.', 'warn');
      return;
    }
    const entry: GameEntry = {
      id: `game_${Date.now()}`,
      name: newName.trim(),
      packageName: cleanPkg,
      region: newRegion.trim() || 'Global',
      category: 'Personalizado',
      isCustom: true,
      installed: newInstalledPreview,
      mode: 'standard',
      targetFps: 60,
      targetHz: '120',
      artCompiled: false,
    };
    setState((prev) => ({ ...prev, games: [entry, ...prev.games] }));
    if (entry.installed) {
      setSelectedId(entry.id);
      pushToast(`Juego «${entry.name}» añadido como instalado y accionable.`, 'ok');
    } else {
      setShowNotInstalled(true);
      pushToast(`«${entry.name}» añadido como «No instalado» (sin acciones falsas; en APK valida PackageManager).`, 'info');
    }
    setNewName('');
    setNewPkg('');
    setShowAdd(false);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div className="flex items-start gap-3">
          <div className="w-11 h-11 rounded-[16px_8px_16px_8px] bg-[var(--ac-area-games-soft)] text-[var(--ac-area-games)] flex items-center justify-center shrink-0 mt-0.5">
            <AtlasGamesIcon className="w-6 h-6" active />
          </div>
          <div>
            <h1 className="font-display text-2xl sm:text-3xl font-extrabold tracking-tight">Juegos</h1>
            <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
              {isBeginner
                ? 'Elige un juego para darle más fluidez, cuidar la temperatura y recuperar tus ajustes al terminar.'
                : 'GameManager (`cmd game mode` / `set`), frametimes (`dumpsys gfxinfo`), compilación ART y Auto-reparación post-partida. En el APK la detección usa PackageManager + <queries> + Shizuku `pm list packages`.'}
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => setShowAdd((v) => !v)}
          className="ac-btn-sculpted px-4 py-2.5 text-sm font-bold min-h-[44px] inline-flex items-center gap-2 whitespace-nowrap self-start sm:self-auto ac-focus"
        >
          <Plus className="w-4 h-4" />
          Agregar juego
        </button>
      </div>

      {/* Zero-Touch Master Card */}
      <section
        className={`ac-bento-sculpted p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4 ${
          state.apexConfig.zeroTouchEnabled ? 'border-[var(--ac-accent)]' : ''
        }`}
      >
        <div className="min-w-0 space-y-1">
          <div className="flex items-center gap-2">
            <Zap className="w-4 h-4 text-[var(--ac-accent)] shrink-0" />
            <h2 className="font-display text-base font-bold">
              {isBeginner ? 'Detección automática de juegos' : 'Automatización Zero-Touch (Accesibilidad)'}
            </h2>
          </div>
          <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
            {isBeginner ? (
              'Reconoce cuando abres o cierras un juego para mejorar tu partida y dejar todo como estaba al salir, sin leer mensajes ni contenido de tu pantalla.'
            ) : (
              <>
                Detecta entrada y salida de juegos vía <span className="font-mono-tabular">TYPE_WINDOW_STATE_CHANGED</span> (<span className="font-mono-tabular">canRetrieveWindowContent=false</span>) y ejecuta rollback automático al salir o reiniciar (<span className="font-mono-tabular">BootRecoveryReceiver</span>).
              </>
            )}
          </p>
          <p className="text-[11px] font-mono-tabular text-[var(--ac-ink-muted)]">
            {isBeginner
              ? `Estado: ${state.apexConfig.zeroTouchEnabled ? 'Activo en vista previa' : 'Inactivo'} · Requiere app Android para detección real`
              : `Estado: ${state.apexConfig.zeroTouchEnabled ? 'Activo en vista previa' : 'Inactivo'} · Shizuku UserService: ${state.apexConfig.userServiceBound ? 'AIDL conectado' : 'Respaldo Shell UID 2000'}`}
          </p>
        </div>
        <label className="inline-flex items-center gap-2.5 shrink-0 cursor-pointer">
          <span className="text-xs font-medium">{state.apexConfig.zeroTouchEnabled ? 'Activado' : 'Desactivado'}</span>
          <input
            type="checkbox"
            checked={state.apexConfig.zeroTouchEnabled}
            onChange={(e) => {
              const next = e.target.checked;
              setState((prev) => ({
                ...prev,
                apexConfig: {
                  ...prev.apexConfig,
                  zeroTouchEnabled: next,
                  userServiceBound: next && prev.privilegeMode === 'shizuku',
                },
              }));
              pushToast(
                next
                  ? 'Zero-Touch activado (en APK requiere habilitar Servicio de Accesibilidad Atlas Core).'
                  : 'Automatización Zero-Touch pausada.',
                next ? 'ok' : 'info',
              );
            }}
            className="h-4 w-4 accent-[var(--ac-accent)]"
          />
        </label>
      </section>

      {state.activeGameSession?.active && (
        <div className="ac-surface p-4 flex flex-wrap items-center justify-between gap-3 border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]">
          <div className="min-w-0">
            <p className="text-sm font-semibold">
              Sesión Apex activa: {state.activeGameSession.gameName}
              {state.activeGameSession.thermalDegraded ? ' · Degradado térmico' : ''}
            </p>
            <p className="text-xs text-[var(--ac-ink-muted)]">
              {isBeginner
                ? 'Tus ajustes previos quedaron guardados para restaurarse automáticamente al salir.'
                : `Snapshot guardado (escala previa ${state.activeGameSession.prevAnimationScale}x${state.activeGameSession.usedGameOverlay ? ' · Game Overlay 3D' : ''}${state.activeGameSession.wifiLockHeld ? ' · WifiLock baja latencia' : ''}${state.settings.dndActive ? ' · DND activo' : ''} · listos para rollback).`}
            </p>
          </div>
          <button
            type="button"
            onClick={endSessionAutoRepair}
            className="ac-btn-sculpted px-4 py-2 text-xs font-bold min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
          >
            <AtlasShieldIcon className="w-4 h-4" />
            Terminar sesión y restaurar Apex
          </button>
        </div>
      )}

      {state.settings.lowPower && (
        <div className="ac-surface-muted px-4 py-3 flex items-start gap-2.5 text-xs text-[var(--ac-warn)]">
          <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
          <span>
            {isBeginner
              ? 'Aviso: el ahorro de batería está encendido y puede reducir la fluidez en tus juegos.'
              : 'Anti-conflictos: el ahorro del sistema (`low_power = 1`) está activo y puede entrar en conflicto con GameManager rendimiento.'}
          </span>
        </div>
      )}

      {showAdd && (
        <form onSubmit={handleAddGame} className="ac-surface p-5 space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Nombre</label>
              <input
                type="text"
                value={newName}
                onChange={(e) => setNewName(e.target.value)}
                placeholder="Ej. Mi juego"
                className="w-full px-3 py-2.5 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                required
              />
            </div>
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Paquete Android</label>
              <input
                type="text"
                value={newPkg}
                onChange={(e) => setNewPkg(e.target.value)}
                placeholder="com.estudio.juego"
                className="w-full px-3 py-2.5 text-sm font-mono-tabular rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
                required
              />
            </div>
            <div>
              <label className="block text-xs text-[var(--ac-ink-muted)] mb-1">Variante / Región</label>
              <input
                type="text"
                value={newRegion}
                onChange={(e) => setNewRegion(e.target.value)}
                className="w-full px-3 py-2.5 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-bg)] ac-focus"
              />
            </div>
          </div>
          <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
            <label className="inline-flex items-center gap-2 text-xs text-[var(--ac-ink-muted)] cursor-pointer">
              <input
                type="checkbox"
                checked={newInstalledPreview}
                onChange={(e) => setNewInstalledPreview(e.target.checked)}
                className="h-4 w-4 accent-[var(--ac-accent)]"
              />
              {isBeginner
                ? 'Marcar como instalado en esta vista previa web (en Android se detecta solo)'
                : 'Marcar como instalado en vista previa web (en el APK se valida automáticamente con PackageManager)'}
            </label>
            <button type="submit" className="ac-btn-primary px-4 py-2 text-sm font-medium min-h-[40px] ac-focus">
              Validar y guardar
            </button>
          </div>
        </form>
      )}

      {/* Search */}
      <div className="relative max-w-md">
        <AtlasSearchIcon className="w-4 h-4 text-[var(--ac-ink-muted)] absolute left-3 top-1/2 -translate-y-1/2" />
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Buscar juego instalado, paquete o región…"
          className="w-full pl-9 pr-3 py-2.5 text-sm rounded-[14px_7px_14px_7px] border border-[var(--ac-border)] bg-[var(--ac-surface)] ac-focus"
        />
      </div>

      {/* Lista honesta: en web no podemos detectar juegos instalados */}
      <section className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        <div className="lg:col-span-5 ac-bento-sculpted overflow-hidden">
          <div className="px-4 py-3 border-b border-[var(--ac-border)] flex items-center justify-between gap-2">
            <h2 className="font-display text-sm font-semibold">
              {installedGames.length > 0
                ? `Añadidos en esta vista (${installedGames.length})`
                : 'Detección de juegos (solo en la app)'}
            </h2>
            <span className="text-xs px-2 py-0.5 rounded-full bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] font-medium shrink-0">
              {installedGames.length > 0 ? 'Referencia local' : 'No disponible en web'}
            </span>
          </div>
          {installedGames.length === 0 ? (
            <div className="p-6 space-y-3 text-sm text-[var(--ac-ink-muted)]">
              <p>
                El navegador no puede leer qué juegos tienes instalados en tu teléfono. En la app Android se detectan
                automáticamente; aquí puedes consultar el catálogo de referencia abajo.
              </p>
              <button
                type="button"
                onClick={() => setShowNotInstalled(true)}
                className="ac-btn-secondary px-4 py-2.5 text-xs font-semibold rounded-full min-h-[44px] ac-focus"
              >
                Ver catálogo de referencia ({notInstalledGames.length})
              </button>
            </div>
          ) : (
            <ul className="divide-y divide-[var(--ac-border)]">
              {installedGames.map((g) => {
                const active = selected?.id === g.id;
                return (
                  <li key={g.id}>
                    <button
                      type="button"
                      onClick={() => setSelectedId(g.id)}
                      className={`w-full p-4 text-left flex items-center justify-between gap-3 transition-colors ac-focus ${
                        active ? 'bg-[var(--ac-accent-soft)]' : 'hover:bg-[var(--ac-surface-2)]'
                      }`}
                    >
                      <div className="min-w-0">
                        <p className="font-medium text-sm truncate">{g.name}</p>
                        <p className="text-xs text-[var(--ac-ink-muted)] truncate mt-0.5">
                          {g.region} · {g.category} · {g.targetFps} FPS / {g.downscaleFactor ?? 1.0}x
                        </p>
                      </div>
                      <span className="text-xs font-mono-tabular text-[var(--ac-ink-muted)] shrink-0">
                        {g.mode === 'performance' ? 'Rendimiento' : g.mode === 'battery' ? 'Batería' : 'Estándar'}
                      </span>
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
        </div>

        <div className="lg:col-span-7 space-y-6">
          {selected && (
            <div className="ac-surface p-6 space-y-5">
              <div className="flex items-start justify-between gap-4 border-b border-[var(--ac-border)] pb-4">
                <div className="min-w-0">
                  <h2 className="font-display text-xl font-semibold">{selected.name}</h2>
                  <p className="font-mono-tabular text-xs text-[var(--ac-ink-muted)] mt-1 break-all">
                    {isBeginner
                      ? `${selected.region} · Objetivo fluido`
                      : `${selected.packageName} · ${selected.region} · Objetivo ${selected.targetFps} FPS / ${selected.targetHz} Hz · Escala ${selected.downscaleFactor ?? 1.0}x`}
                  </p>
                </div>
                {selected.isCustom && (
                  <button
                    type="button"
                    onClick={() => {
                      setState((prev) => ({ ...prev, games: prev.games.filter((x) => x.id !== selected.id) }));
                      pushToast('Juego personalizado eliminado.', 'info');
                    }}
                    className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-lg hover:bg-[var(--ac-danger-soft)] text-[var(--ac-danger)] ac-focus"
                    aria-label="Eliminar juego"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                )}
              </div>

              <div>
                <p className="text-xs text-[var(--ac-ink-muted)] mb-2">
                  {isBeginner ? 'Modo para este juego' : 'Modo GameManager oficial (cmd game mode)'}
                </p>
                <div className="grid grid-cols-3 gap-2">
                  {([
                    { id: 'standard', label: 'Estándar' },
                    { id: 'performance', label: 'Rendimiento' },
                    { id: 'battery', label: 'Batería' },
                  ] as { id: GameMode; label: string }[]).map((m) => (
                    <button
                      key={m.id}
                      type="button"
                      onClick={() => updateGameMode(selected, m.id)}
                      className={`py-2.5 text-xs font-medium rounded-[var(--ac-radius-sm)] border min-h-[44px] transition-colors ac-focus ${
                        selected.mode === m.id
                          ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                          : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                      }`}
                    >
                      {m.label}
                    </button>
                  ))}
                </div>
              </div>

              {/* Perfil Individual Apex Engine (wm size/density proporcional + Hz + HUD + VPN) */}
              {(() => {
                const resPct: ResolutionScalePercent = selected.resolutionPercent ?? 100;
                const scalePreview = calculateProportionalScale(1080, 2400, 420, resPct);
                return (
                  <div className="pt-3 border-t border-[var(--ac-border)] space-y-3">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <p className="text-xs font-semibold">{isBeginner ? 'Ajustes propios para este juego' : 'Perfil Individual Apex Ultra'}</p>
                      <span className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)]">
                        {isBeginner
                          ? resPct === 100 ? 'Calidad original' : 'Más fluidez visual'
                          : resPct === 100
                            ? 'Nativa (wm size reset · sin game_overlay)'
                            : (selected.useGameOverlay ?? true) && state.apexConfig.preferNativeGameOverlay
                              ? `Game Overlay 3D (${downscaleForPercent(resPct)}x @ ${selected.targetFps} FPS · UI intacta)`
                              : `${scalePreview.widthPx}×${scalePreview.heightPx} · ${scalePreview.dpi} dpi`}
                      </span>
                    </div>

                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      <div>
                        <p className="text-[11px] text-[var(--ac-ink-muted)] mb-1.5">
                          {isBeginner ? 'Calidad de imagen del juego' : 'Resolución proporcional / Game Overlay 3D'}
                        </p>
                        <div className="grid grid-cols-3 gap-1.5">
                          {([100, 85, 75] as ResolutionScalePercent[]).map((pct) => (
                            <button
                              key={pct}
                              type="button"
                              onClick={() => updateGameApexProfile(selected, { resolutionPercent: pct })}
                              className={`py-2 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border min-h-[38px] ac-focus ${
                                resPct === pct
                                  ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] font-semibold'
                                  : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                              }`}
                            >
                              {isBeginner
                                ? pct === 100 ? 'Original' : pct === 85 ? 'Equilibrio' : 'Ágil'
                                : pct === 100 ? '100% Nativa' : `${pct}%`}
                            </button>
                          ))}
                        </div>
                      </div>

                      <div>
                        <p className="text-[11px] text-[var(--ac-ink-muted)] mb-1.5">
                          {isBeginner ? 'Suavidad de pantalla' : 'Frecuencia objetivo (Hz)'}
                        </p>
                        <div className="grid grid-cols-3 gap-1.5">
                          {(['60', '90', '120'] as RefreshMode[]).map((hz) => (
                            <button
                              key={hz}
                              type="button"
                              onClick={() => updateGameApexProfile(selected, { targetHz: hz })}
                              className={`py-2 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border min-h-[38px] ac-focus ${
                                selected.targetHz === hz
                                  ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] font-semibold'
                                  : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                              }`}
                            >
                              {isBeginner
                                ? hz === '60' ? 'Ahorro' : hz === '90' ? 'Media' : 'Alta'
                                : `${hz} Hz`}
                            </button>
                          ))}
                        </div>
                      </div>
                    </div>

                    <div className="flex flex-wrap gap-4 text-xs">
                      <label className="inline-flex items-center gap-2 cursor-pointer">
                        <input
                          type="checkbox"
                          checked={Boolean(selected.autoOverlay)}
                          onChange={(e) => updateGameApexProfile(selected, { autoOverlay: e.target.checked })}
                          className="h-4 w-4 accent-[var(--ac-accent)]"
                        />
                        Auto-lanzar HUD flotante
                      </label>
                      <label className="inline-flex items-center gap-2 cursor-pointer">
                        <input
                          type="checkbox"
                          checked={Boolean(selected.autoFirewall)}
                          onChange={(e) => updateGameApexProfile(selected, { autoFirewall: e.target.checked })}
                          className="h-4 w-4 accent-[var(--ac-accent)]"
                        />
                        {isBeginner
                          ? 'Auto-activar cortafuegos local (IPv4 + IPv6)'
                          : 'Auto-activar Firewall VPN dual-stack (10.0.0.2/32 + fd00:4154::2/128, rutas 0.0.0.0/0 y ::/0)'}
                      </label>
                      <label className="inline-flex items-center gap-2 cursor-pointer">
                        <input
                          type="checkbox"
                          checked={selected.useGameOverlay ?? true}
                          onChange={(e) => updateGameApexProfile(selected, { useGameOverlay: e.target.checked })}
                          className="h-4 w-4 accent-[var(--ac-accent)]"
                        />
                        Overlay 3D nativo (game_overlay)
                      </label>
                    </div>
                  </div>
                );
              })()}

              {/* Game Intervention + gfxinfo + Sesión Apex */}
              <div className="pt-3 border-t border-[var(--ac-border)] space-y-3">
                <p className="text-xs text-[var(--ac-ink-muted)]">
                  {isBeginner
                    ? 'Acciones rápidas para mejorar fluidez y empezar a jugar:'
                    : 'Game Intervention (`cmd game set`), frametimes (`dumpsys gfxinfo`) y sesión Apex con rollback:'}
                </p>
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    onClick={() => applyGameIntervention(selected, 90, 0.85)}
                    className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] ac-focus"
                  >
                    {isBeginner ? 'Más fluidez' : '90 FPS · 0.85x'}
                  </button>
                  <button
                    type="button"
                    onClick={() => inspectGfxFrametime(selected)}
                    className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] ac-focus"
                  >
                    {isBeginner ? 'Revisar tirones' : 'Medir Jank (gfxinfo)'}
                  </button>
                  <button
                    type="button"
                    onClick={() => startSessionWithDnd(selected)}
                    className="ac-btn-primary px-3 py-2 text-xs font-medium min-h-[38px] ac-focus"
                  >
                    {isBeginner ? 'Empezar partida' : 'Iniciar sesión Apex'}
                  </button>
                </div>
                {selected.lastGfxReport && (
                  <p className="text-xs font-mono-tabular text-[var(--ac-accent)]">
                    {isBeginner ? 'Vista previa web: la lectura real de fluidez se realiza en la app Android.' : selected.lastGfxReport}
                  </p>
                )}
              </div>

              <div className="pt-3 border-t border-[var(--ac-border)] space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <p className="text-sm font-medium">
                      {isBeginner ? 'Preparar juego para abrir más rápido' : 'Optimización AOT bajo demanda (`cmd package compile -f`)'}
                    </p>
                    <p className="text-xs text-[var(--ac-ink-muted)]">
                      {isBeginner
                        ? selected.artCompiled ? 'Ya optimizado anteriormente.' : 'Ayuda a reducir micro-tirones en la app Android.'
                        : selected.aotCompiledMode
                          ? `Compilado previamente (${selected.aotCompiledMode})`
                          : selected.artCompiled
                            ? 'Compilado previamente con cmd package compile'
                            : 'Reduce micro-stuttering compilando dex → nativo (timeout 60 s en APK)'}
                    </p>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <button
                      type="button"
                      disabled={aotCompilingPkg !== null}
                      onClick={() => compileArt(selected, 'speed-profile')}
                      className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] whitespace-nowrap disabled:opacity-60 ac-focus"
                    >
                      Optimizar Código AOT
                    </button>
                    <button
                      type="button"
                      disabled={aotCompilingPkg !== null}
                      onClick={() => compileArt(selected, 'everything')}
                      className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] whitespace-nowrap disabled:opacity-60 ac-focus"
                    >
                      AOT Full
                    </button>
                  </div>
                </div>
                {aotCompilingPkg === selected.packageName && (
                  <div className="w-full h-1.5 rounded-full bg-[var(--ac-surface-2)] overflow-hidden">
                    <div className="h-full w-2/3 bg-[var(--ac-accent)] animate-pulse rounded-full" />
                  </div>
                )}
              </div>
            </div>
          )}

          {/* HUD real de sesión */}
          <div className="ac-surface p-6 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="font-display text-lg font-semibold">HUD real de sesión</h3>
                <p className="text-xs text-[var(--ac-ink-muted)]">
                  {isBeginner
                    ? 'Temperatura, batería, memoria y tiempo de juego sin estorbar tus controles.'
                    : 'Telemetría de temperatura, batería, RAM, Hz y cronómetro sin superposiciones invasivas.'}
                </p>
              </div>
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              <div className="ac-surface-muted p-3">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">Temperatura</p>
                <p className="font-mono-tabular text-base font-semibold mt-0.5">
                  {state.telemetry.tempC !== null
                    ? `${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (sim)' : ''}`
                    : 'N/D'}
                </p>
              </div>
              <div className="ac-surface-muted p-3">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">Batería</p>
                <p className="font-mono-tabular text-base font-semibold mt-0.5">
                  {state.telemetry.batteryPct !== null ? `${state.telemetry.batteryPct}%` : 'N/D'}
                </p>
              </div>
              <div className="ac-surface-muted p-3">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">RAM / Panel</p>
                <p className="font-mono-tabular text-base font-semibold mt-0.5">
                  {state.telemetry.ramUsedGb !== null ? `${state.telemetry.ramUsedGb} GB` : 'N/D'}
                  {!isBeginner ? ` · ${selected?.targetHz ?? state.settings.refreshMode} Hz` : ''}
                </p>
              </div>
              <div className="ac-surface-muted p-3">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">Sesión</p>
                <p className="font-mono-tabular text-base font-semibold mt-0.5">{formatTimer(hudSeconds)}</p>
              </div>
            </div>

            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => setHudRunning((v) => !v)}
                className="ac-btn-primary px-4 py-2 text-xs font-medium min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
              >
                {hudRunning ? <Pause className="w-3.5 h-3.5" /> : <Play className="w-3.5 h-3.5" />}
                {hudRunning ? 'Pausar sesión' : 'Iniciar sesión'}
              </button>
              <button
                type="button"
                onClick={() => {
                  setHudRunning(false);
                  setHudSeconds(0);
                }}
                className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] inline-flex items-center gap-1.5 ac-focus"
                aria-label="Reiniciar cronómetro"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                Reiniciar
              </button>
            </div>
          </div>
        </div>
      </section>

      {/* Catálogo no instalado (colapsado y desactivado por defecto) */}
      {notInstalledGames.length > 0 && (
        <section className="ac-surface p-5 space-y-4">
          <button
            type="button"
            onClick={() => setShowNotInstalled((v) => !v)}
            className="w-full flex items-center justify-between gap-3 text-left ac-focus"
          >
            <div>
              <h2 className="font-display text-base font-semibold">
                Catálogo de referencia ({notInstalledGames.length}) — solo lectura en web
              </h2>
              <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                La vista previa web no detecta instalaciones reales. En la app Android solo se habilitan los juegos realmente instalados en tu teléfono.
              </p>
            </div>
            {showNotInstalled ? <ChevronUp className="w-4 h-4 shrink-0" /> : <ChevronDown className="w-4 h-4 shrink-0" />}
          </button>

          {showNotInstalled && (
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 pt-2 border-t border-[var(--ac-border)]">
              {notInstalledGames.map((g) => (
                <div key={g.id} className="ac-surface-muted p-4">
                  <div className="flex items-start justify-between gap-2">
                    <p className="text-sm font-medium">{g.name}</p>
                    <span className="text-xs px-2 py-0.5 rounded-full bg-[var(--ac-surface)] border border-[var(--ac-border)] text-[var(--ac-ink-muted)] shrink-0">
                      Solo en la app
                    </span>
                  </div>
                  <p className="font-mono-tabular text-xs text-[var(--ac-ink-muted)] mt-1 break-all">
                    {isBeginner ? `${g.category} · ${g.region}` : `${g.packageName} · ${g.region}`}
                  </p>
                </div>
              ))}
            </div>
          )}
        </section>
      )}
    </div>
  );
}
