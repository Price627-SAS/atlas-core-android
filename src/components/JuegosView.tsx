import React, { useEffect, useState } from 'react';
import { Crosshair, Pause, Play, Plus, RotateCcw, Search, Trash2 } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { GameEntry, GameMode } from '../types/atlas';

export function JuegosView() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const [query, setQuery] = useState('');
  const [filterInstalled, setFilterInstalled] = useState<'all' | 'installed'>('all');
  const [selectedId, setSelectedId] = useState<string>(state.games[0]?.id ?? '');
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

  const filtered = state.games.filter((g) => {
    if (filterInstalled === 'installed' && !g.installed) return false;
    if (!query.trim()) return true;
    const q = query.toLowerCase();
    return g.name.toLowerCase().includes(q) || g.packageName.toLowerCase().includes(q) || g.region.toLowerCase().includes(q);
  });

  const selected = state.games.find((g) => g.id === selectedId) ?? filtered[0] ?? null;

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
      risk: 'Seguro',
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
      command: `cmd package compile -m speed-profile -f ${game.packageName}`,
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
      renderScale: 1.0,
      targetHz: '120',
      dndOnLaunch: true,
      artCompiled: false,
      angleExperimental: false,
      frozenBgPackages: [],
    };
    setState((prev) => ({ ...prev, games: [entry, ...prev.games] }));
    setSelectedId(entry.id);
    setNewName('');
    setNewPkg('');
    setShowAdd(false);
    pushToast(`Juego «${entry.name}» añadido al catálogo.`, 'ok');
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">Juegos</h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            GameManager nativo, escala de renderizado, Hz/LTPO, compilación ART speed-profile, HUD y mira central (solo dibujo).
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
              placeholder="Ej. Asphalt Legends"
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
              placeholder="com.gameloft.android..."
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

      {/* Search + Filter */}
      <div className="flex flex-col sm:flex-row gap-3 items-stretch sm:items-center justify-between">
        <div className="relative flex-1 max-w-md">
          <Search className="w-4 h-4 text-[var(--ac-ink-muted)] absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Buscar juego, paquete o región…"
            className="w-full pl-9 pr-3 py-2.5 text-sm rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface)] ac-focus"
          />
        </div>
        <div className="flex items-center gap-1 p-1 ac-surface-muted w-fit">
          <button
            type="button"
            onClick={() => setFilterInstalled('all')}
            className={`px-3 py-1.5 text-xs font-medium rounded-md min-h-[36px] whitespace-nowrap ac-focus ${
              filterInstalled === 'all' ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
            }`}
          >
            Todos ({state.games.length})
          </button>
          <button
            type="button"
            onClick={() => setFilterInstalled('installed')}
            className={`px-3 py-1.5 text-xs font-medium rounded-md min-h-[36px] whitespace-nowrap ac-focus ${
              filterInstalled === 'installed' ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
            }`}
          >
            Instalados ({state.games.filter((g) => g.installed).length})
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Catalog list */}
        <div className="lg:col-span-5 ac-surface overflow-hidden">
          {filtered.length === 0 ? (
            <p className="p-6 text-sm text-[var(--ac-ink-muted)]">No hay juegos que coincidan.</p>
          ) : (
            <ul className="divide-y divide-[var(--ac-border)]">
              {filtered.map((g) => {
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
                          {g.region} · {g.category} · {g.installed ? 'Instalado' : 'En catálogo'}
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

        {/* Selected game controls + HUD & Crosshair */}
        <div className="lg:col-span-7 space-y-6">
          {selected && (
            <div className="ac-surface p-6 space-y-5">
              <div className="flex items-start justify-between gap-4 border-b border-[var(--ac-border)] pb-4">
                <div className="min-w-0">
                  <h2 className="font-display text-xl font-semibold">{selected.name}</h2>
                  <p className="font-mono-tabular text-xs text-[var(--ac-ink-muted)] mt-1 break-all">
                    {selected.packageName} · {selected.region}
                  </p>
                </div>
                {selected.isCustom && (
                  <button
                    type="button"
                    onClick={() => {
                      setState((prev) => ({ ...prev, games: prev.games.filter((x) => x.id !== selected.id) }));
                      pushToast('Juego eliminado del catálogo.', 'info');
                    }}
                    className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-lg hover:bg-[var(--ac-danger-soft)] text-[var(--ac-danger)] ac-focus"
                    aria-label="Eliminar juego"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                )}
              </div>

              <div>
                <p className="text-xs text-[var(--ac-ink-muted)] mb-2">Modo GameManager (P-S-E-V-J)</p>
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

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
                <div>
                  <div className="flex justify-between text-xs mb-1.5">
                    <span className="text-[var(--ac-ink-muted)]">Escala de renderizado</span>
                    <span className="font-mono-tabular font-medium">{selected.renderScale.toFixed(2)}x</span>
                  </div>
                  <input
                    type="range"
                    min={0.6}
                    max={1}
                    step={0.05}
                    value={selected.renderScale}
                    onChange={(e) => {
                      const val = Number(e.target.value);
                      setState((prev) => ({
                        ...prev,
                        games: prev.games.map((g) => (g.id === selected.id ? { ...g, renderScale: val } : g)),
                      }));
                    }}
                    className="w-full accent-[var(--ac-accent)]"
                  />
                </div>

                <div>
                  <p className="text-xs text-[var(--ac-ink-muted)] mb-1.5">Tasa objetivo (FPS/Hz/LTPO)</p>
                  <div className="flex gap-1.5">
                    {(['60', '90', '120', 'LTPO'] as const).map((hz) => (
                      <button
                        key={hz}
                        type="button"
                        onClick={() =>
                          setState((prev) => ({
                            ...prev,
                            games: prev.games.map((g) => (g.id === selected.id ? { ...g, targetHz: hz } : g)),
                          }))
                        }
                        className={`flex-1 py-2 text-xs font-mono-tabular rounded-[var(--ac-radius-sm)] border min-h-[38px] ac-focus ${
                          selected.targetHz === hz
                            ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] font-semibold'
                            : 'border-[var(--ac-border)]'
                        }`}
                      >
                        {hz}
                      </button>
                    ))}
                  </div>
                </div>
              </div>

              <div className="space-y-3 pt-2 border-t border-[var(--ac-border)]">
                <label className="flex items-center justify-between gap-3 cursor-pointer">
                  <span className="text-sm">No Molestar automático al abrir</span>
                  <input
                    type="checkbox"
                    checked={selected.dndOnLaunch}
                    onChange={(e) =>
                      setState((prev) => ({
                        ...prev,
                        games: prev.games.map((g) =>
                          g.id === selected.id ? { ...g, dndOnLaunch: e.target.checked } : g,
                        ),
                      }))
                    }
                    className="h-4 w-4 accent-[var(--ac-accent)]"
                  />
                </label>

                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <p className="text-sm">Compilación ART speed-profile</p>
                    <p className="text-xs text-[var(--ac-ink-muted)]">
                      {selected.artCompiled ? 'Compilado previamente' : 'Pendiente de optimizar'}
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

                <div className="flex items-center justify-between gap-3 text-xs text-[var(--ac-ink-muted)] pt-1">
                  <span>Driver GPU / ANGLE</span>
                  <span>Experimental · solo lectura si OEM no soporta</span>
                </div>
              </div>
            </div>
          )}

          {/* HUD & Mira central (solo dibujo) */}
          <div className="ac-surface p-6 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-2">
                <Crosshair className="w-4 h-4 text-[var(--ac-accent)]" />
                <h3 className="font-display text-lg font-semibold">Vista previa HUD y mira central (solo dibujo)</h3>
              </div>
              <label className="flex items-center gap-2 text-xs cursor-pointer">
                <input
                  type="checkbox"
                  checked={state.crosshair.enabled}
                  onChange={(e) =>
                    setState((prev) => ({
                      ...prev,
                      crosshair: { ...prev.crosshair, enabled: e.target.checked },
                    }))
                  }
                  className="h-4 w-4 accent-[var(--ac-accent)]"
                />
                Mostrar mira
              </label>
            </div>

            <div className="relative h-44 rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[#0E1316] overflow-hidden flex items-center justify-center">
              {/* Subtle geometric grid backdrop */}
              <div
                className="absolute inset-0 opacity-20"
                style={{
                  backgroundImage:
                    'linear-gradient(to right, rgba(255,255,255,0.18) 1px, transparent 1px), linear-gradient(to bottom, rgba(255,255,255,0.18) 1px, transparent 1px)',
                  backgroundSize: '28px 28px',
                }}
              />

              {/* HUD bar */}
              <div className="absolute top-3 left-3 right-3 flex flex-wrap items-center justify-between gap-2 text-[11px] font-mono-tabular text-white/90 bg-black/55 backdrop-blur-sm px-3 py-1.5 rounded-lg">
                <span>{state.telemetry.tempC} °C · Bat {state.telemetry.batteryPct}%</span>
                <span>RAM {state.telemetry.ramUsedGb} GB · {selected?.targetHz ?? '120'} Hz</span>
                <span>{formatTimer(hudSeconds)}</span>
              </div>

              {/* Drawn-only crosshair SVG */}
              {state.crosshair.enabled && (
                <svg
                  width={state.crosshair.size * 2}
                  height={state.crosshair.size * 2}
                  viewBox="-24 -24 48 48"
                  style={{ opacity: state.crosshair.opacity }}
                  aria-label="Mira central decorativa"
                >
                  {state.crosshair.style === 'dot' && (
                    <circle cx="0" cy="0" r="3.5" fill={state.crosshair.color} />
                  )}
                  {state.crosshair.style === 'ring' && (
                    <>
                      <circle cx="0" cy="0" r="10" fill="none" stroke={state.crosshair.color} strokeWidth="2" />
                      <circle cx="0" cy="0" r="1.8" fill={state.crosshair.color} />
                    </>
                  )}
                  {state.crosshair.style === 'cross' && (
                    <>
                      <line x1="-14" y1="0" x2="-4" y2="0" stroke={state.crosshair.color} strokeWidth="2.2" strokeLinecap="round" />
                      <line x1="4" y1="0" x2="14" y2="0" stroke={state.crosshair.color} strokeWidth="2.2" strokeLinecap="round" />
                      <line x1="0" y1="-14" x2="0" y2="-4" stroke={state.crosshair.color} strokeWidth="2.2" strokeLinecap="round" />
                      <line x1="0" y1="4" x2="0" y2="14" stroke={state.crosshair.color} strokeWidth="2.2" strokeLinecap="round" />
                    </>
                  )}
                </svg>
              )}

              <div className="absolute bottom-3 right-3 flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setHudRunning((v) => !v)}
                  className="px-3 py-1.5 text-xs bg-white/15 hover:bg-white/25 text-white rounded-md inline-flex items-center gap-1.5 min-h-[34px]"
                >
                  {hudRunning ? <Pause className="w-3.5 h-3.5" /> : <Play className="w-3.5 h-3.5" />}
                  {hudRunning ? 'Pausar' : 'Iniciar'}
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setHudRunning(false);
                    setHudSeconds(0);
                  }}
                  className="px-2.5 py-1.5 text-xs bg-white/15 hover:bg-white/25 text-white rounded-md min-h-[34px]"
                  aria-label="Reiniciar cronómetro"
                >
                  <RotateCcw className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 text-xs">
              <div>
                <span className="text-[var(--ac-ink-muted)] block mb-1.5">Estilo de mira</span>
                <div className="flex gap-1.5">
                  {([
                    { id: 'dot', label: 'Punto' },
                    { id: 'cross', label: 'Cruz' },
                    { id: 'ring', label: 'Anillo' },
                  ] as const).map((st) => (
                    <button
                      key={st.id}
                      type="button"
                      onClick={() =>
                        setState((prev) => ({
                          ...prev,
                          crosshair: { ...prev.crosshair, style: st.id, enabled: true },
                        }))
                      }
                      className={`flex-1 py-1.5 rounded border min-h-[36px] ${
                        state.crosshair.style === st.id
                          ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)]'
                          : 'border-[var(--ac-border)]'
                      }`}
                    >
                      {st.label}
                    </button>
                  ))}
                </div>
              </div>
              <div>
                <span className="text-[var(--ac-ink-muted)] block mb-1.5">Tamaño ({state.crosshair.size}px)</span>
                <input
                  type="range"
                  min={12}
                  max={32}
                  value={state.crosshair.size}
                  onChange={(e) =>
                    setState((prev) => ({
                      ...prev,
                      crosshair: { ...prev.crosshair, size: Number(e.target.value) },
                    }))
                  }
                  className="w-full accent-[var(--ac-accent)]"
                />
              </div>
              <div>
                <span className="text-[var(--ac-ink-muted)] block mb-1.5">Color</span>
                <input
                  type="color"
                  value={state.crosshair.color}
                  onChange={(e) =>
                    setState((prev) => ({
                      ...prev,
                      crosshair: { ...prev.crosshair, color: e.target.value },
                    }))
                  }
                  className="h-9 w-full rounded border border-[var(--ac-border)] bg-transparent cursor-pointer"
                />
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
