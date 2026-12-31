/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import React, { useEffect, useState } from 'react';
import { ArrowLeft, RotateCcw, X } from 'lucide-react';
import { AtlasProvider, useAtlas } from './core/AtlasContext';
import { AtlasRoute, NavSection } from './types/atlas';
import {
  canGoBack,
  createInitialNavHistory,
  goBackHistory,
  isSecondaryRoute,
  NavHistoryState,
  normalizeRoute,
  pushRouteHistory,
  serializeRouteToHash,
} from './core/navigation';
import { APP_VERSION } from './core/updateChecker';
import { deriveShizukuTruth, TRAFFIC_LIGHT_META } from './core/truthEngine';
import { InicioView } from './components/InicioView';
import { JuegosView } from './components/JuegosView';
import { HerramientasView } from './components/HerramientasView';
import { LimpiarView } from './components/LimpiarView';
import { ModulosView } from './components/ModulosView';
import { SistemaView } from './components/SistemaView';
import { DiarioView } from './components/DiarioView';
import { AuditoriaView } from './components/AuditoriaView';
import { DesarrolladorView } from './components/DesarrolladorView';
import { GlobalSearch } from './components/GlobalSearch';
import { ApexHudPreview } from './components/ApexHudPreview';
import {
  AtlasCatalogIcon,
  AtlasCleanIcon,
  AtlasGamesIcon,
  AtlasHomeIcon,
  AtlasJournalIcon,
  AtlasMark,
  AtlasSearchIcon,
  AtlasShieldIcon,
  AtlasSystemIcon,
  AtlasIconProps,
} from './components/AtlasIcons';
import { AtlasLivingBackdrop } from './components/AtlasLivingBackdrop';

/**
 * Órbita Atlas v4.4.1 — Sculpted floating dock navigation with 4 destinations:
 * Inicio / Limpiar / Juegos / Sistema + spring indicator & custom rounded SVG iconography.
 */
const PRIMARY_NAV_ITEMS: {
  id: NavSection;
  label: string;
  icon: React.ComponentType<AtlasIconProps>;
}[] = [
  { id: 'inicio', label: 'Inicio', icon: AtlasHomeIcon },
  { id: 'limpiar', label: 'Limpiar', icon: AtlasCleanIcon },
  { id: 'juegos', label: 'Juegos', icon: AtlasGamesIcon },
  { id: 'sistema', label: 'Sistema', icon: AtlasSystemIcon },
];

const SECONDARY_RAIL_ITEMS: {
  id: NavSection;
  label: string;
  icon: React.ComponentType<AtlasIconProps>;
}[] = [
  { id: 'modulos', label: 'Catálogo', icon: AtlasCatalogIcon },
  { id: 'diario', label: 'Diario', icon: AtlasJournalIcon },
];

function AtlasShell() {
  const { state, toasts, dismissToast, lastReversibleAction, rollbackEntry, dismissLastReversible } = useAtlas();
  const [navHistory, setNavHistory] = useState<NavHistoryState>(() => createInitialNavHistory());
  const [searchOpen, setSearchOpen] = useState(false);

  const currentRoute = navHistory.entries[navHistory.index] ?? { section: 'inicio' as NavSection };
  const section = currentRoute.section;
  const backAvailable = canGoBack(navHistory);
  const secondary = isSecondaryRoute(currentRoute);
  const showBackButton = secondary;

  const shizukuTruth = deriveShizukuTruth({
    installed: false,
    binderAlive: false,
    permissionGranted: false,
    isWebPreview: true,
  });
  const shizukuMeta = TRAFFIC_LIGHT_META[shizukuTruth.trafficLight];

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setSearchOpen((v) => !v);
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, []);

  useEffect(() => {
    if (typeof window === 'undefined') return;
    if (!window.history.state?.atlasRoute) {
      window.history.replaceState({ atlasRoute: currentRoute }, '', serializeRouteToHash(currentRoute));
    }
    const onPopState = (ev: PopStateEvent) => {
      const target = ev.state?.atlasRoute as AtlasRoute | undefined;
      if (!target) return;
      setNavHistory((prev) => {
        const backIdx = prev.index - 1;
        if (backIdx >= 0 && serializeRouteToHash(prev.entries[backIdx]) === serializeRouteToHash(target)) {
          return { ...prev, index: backIdx };
        }
        const fwdIdx = prev.index + 1;
        if (fwdIdx < prev.entries.length && serializeRouteToHash(prev.entries[fwdIdx]) === serializeRouteToHash(target)) {
          return { ...prev, index: fwdIdx };
        }
        return pushRouteHistory(prev, target);
      });
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, []);

  const navigate = (next: NavSection | AtlasRoute) => {
    const normalized = normalizeRoute(next);
    setNavHistory((prev) => pushRouteHistory(prev, normalized));
    if (typeof window !== 'undefined') {
      window.history.pushState({ atlasRoute: normalized }, '', serializeRouteToHash(normalized));
    }
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleBack = () => {
    if (section === 'sistema' && currentRoute.sistemaTab && currentRoute.sistemaTab !== 'indice') {
      navigate({ section: 'sistema', sistemaTab: 'indice' });
      return;
    }
    if (backAvailable && secondary) {
      setNavHistory((prev) => goBackHistory(prev));
      if (typeof window !== 'undefined') window.history.back();
    } else {
      navigate({ section: 'inicio' });
    }
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const isNavActive = (itemId: NavSection): boolean => {
    if (section === 'herramientas' || section === 'desarrollador' || section === 'auditoria') {
      return itemId === 'sistema';
    }
    return section === itemId;
  };

  const activePrimaryIndex = Math.max(
    0,
    PRIMARY_NAV_ITEMS.findIndex((item) => isNavActive(item.id)),
  );
  const showSlidingNavIndicator = PRIMARY_NAV_ITEMS.some((item) => isNavActive(item.id));

  return (
    <div className="relative min-h-screen flex bg-[var(--ac-bg)] text-[var(--ac-ink)]">
      <AtlasLivingBackdrop />

      {/* Adaptive sculpted navigation rail (desktop / large tablets) */}
      <aside className="relative z-20 hidden lg:flex lg:flex-col lg:w-64 lg:shrink-0 my-3 ml-4 rounded-[28px_14px_28px_14px] border border-[var(--ac-border-strong)] bg-[var(--ac-surface)]/92 backdrop-blur-xl sticky top-3 h-[calc(100vh-1.5rem)]">
        <div className="px-5 h-[72px] flex items-center gap-3 border-b border-[var(--ac-border)]">
          <AtlasMark variantId={state.launcherIconId} size={34} />
          <div className="min-w-0">
            <span className="font-display text-lg font-extrabold tracking-tight whitespace-nowrap block leading-tight">
              Atlas Core
            </span>
            <span className="ac-eyebrow text-[var(--ac-accent)] block leading-none mt-1">
              Órbita · v{APP_VERSION}
            </span>
          </div>
        </div>

        <nav className="flex-1 p-3 space-y-1.5 overflow-y-auto" aria-label="Navegación principal">
          {PRIMARY_NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = isNavActive(item.id);
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => navigate(item.id)}
                aria-current={active ? 'page' : undefined}
                className={`w-full flex items-center gap-3 px-4 py-3 text-sm font-medium rounded-[18px_8px_18px_8px] min-h-[48px] transition-all whitespace-nowrap ac-focus ${
                  active
                    ? 'bg-[var(--ac-accent-soft)] border border-[var(--ac-accent)]/35 text-[var(--ac-accent)] font-bold'
                    : 'border border-transparent text-[var(--ac-ink-muted)] hover:bg-[var(--ac-surface-2)] hover:text-[var(--ac-ink)]'
                }`}
              >
                <Icon className="w-[19px] h-[19px] shrink-0" active={active} />
                <span>{item.label}</span>
              </button>
            );
          })}

          <div className="pt-3 mt-3 border-t border-[var(--ac-border)] space-y-1.5">
            <p className="ac-eyebrow px-3 pb-1 text-[var(--ac-ink-muted)]">Archivo y guía</p>
            {SECONDARY_RAIL_ITEMS.map((item) => {
              const Icon = item.icon;
              const active = section === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => navigate(item.id)}
                  aria-current={active ? 'page' : undefined}
                  className={`w-full flex items-center gap-3 px-4 py-2.5 text-sm font-medium rounded-[16px_8px_16px_8px] min-h-[44px] transition-all whitespace-nowrap ac-focus ${
                    active
                      ? 'bg-[var(--ac-surface-2)] border border-[var(--ac-border-strong)] text-[var(--ac-ink)] font-semibold'
                      : 'border border-transparent text-[var(--ac-ink-muted)] hover:bg-[var(--ac-surface-2)] hover:text-[var(--ac-ink)]'
                  }`}
                >
                  <Icon className="w-[18px] h-[18px] shrink-0" active={active} />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </div>
        </nav>

        <div className="p-4 border-t border-[var(--ac-border)] text-xs text-[var(--ac-ink-muted)] leading-snug rounded-b-[28px]">
          <p className="font-semibold text-[var(--ac-ink)]">Atlas Core · John &amp; Lilith</p>
          <p className="mt-0.5 font-mono-tabular">Price627-SAS · v{APP_VERSION}</p>
        </div>
      </aside>

      {/* Main content area */}
      <div className="relative z-10 flex-1 flex flex-col min-w-0">
        {/* Clean single-row Top Bar without cluttering the Home Hero */}
        <header className="sticky top-0 z-30 px-4 sm:px-8 h-16 flex items-center justify-between gap-3 ac-glass border-x-0 border-t-0">
          <div className="flex items-center gap-2.5 min-w-0">
            {showBackButton ? (
              <button
                type="button"
                onClick={handleBack}
                className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold min-h-[44px] inline-flex items-center gap-1.5 shrink-0 ac-focus"
                aria-label="Volver"
              >
                <ArrowLeft className="w-4 h-4" />
                <span>Volver</span>
              </button>
            ) : (
              <div className="flex items-center gap-2.5 shrink-0">
                <span className="lg:hidden inline-flex items-center gap-2.5">
                  <AtlasMark variantId={state.launcherIconId} size={32} />
                  <span className="font-display text-lg font-extrabold tracking-tight whitespace-nowrap">Atlas Core</span>
                </span>
                <span className="hidden lg:inline-flex items-center gap-2 ac-eyebrow text-[var(--ac-ink-muted)] whitespace-nowrap">
                  <span className="w-1.5 h-1.5 rounded-full bg-[var(--ac-accent)]" aria-hidden="true" />
                  {section === 'inicio'
                    ? 'Centro Órbita'
                    : section === 'limpiar'
                      ? 'Limpiar y liberar'
                      : section === 'juegos'
                        ? 'Juegos'
                        : section === 'sistema'
                          ? 'Sistema'
                          : section === 'modulos'
                            ? 'Catálogo'
                            : section === 'diario'
                              ? 'Diario'
                              : section === 'auditoria'
                                ? 'Permisos y apps'
                                : section === 'desarrollador'
                                  ? 'Ajustes avanzados'
                                  : 'Herramientas'}
                </span>
              </div>
            )}
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => setSearchOpen(true)}
              aria-label="Buscar en Atlas Core"
              className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold min-h-[44px] inline-flex items-center gap-2 whitespace-nowrap ac-focus"
            >
              <AtlasSearchIcon className="w-4 h-4 shrink-0" />
              <span className="hidden sm:inline">Buscar</span>
            </button>

            <button
              type="button"
              onClick={() => navigate({ section: 'sistema', sistemaTab: 'permisos' })}
              aria-label={`Estado de permisos: ${shizukuTruth.shortBadge}. Toca para ver la guía.`}
              className="px-3.5 py-2 text-xs font-semibold min-h-[44px] rounded-[16px_8px_16px_8px] border border-[var(--ac-border-strong)] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus transition-colors"
              style={{
                backgroundColor: shizukuMeta.softBgVar,
                color: shizukuMeta.colorVar,
              }}
            >
              <AtlasShieldIcon className="w-4 h-4 shrink-0" />
              <span>{shizukuTruth.shortBadge}</span>
            </button>
          </div>
        </header>

        {/* Global visible Revertir banner right after applying any reversible change */}
        {lastReversibleAction && (
          <div className="px-4 sm:px-8 pt-3 max-w-[1280px] w-full mx-auto">
            <div
              role="status"
              className="px-4 py-2.5 rounded-[18px_8px_18px_8px] border border-[var(--ac-border-strong)] bg-[var(--ac-accent-soft)] flex flex-wrap items-center justify-between gap-2 text-xs"
            >
              <span className="text-[var(--ac-ink)]">
                Último cambio: <strong>{lastReversibleAction.label}</strong>
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => rollbackEntry(lastReversibleAction.entryId)}
                  className="ac-btn-primary px-3.5 py-2 text-xs font-bold inline-flex items-center gap-1.5 min-h-[36px] ac-focus"
                >
                  <RotateCcw className="w-3.5 h-3.5" />
                  Deshacer
                </button>
                <button
                  type="button"
                  onClick={dismissLastReversible}
                  aria-label="Ocultar aviso de reversión"
                  className="p-2 rounded-xl text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
            </div>
          </div>
        )}

        {/* Active View */}
        <main className="flex-1 px-4 sm:px-8 py-5 sm:py-7 pb-28 lg:pb-12 max-w-[1280px] w-full mx-auto min-w-0">
          {section === 'inicio' && <InicioView onNavigate={navigate} />}
          {section === 'juegos' && <JuegosView />}
          {section === 'limpiar' && (
            <LimpiarView
              activeTab={currentRoute.limpiarTab ?? 'memoria'}
              onTabChange={(limpiarTab) => navigate({ section: 'limpiar', limpiarTab })}
              onNavigate={navigate}
            />
          )}
          {section === 'herramientas' && (
            <HerramientasView
              activeCategory={currentRoute.category ?? 'pantalla'}
              onCategoryChange={(category) => navigate({ section: 'herramientas', category })}
              onNavigate={navigate}
            />
          )}
          {section === 'modulos' && <ModulosView onNavigate={navigate} initialQuery={currentRoute.searchQuery} />}
          {section === 'desarrollador' && (
            <DesarrolladorView
              onNavigate={navigate}
              initialCategory={currentRoute.devCategory}
              initialQuery={currentRoute.searchQuery}
            />
          )}
          {section === 'sistema' && (
            <SistemaView
              initialTab={currentRoute.sistemaTab}
              onTabChange={(sistemaTab) => navigate({ section: 'sistema', sistemaTab })}
              onNavigate={navigate}
            />
          )}
          {section === 'diario' && <DiarioView />}
          {section === 'auditoria' && <AuditoriaView />}
        </main>
      </div>

      {/* Sculpted floating dock bottom navigation with sliding spring active capsule */}
      <nav
        className="ac-nav-dock lg:hidden fixed bottom-3 left-4 right-4 z-40 h-[70px] px-2 grid grid-cols-4 items-center gap-1"
        style={{ paddingBottom: 'env(safe-area-inset-bottom, 0px)' }}
        aria-label="Navegación principal"
      >
        {showSlidingNavIndicator && (
          <div
            aria-hidden="true"
            className="pointer-events-none ac-nav-pill-indicator absolute top-1.5 bottom-1.5 left-2 w-[calc((100%-1rem)/4)] bg-[var(--ac-accent-soft)] border border-[var(--ac-accent)]/35"
            style={{ transform: `translateX(${activePrimaryIndex * 100}%)` }}
          />
        )}
        {PRIMARY_NAV_ITEMS.map((item) => {
          const Icon = item.icon;
          const active = isNavActive(item.id);
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => navigate(item.id)}
              aria-current={active ? 'page' : undefined}
              className={`relative z-10 flex flex-col items-center justify-center min-h-[52px] rounded-[20px_10px_20px_10px] transition-transform duration-200 ac-focus ${
                active
                  ? 'text-[var(--ac-accent)] font-bold scale-[1.03]'
                  : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
              }`}
            >
              <Icon className="w-[21px] h-[21px]" active={active} />
              <span className="text-[11px] tracking-tight leading-tight mt-0.5 whitespace-nowrap">
                {item.label}
              </span>
            </button>
          );
        })}
      </nav>

      {/* Global Search modal */}
      <GlobalSearch open={searchOpen} onClose={() => setSearchOpen(false)} onNavigate={navigate} />

      {/* Interactive Apex HUD + Tactical Crosshair Preview */}
      <ApexHudPreview />

      {/* Toast stack (positioned safely above floating nav) */}
      <div
        className="fixed bottom-24 lg:bottom-6 right-4 left-4 sm:left-auto z-50 flex flex-col gap-2 max-w-sm pointer-events-none"
        aria-live="polite"
      >
        {toasts.map((toast) => (
          <div
            key={toast.id}
            className="pointer-events-auto ac-surface px-4 py-3 shadow-lg flex items-start justify-between gap-3 text-xs leading-snug"
            style={{
              borderColor:
                toast.tone === 'ok'
                  ? 'var(--ac-ok)'
                  : toast.tone === 'warn'
                    ? 'var(--ac-warn)'
                    : toast.tone === 'danger'
                      ? 'var(--ac-danger)'
                      : 'var(--ac-border-strong)',
            }}
          >
            <span>{toast.text}</span>
            <button
              type="button"
              onClick={() => dismissToast(toast.id)}
              aria-label="Cerrar notificación"
              className="text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)] shrink-0"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        ))}
      </div>
    </div>
  );
}

export default function App() {
  return (
    <AtlasProvider>
      <AtlasShell />
    </AtlasProvider>
  );
}
