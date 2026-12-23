import React, { useEffect, useState } from 'react';
import { ChevronDown, ChevronUp, Pause, Play, Plus, RotateCcw, Search, Trash2 } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { GameEntry, GameMode } from '../types/atlas';

export function JuegosView() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const [query, setQuery] = useState('');
  const [showNotInstalled, setShowNotInstalled] = useState(false);
  const [selectedId, setSelectedId] = useState<string>(
    state.games.find((g) => g.installed)?.id ?? state.games[0]?.id ?? '',
  );
  const [showAdd, setShowAdd] = useState(false);
  const [newName, setNewName] = useState('');
  const [newPkg, setNewPkg] = useState('');
  const [newRegion, setNewRegion] = useState('Global');
  const [hudRunning, setHudRunning] = useState(false);
  const [hudSeconds, setHudSeconds] = useState(0);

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

  const compileArt = async (game: GameEntry) => {
    await executePsevj({
      action: `Compilar ART speed-profile (${game.name})`,
      moduleId: 'atlas.games',
      command: `cmd package compile -m speed-profile ${game.packageName}`,
      risk: 'Avanzado',
      requiresUid2000: true,
      reversible: false,
      beforeValue: game.artCompiled,
      afterValue: true,
      apply: (s) => ({
        ...s,
        games: s.games.map((g) => (g.id === game.id ? { ...g, artCompiled: true } : g)),
      }),
    });
  };

  const handleAddGame = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newName.trim() || !newPkg.trim()) return;
    const entry: GameEntry = {
      id: `game_${Date.now()}`,
      name: newName.trim(),
      packageName: newPkg.trim(),
      region: newRegion.trim() || 'Global',
      category: 'Personalizado',
      isCustom: true,
      installed: true,
      mode: 'standard',
      targetFps: 60,
      targetHz: '120',
      artCompiled: false,
    };
    setState((prev) => ({ ...prev, games: [entry, ...prev.games] }));
    setSelectedId(entry.id);
    setNewName('');
    setNewPkg('');
    setShowAdd(false);
    pushToast(`Juego «${entry.name}» añadido como instalado.`, 'ok');
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">Juegos</h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            GameManager nativo (`cmd game mode`), compilación ART (`speed-profile`) y HUD real de sesión. Vista previa web: en el APK consulta PackageManager real.
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowAdd((v) => !v)}
          className="ac-btn-primary px-4 py-2.5 text-sm font-medium min-h-[44px] inline-flex items-center gap-2 whitespace-nowrap self-start sm:self-auto ac-focus"
        >
          <Plus className="w-4 h-4" />
          Agregar juego
        </button>
      </div>

      {showAdd && (
        <form onSubmit={handleAddGame} className="ac-surface p-5 grid grid-cols-1 sm:grid-cols-4 gap-3 items-end">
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
          <button type="submit" className="ac-btn-primary px-4 py-2.5 text-sm font-medium min-h-[42px] ac-focus">
            Guardar juego
          </button>
        </form>
      )}

      {/* Search */}
      <div className="relative max-w-md">
        <Search className="w-4 h-4 text-[var(--ac-ink-muted)] absolute left-3 top-1/2 -translate-y-1/2" />
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Buscar juego instalado, paquete o región…"
          className="w-full pl-9 pr-3 py-2.5 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface)] ac-focus"
        />
      </div>

      {/* Instalados en este equipo (accionables) */}
      <section className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        <div className="lg:col-span-5 ac-surface overflow-hidden">
          <div className="px-4 py-3 border-b border-[var(--ac-border)] flex items-center justify-between">
            <h2 className="font-display text-sm font-semibold">
              Instalados en este equipo ({installedGames.length})
            </h2>
            <span className="text-[11px] text-[var(--ac-ok)] font-medium">Accionables</span>
          </div>
          {installedGames.length === 0 ? (
            <p className="p-6 text-sm text-[var(--ac-ink-muted)]">No hay juegos instalados que coincidan.</p>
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
                          {g.region} · {g.category} · {g.targetFps} FPS / {g.targetHz} Hz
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
                    {selected.packageName} · {selected.region} · Objetivo {selected.targetFps} FPS / {selected.targetHz} Hz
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
                <p className="text-xs text-[var(--ac-ink-muted)] mb-2">Modo GameManager oficial (cmd game mode)</p>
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

              <div className="flex flex-wrap items-center justify-between gap-3 pt-3 border-t border-[var(--ac-border)]">
                <div>
                  <p className="text-sm font-medium">Compilación ART speed-profile</p>
                  <p className="text-xs text-[var(--ac-ink-muted)]">
                    {selected.artCompiled ? 'Compilado previamente con cmd package compile' : 'Pendiente de compilar'}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => compileArt(selected)}
                  className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[40px] whitespace-nowrap ac-focus"
                >
                  Ejecutar speed-profile
                </button>
              </div>
            </div>
          )}

          {/* HUD real de sesión */}
          <div className="ac-surface p-6 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="font-display text-lg font-semibold">HUD real de sesión</h3>
                <p className="text-xs text-[var(--ac-ink-muted)]">
                  Telemetría de temperatura, batería, RAM, Hz y cronómetro sin superposiciones invasivas.
                </p>
              </div>
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              <div className="ac-surface-muted p-3">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">Temperatura</p>
                <p className="font-mono-tabular text-base font-semibold mt-0.5">{state.telemetry.tempC} °C</p>
              </div>
              <div className="ac-surface-muted p-3">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">Batería</p>
                <p className="font-mono-tabular text-base font-semibold mt-0.5">{state.telemetry.batteryPct}%</p>
              </div>
              <div className="ac-surface-muted p-3">
                <p className="text-[11px] text-[var(--ac-ink-muted)]">RAM / Panel</p>
                <p className="font-mono-tabular text-base font-semibold mt-0.5">
                  {state.telemetry.ramUsedGb} GB · {selected?.targetHz ?? state.settings.refreshMode} Hz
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
                Ver catálogo no instalado ({notInstalledGames.length}) — desactivado
              </h2>
              <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
                Igual que en el APK nativo, los juegos no detectados como instalados permanecen deshabilitados sin acciones falsas.
              </p>
            </div>
            {showNotInstalled ? <ChevronUp className="w-4 h-4 shrink-0" /> : <ChevronDown className="w-4 h-4 shrink-0" />}
          </button>

          {showNotInstalled && (
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 pt-2 border-t border-[var(--ac-border)]">
              {notInstalledGames.map((g) => (
                <div key={g.id} className="ac-surface-muted p-4 opacity-70">
                  <div className="flex items-start justify-between gap-2">
                    <p className="text-sm font-medium">{g.name}</p>
                    <span className="text-[11px] font-mono-tabular text-[var(--ac-ink-muted)]">No instalado</span>
                  </div>
                  <p className="font-mono-tabular text-[11px] text-[var(--ac-ink-muted)] mt-1 break-all">
                    {g.packageName} · {g.region}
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
