import React, { useEffect, useMemo, useState } from 'react';
import { ArrowRight, Search, X } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { humanizeForBeginners } from '../core/antiJargon';
import { AtlasRoute, NavSection } from '../types/atlas';

interface GlobalSearchProps {
  open: boolean;
  onClose: () => void;
  onNavigate: (target: NavSection | AtlasRoute) => void;
}

interface SearchHit {
  id: string;
  title: string;
  meta: string;
  keywords: string;
  target: AtlasRoute;
}

export function GlobalSearch({ open, onClose, onNavigate }: GlobalSearchProps) {
  const { state } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';
  const [query, setQuery] = useState('');

  useEffect(() => {
    if (!open) setQuery('');
  }, [open]);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  const index = useMemo<SearchHit[]>(() => {
    const items: SearchHit[] = [
      {
        id: 'nav-inicio',
        title: 'Estado del teléfono y Comprobar todo',
        meta: 'Panel · Salud y perfiles',
        keywords: 'panel inicio cpu ram bateria perfiles temas comprobar todo',
        target: { section: 'inicio' },
      },
      {
        id: 'nav-memoria',
        title: 'Liberar memoria RAM (Suave, Fuerte y Máxima)',
        meta: 'Limpiar · Memoria RAM',
        keywords: 'memoria ram liberar acelerar limpiar proteger banco mensajeria',
        target: { section: 'limpiar', limpiarTab: 'memoria' },
      },
      {
        id: 'nav-archivos',
        title: 'Limpiar caché, duplicados y archivos grandes',
        meta: 'Limpiar · Archivos y papelera',
        keywords: 'limpiar espacio basura caches duplicados repetidos grandes papelera',
        target: { section: 'limpiar', limpiarTab: 'archivos' },
      },
      {
        id: 'nav-restos',
        title: 'Restos de apps quitadas y almacenamiento',
        meta: 'Limpiar · Restos',
        keywords: 'restos apps quitadas desinstaladas almacenamiento optimizar',
        target: { section: 'limpiar', limpiarTab: 'restos' },
      },
      {
        id: 'nav-pantalla',
        title: 'Resolución, tamaño de pantalla y panel flotante para juegos',
        meta: 'Panel › Pantalla',
        keywords: 'pantalla resolucion dpi tamaño texto letra panel flotante hud mira',
        target: { section: 'herramientas', category: 'pantalla' },
      },
      {
        id: 'nav-rendimiento',
        title: 'Rendimiento, guardas térmicas y fluidez',
        meta: 'Panel › Rendimiento',
        keywords: 'rendimiento fluidez calor guardas termicas ahorro potencia',
        target: { section: 'herramientas', category: 'rendimiento' },
      },
      {
        id: 'nav-banco',
        title: 'Modo Banco temporal y bloqueo de apps',
        meta: 'Panel › Apps y permisos',
        keywords: 'modo banco seguridad cortafuegos pausar apps filtro internet',
        target: { section: 'herramientas', category: 'apps' },
      },
      {
        id: 'nav-juegos',
        title: 'Juegos, modo partida y fluidez en juegos',
        meta: 'Juegos',
        keywords: 'juegos partida fps ahorro potencia bateria',
        target: { section: 'juegos' },
      },
      {
        id: 'nav-permisos-apps',
        title: 'Permisos por app, inicio automático y congelar apps',
        meta: 'Lilith › Comprobaciones',
        keywords: 'permisos por app inicio automatico congelar accesibilidad fondo',
        target: { section: 'ia', iaSub: 'auditoria' },
      },
      {
        id: 'nav-diario',
        title: 'Diario de cambios y botón Revertir',
        meta: 'Lilith › Diario',
        keywords: 'diario historial deshacer revertir cambios copias',
        target: { section: 'ia', iaSub: 'diario' },
      },
      {
        id: 'nav-complementos',
        title: 'Complementos comprobados y listas seguras',
        meta: 'Lilith › Complementos',
        keywords: 'complementos modulos listas protegidas catalogo',
        target: { section: 'ia', iaSub: 'modulos' },
      },
      {
        id: 'nav-telefono',
        title: 'Temas Claro/Oscuro, permisos del sistema y copias',
        meta: 'Lilith › Mi teléfono',
        keywords: 'mi telefono temas claro oscuro copias respaldo shizuku dhizuku adb fabricante honor',
        target: { section: 'ia', iaSub: 'sistema' },
      },
      {
        id: 'nav-lilith',
        title: 'Hablar con Lilith IA y comandos por voz',
        meta: 'Lilith',
        keywords: 'lilith ia voz codigo 12 ayuda asistente',
        target: { section: 'ia', iaSub: 'hub' },
      },
    ];

    state.games.forEach((g) =>
      items.push({
        id: `g_${g.id}`,
        title: g.name,
        meta: `Juegos · ${g.installed ? 'Instalado' : 'En lista'}`,
        keywords: `juego ${g.name} ${g.category}`,
        target: { section: 'juegos' },
      }),
    );
    state.profiles.forEach((p) =>
      items.push({
        id: `p_${p.id}`,
        title: `Perfil ${p.name}`,
        meta: 'Panel · Perfiles',
        keywords: `perfil ${p.name} ${p.description}`,
        target: { section: 'inicio' },
      }),
    );
    if (!isBeginner) {
      state.modules.forEach((m) =>
        items.push({
          id: `m_${m.id}`,
          title: m.title,
          meta: `Lilith › Complementos · ${m.id}`,
          keywords: `${m.title} ${m.id} ${m.category}`,
          target: { section: 'ia', iaSub: 'modulos' },
        }),
      );
    }
    return items.map((h) => ({
      ...h,
      title: isBeginner ? humanizeForBeginners(h.title, true) : h.title,
      meta: isBeginner ? humanizeForBeginners(h.meta, true) : h.meta,
    }));
  }, [state.modules, state.games, state.profiles, isBeginner]);

  const results = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return index.slice(0, 8);
    return index
      .filter(
        (h) =>
          h.title.toLowerCase().includes(q) ||
          h.meta.toLowerCase().includes(q) ||
          h.keywords.toLowerCase().includes(q),
      )
      .slice(0, 12);
  }, [index, query]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-start justify-center pt-16 sm:pt-24 p-4 bg-black/50 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-label="Buscador global"
      onClick={onClose}
    >
      <div
        className="ac-surface w-full max-w-xl shadow-2xl overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center gap-3 px-4 py-3.5 border-b border-[var(--ac-border)]">
          <Search className="w-4 h-4 text-[var(--ac-ink-muted)] shrink-0" />
          <input
            autoFocus
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Buscar funciones (ej. limpiar, pantalla, banco, memoria, permisos, diario)…"
            className="flex-1 bg-transparent text-sm outline-none"
          />
          <button
            type="button"
            onClick={onClose}
            aria-label="Cerrar búsqueda"
            className="p-1.5 rounded-md hover:bg-[var(--ac-surface-2)] ac-focus"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <ul className="max-h-80 overflow-y-auto divide-y divide-[var(--ac-border)]">
          {results.length === 0 ? (
            <li className="p-6 text-sm text-center text-[var(--ac-ink-muted)]">
              Sin coincidencias para «{query}».
            </li>
          ) : (
            results.map((hit) => (
              <li key={hit.id}>
                <button
                  type="button"
                  onClick={() => {
                    onNavigate(hit.target);
                    onClose();
                  }}
                  className="w-full px-4 py-3 text-left flex items-center justify-between gap-3 hover:bg-[var(--ac-surface-2)] transition-colors ac-focus"
                >
                  <div className="min-w-0">
                    <p className="text-sm font-medium truncate">{hit.title}</p>
                    <p className="text-xs text-[var(--ac-ink-muted)] truncate">{hit.meta}</p>
                  </div>
                  <ArrowRight className="w-4 h-4 text-[var(--ac-ink-muted)] shrink-0" />
                </button>
              </li>
            ))
          )}
        </ul>
      </div>
    </div>
  );
}
