import React, { useEffect, useMemo, useState } from 'react';
import { ArrowRight, Search, X } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { humanizeForBeginners } from '../core/antiJargon';
import { INTEGRATED_ANDROID_MODULES } from '../core/defaults';
import { DEVELOPER_OPTIONS_REGISTRY, DEV_OPTION_CATEGORIES } from '../core/developerOptions';
import { FUNCTION_DIRECTORY_CATEGORIES } from '../core/functionCatalog';
import { LAUNCHER_ICON_VARIANTS } from '../core/launcherIcons';
import { CATALOG_STORE_MODULES } from '../core/signedCatalogModules';
import { UNIFIED_THEME_CATALOG } from '../core/unifiedThemes';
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
  categoryLabel: string;
  keywords: string;
  target: AtlasRoute;
}

export function GlobalSearch({ open, onClose, onNavigate }: GlobalSearchProps) {
  const { state } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';
  const [query, setQuery] = useState('');
  const [selectedCategory, setSelectedCategory] = useState<string>('Todas');

  useEffect(() => {
    if (!open) {
      setQuery('');
      setSelectedCategory('Todas');
    }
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
    const totalCatalog = INTEGRATED_ANDROID_MODULES.length + state.modules.length + CATALOG_STORE_MODULES.length;
    const items: SearchHit[] = [
      // Core navigation & key sections
      {
        id: 'nav-inicio',
        title: 'Estado del teléfono, Comprobar todo y Test de rendimiento',
        meta: 'Inicio · Salud, comparación y perfiles',
        categoryLabel: 'Secciones',
        keywords: 'panel inicio cpu ram bateria perfiles comprobar todo listo rendimiento benchmark ajuste automatico',
        target: { section: 'inicio' },
      },
      {
        id: 'nav-memoria',
        title: 'Liberar memoria RAM (Suave, Fuerte y Máxima)',
        meta: 'Limpiar · Memoria RAM',
        categoryLabel: 'Limpieza',
        keywords: 'memoria ram liberar acelerar limpiar proteger banco mensajeria',
        target: { section: 'limpiar', limpiarTab: 'memoria' },
      },
      {
        id: 'nav-archivos',
        title: 'Limpiar caché, duplicados, ruta completa y papelera',
        meta: 'Limpiar · Archivos y papelera',
        categoryLabel: 'Limpieza',
        keywords: 'limpiar espacio basura caches duplicados repetidos grandes papelera carpeta saf extension origen',
        target: { section: 'limpiar', limpiarTab: 'archivos' },
      },
      {
        id: 'nav-restos',
        title: 'Restos de apps quitadas y almacenamiento',
        meta: 'Limpiar · Restos',
        categoryLabel: 'Limpieza',
        keywords: 'restos apps quitadas desinstaladas almacenamiento optimizar',
        target: { section: 'limpiar', limpiarTab: 'restos' },
      },
      {
        id: 'nav-pantalla',
        title: 'Resolución, ancho mínimo (sw dp), GPU HWUI y panel flotante',
        meta: 'Panel › Pantalla',
        categoryLabel: 'Pantalla',
        keywords: 'pantalla resolucion dpi sw dp ancho minimo gpu vulkan skiagl angle drivers panel flotante hud mira',
        target: { section: 'herramientas', category: 'pantalla' },
      },
      {
        id: 'nav-rendimiento',
        title: 'Rendimiento, guardas térmicas y fluidez',
        meta: 'Panel › Rendimiento',
        categoryLabel: 'Rendimiento',
        keywords: 'rendimiento fluidez calor guardas termicas ahorro potencia animaciones',
        target: { section: 'herramientas', category: 'rendimiento' },
      },
      {
        id: 'nav-banco',
        title: 'Modo Banco temporal y bloqueo de apps',
        meta: 'Panel › Apps y permisos',
        categoryLabel: 'Permisos',
        keywords: 'modo banco seguridad cortafuegos pausar apps filtro internet',
        target: { section: 'herramientas', category: 'apps' },
      },
      {
        id: 'nav-avanzado',
        title: 'DNS privado, fstrim y opciones avanzadas',
        meta: 'Panel › Avanzado',
        categoryLabel: 'Secciones',
        keywords: 'avanzado dns privado cloudflare quad9 mullvad fstrim freezer',
        target: { section: 'herramientas', category: 'avanzado' },
      },
      {
        id: 'nav-permisos-apps',
        title: 'Permisos por app, congeladas ahora y descongelar apps',
        meta: 'Permisos por app',
        categoryLabel: 'Permisos',
        keywords: 'permisos por app inicio automatico congelar descongelar accesibilidad fondo',
        target: { section: 'auditoria' },
      },
      {
        id: 'nav-diario',
        title: 'Diario de cambios y botón Revertir',
        meta: 'Diario',
        categoryLabel: 'Permisos',
        keywords: 'diario historial deshacer revertir cambios copias',
        target: { section: 'diario' },
      },
      {
        id: 'nav-complementos',
        title: `Catálogo único de módulos (${totalCatalog})`,
        meta: 'Catálogo',
        categoryLabel: 'Catálogo',
        keywords: 'complementos modulos listas protegidas catalogo integrados firmados',
        target: { section: 'modulos' },
      },
      {
        id: 'nav-apariencia',
        title: 'Apariencia y temas, escala de interfaz e icono',
        meta: 'Ajustes › Apariencia y temas',
        categoryLabel: 'Apariencia',
        keywords: 'apariencia temas material you clasico plano monocromatico adaptativo amoled oled alto contraste escala icono logo',
        target: { section: 'sistema', sistemaTab: 'temas' },
      },
      {
        id: 'nav-permisos-sistema',
        title: 'Permisos del sistema, Batería sin restricciones y Shizuku/Dhizuku',
        meta: 'Ajustes › Permisos',
        categoryLabel: 'Permisos',
        keywords: 'permisos bateria sin restricciones shizuku dhizuku adb write_secure_settings',
        target: { section: 'sistema', sistemaTab: 'permisos' },
      },
      {
        id: 'nav-respaldo',
        title: 'Copia de seguridad cifrada y modo seguro',
        meta: 'Ajustes › Respaldo',
        categoryLabel: 'Secciones',
        keywords: 'respaldo copia backup exportar restaurar modo seguro',
        target: { section: 'sistema', sistemaTab: 'respaldo' },
      },
      {
        id: 'nav-idioma',
        title: 'Idiomas y glosario local',
        meta: 'Ajustes › Idiomas',
        categoryLabel: 'Secciones',
        keywords: 'idioma lenguaje traductor espanol ingles',
        target: { section: 'sistema', sistemaTab: 'idioma' },
      },
    ];

    // 8 organized directory categories
    FUNCTION_DIRECTORY_CATEGORIES.forEach((cat) =>
      items.push({
        id: `dir_${cat.id}`,
        title: `Categoría: ${cat.title}`,
        meta: cat.subtitle,
        categoryLabel: 'Categorías',
        keywords: `${cat.title} ${cat.subtitle} categoria`,
        target: cat.route,
      }),
    );

    // Unified themes (13)
    UNIFIED_THEME_CATALOG.forEach((theme) =>
      items.push({
        id: `theme_${theme.id}`,
        title: `Tema: ${theme.name}`,
        meta: `Apariencia · ${theme.categoryLabel}`,
        categoryLabel: 'Apariencia',
        keywords: `tema ${theme.name} ${theme.categoryLabel} ${theme.subtitle} ${theme.isDark ? 'oscuro dark' : 'claro light'}`,
        target: { section: 'sistema', sistemaTab: 'temas' },
      }),
    );

    // Launcher icon variants (6)
    LAUNCHER_ICON_VARIANTS.forEach((icon) =>
      items.push({
        id: `icon_${icon.id}`,
        title: `Icono: ${icon.label}`,
        meta: `Apariencia · ${icon.subtitle}`,
        categoryLabel: 'Apariencia',
        keywords: `icono logo lanzador ${icon.label} ${icon.subtitle}`,
        target: { section: 'sistema', sistemaTab: 'temas' },
      }),
    );

    // Integrated Android modules (10)
    INTEGRATED_ANDROID_MODULES.forEach((m) =>
      items.push({
        id: `int_${m.id}`,
        title: m.title,
        meta: `Catálogo · Integrado (${m.category})`,
        categoryLabel: 'Catálogo',
        keywords: `${m.title} ${m.plainSummary} ${m.category} ${m.requirement}`,
        target: { section: 'modulos', searchQuery: m.title },
      }),
    );

    // Signed store modules (48)
    CATALOG_STORE_MODULES.forEach((m) =>
      items.push({
        id: `store_${m.id}`,
        title: m.title,
        meta: `Catálogo · ${m.category}`,
        categoryLabel: 'Catálogo',
        keywords: `${m.title} ${m.beginnerSummary} ${m.category} ${m.tags.join(' ')}`,
        target: { section: 'modulos', searchQuery: m.title },
      }),
    );

    // Declarative core modules (10)
    state.modules.forEach((m) =>
      items.push({
        id: `m_${m.id}`,
        title: m.title,
        meta: `Catálogo · ${m.category}`,
        categoryLabel: 'Catálogo',
        keywords: `${m.title} ${m.id} ${m.category}`,
        target: { section: 'modulos', searchQuery: m.title },
      }),
    );

    // Developer option categories (9) + every individual option
    DEV_OPTION_CATEGORIES.forEach((cat) =>
      items.push({
        id: `devcat_${cat}`,
        title: `Área desarrollador: ${cat}`,
        meta: 'Opciones de desarrollador',
        categoryLabel: 'Desarrollador',
        keywords: `desarrollador ${cat} area categoria`,
        target: { section: 'desarrollador', devCategory: cat },
      }),
    );
    DEVELOPER_OPTIONS_REGISTRY.forEach((opt) =>
      items.push({
        id: `dev_${opt.id}`,
        title: opt.title,
        meta: `Desarrollador · ${opt.category}`,
        categoryLabel: 'Desarrollador',
        keywords: `${opt.title} ${opt.plainDescription} ${opt.category} ${opt.readCommand ?? ''} ${opt.risk}`,
        target: { section: 'desarrollador', devCategory: opt.category, searchQuery: opt.title },
      }),
    );

    // Profiles (12)
    state.profiles.forEach((p) =>
      items.push({
        id: `p_${p.id}`,
        title: `Perfil: ${p.name}`,
        meta: 'Inicio · Perfiles',
        categoryLabel: 'Perfiles',
        keywords: `perfil ${p.name} ${p.description}`,
        target: { section: 'inicio' },
      }),
    );

    // Games
    state.games.forEach((g) =>
      items.push({
        id: `g_${g.id}`,
        title: `Juego: ${g.name}`,
        meta: `Juegos · ${g.installed ? 'Instalado' : 'En lista'}`,
        categoryLabel: 'Juegos',
        keywords: `juego ${g.name} ${g.category} ${g.region}`,
        target: { section: 'juegos' },
      }),
    );

    return items.map((h) => ({
      ...h,
      title: isBeginner ? humanizeForBeginners(h.title, true) : h.title,
      meta: isBeginner ? humanizeForBeginners(h.meta, true) : h.meta,
    }));
  }, [state.modules, state.games, state.profiles, isBeginner]);

  const categories = useMemo(() => {
    const uniq = Array.from(new Set(index.map((h) => h.categoryLabel)));
    return ['Todas', ...uniq];
  }, [index]);

  const results = useMemo(() => {
    const q = query.trim().toLowerCase();
    return index.filter((h) => {
      if (selectedCategory !== 'Todas' && h.categoryLabel !== selectedCategory) return false;
      if (!q) return true;
      return (
        h.title.toLowerCase().includes(q) ||
        h.meta.toLowerCase().includes(q) ||
        h.categoryLabel.toLowerCase().includes(q) ||
        h.keywords.toLowerCase().includes(q)
      );
    });
  }, [index, query, selectedCategory]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-start justify-center pt-12 sm:pt-20 p-4 bg-black/50 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-label="Buscador global completo"
      onClick={onClose}
    >
      <div
        className="ac-surface w-full max-w-2xl shadow-2xl overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center gap-3 px-4 py-3.5 border-b border-[var(--ac-border)]">
          <Search className="w-4 h-4 text-[var(--ac-ink-muted)] shrink-0" />
          <input
            autoFocus
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Busca funciones, módulos, temas, iconos, desarrollador o juegos…"
            className="flex-1 bg-transparent text-sm outline-none"
          />
          <span className="text-[11px] font-mono-tabular px-2 py-0.5 rounded-md bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] shrink-0">
            {results.length}/{index.length}
          </span>
          <button
            type="button"
            onClick={onClose}
            aria-label="Cerrar búsqueda"
            className="p-1.5 rounded-md hover:bg-[var(--ac-surface-2)] ac-focus"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="px-4 py-2 border-b border-[var(--ac-border)] flex gap-1.5 overflow-x-auto">
          {categories.map((cat) => {
            const active = selectedCategory === cat;
            return (
              <button
                key={cat}
                type="button"
                onClick={() => setSelectedCategory(cat)}
                className={`px-2.5 py-1 text-[11px] font-medium rounded-lg whitespace-nowrap transition-colors ac-focus ${
                  active
                    ? 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)]'
                    : 'bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                }`}
              >
                {cat}
              </button>
            );
          })}
        </div>

        <ul className="max-h-[60vh] overflow-y-auto divide-y divide-[var(--ac-border)]">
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
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-2">
                      <p className="text-sm font-medium truncate">{hit.title}</p>
                      <span className="text-[10px] font-medium px-1.5 py-0.5 rounded bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)] border border-[var(--ac-border)] shrink-0">
                        {hit.categoryLabel}
                      </span>
                    </div>
                    <p className="text-xs text-[var(--ac-ink-muted)] truncate mt-0.5">{hit.meta}</p>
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
