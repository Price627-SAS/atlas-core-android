/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import React, { useEffect, useState } from 'react';
import {
  ArrowLeft,
  Blocks,
  BookLock,
  Gamepad2,
  Home,
  RotateCcw,
  Search,
  Settings,
  ShieldCheck,
  Trash2,
  X,
} from 'lucide-react';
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
import { resolveLauncherIcon } from './core/launcherIcons';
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

/**
 * Atlas Vivo v4.4.0 — Floating pill bottom navigation with 4 destinations:
 * Inicio / Limpiar / Juegos / Sistema. Catálogo & Diario accessible from Home, Search, and rail.
 */
const PRIMARY_NAV_ITEMS: { id: NavSection; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
  { id: 'inicio', label: 'Inicio', icon: Home },
  { id: 'limpiar', label: 'Limpiar', icon: Trash2 },
  { id: 'juegos', label: 'Juegos', icon: Gamepad2 },
  { id: 'sistema', label: 'Sistema', icon: Settings },
];

const SECONDARY_RAIL_ITEMS: { id: NavSection; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
  { id: 'modulos', label: 'Catálogo', icon: Blocks },
  { id: 'diario', label: 'Diario', icon: BookLock },
];

function AtlasMark({ variantId }: { variantId?: string }) {
  const icon = resolveLauncherIcon(variantId);
  return (
    <svg width="28" height="28" viewBox="0 0 64 64" fill="none" aria-hidden="true" className="shrink-0">
      <rect width="64" height="64" rx="18" fill={icon.bgHex} />
      <circle cx="32" cy="32" r="21.5" stroke={icon.accentHex} strokeWidth="2.8" strokeOpacity="0.72" />
      <path d="M32 14.5L48 46H39.8L32 29.2L24.2 46H16L32 14.5Z" fill={icon.fgHex} />
      <circle cx="32" cy="44" r="3.6" fill={icon.accentHex} />
    </svg>
  );
}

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

  return (
    <div className="min-h-screen flex bg-[var(--ac-bg)] text-[var(--ac-ink)]">
      {/* Adaptive left navigation rail (desktop / large tablets) */}
      <aside className="hidden lg:flex lg:flex-col lg:w-64 lg:shrink-0 my-3 ml-4 rounded-[28px] border border-[var(--ac-border)] bg-[var(--ac-surface)]/95 backdrop-blur-xl sticky top-3 h-[calc(100vh-1.5rem)] z-20">
        <div className="px-5 h-16 flex items-center gap-3 border-b border-[var(--ac-border)]">
          <AtlasMark variantId={state.launcherIconId} />
          <div className="min-w-0">
            <span className="font-display text-lg font-bold tracking-tight whitespace-nowrap block leading-tight">
              Atlas Core
            </span>
            <span className="text-xs text-[var(--ac-ink-muted)] font-mono-tabular block leading-none mt-0.5">
              v{APP_VERSION}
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
                className={`w-full flex items-center gap-3 px-4 py-3 text-sm font-medium rounded-full min-h-[48px] transition-all whitespace-nowrap ac-focus ${
                  active
                    ? 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] font-semibold'
                    : 'text-[var(--ac-ink-muted)] hover:bg-[var(--ac-surface-2)] hover:text-[var(--ac-ink)]'
                }`}
              >
                <Icon className="w-[18px] h-[18px] shrink-0" />
                <span>{item.label}</span>
              </button>
            );
          })}

          <div className="pt-3 mt-3 border-t border-[var(--ac-border)] space-y-1">
            {SECONDARY_RAIL_ITEMS.map((item) => {
              const Icon = item.icon;
              const active = section === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => navigate(item.id)}
                  aria-current={active ? 'page' : undefined}
                  className={`w-full flex items-center gap-3 px-4 py-2.5 text-sm font-medium rounded-full min-h-[44px] transition-all whitespace-nowrap ac-focus ${
                    active
                      ? 'bg-[var(--ac-surface-2)] text-[var(--ac-ink)] font-semibold'
                      : 'text-[var(--ac-ink-muted)] hover:bg-[var(--ac-surface-2)] hover:text-[var(--ac-ink)]'
                  }`}
                >
                  <Icon className="w-4 h-4 shrink-0" />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </div>
        </nav>

        <div className="p-4 border-t border-[var(--ac-border)] text-xs text-[var(--ac-ink-muted)] leading-snug rounded-b-[28px]">
          <p className="font-medium text-[var(--ac-ink)]">Atlas Core · John &amp; Lilith</p>
          <p className="mt-0.5 font-mono-tabular">Price627-SAS · v{APP_VERSION}</p>
        </div>
      </aside>

      {/* Main content area */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Minimal single-row Top Bar: logo (or Back on secondary routes) + global search + honest permission status */}
        <header className="sticky top-0 z-30 px-4 sm:px-8 h-16 flex items-center justify-between gap-3 ac-glass border-x-0 border-t-0">
          <div className="flex items-center gap-2.5 min-w-0">
            {showBackButton ? (
              <button
                type="button"
                onClick={handleBack}
                className="ac-btn-secondary px-3 py-2 text-xs font-semibold min-h-[44px] inline-flex items-center gap-1.5 rounded-full shrink-0 ac-focus"
                aria-label="Volver"
              >
                <ArrowLeft className="w-4 h-4" />
                <span>Volver</span>
              </button>
            ) : (
              <div className="flex items-center gap-2.5 shrink-0">
                <span className="lg:hidden inline-flex items-center gap-2.5">
                  <AtlasMark variantId={state.launcherIconId} />
                  <span className="font-display text-lg font-bold tracking-tight whitespace-nowrap">Atlas Core</span>
                </span>
                <span className="hidden lg:inline font-display text-sm font-semibold text-[var(--ac-ink-muted)] whitespace-nowrap">
                  {section === 'inicio'
                    ? 'Inicio'
                    : section === 'limpiar'
                      ? 'Limpiar'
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
              className="ac-btn-secondary px-3.5 py-2 text-xs font-medium min-h-[44px] rounded-full inline-flex items-center gap-2 whitespace-nowrap ac-focus"
            >
              <Search className="w-4 h-4 shrink-0" />
              <span className="hidden sm:inline">Buscar</span>
            </button>

            <button
              type="button"
              onClick={() => navigate({ section: 'sistema', sistemaTab: 'permisos' })}
              aria-label={`Estado de permisos: ${shizukuTruth.shortBadge}. Toca para ver la guía.`}
              className="px-3.5 py-2 text-xs font-semibold min-h-[44px] rounded-full border border-[var(--ac-border)] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus transition-colors"
              style={{
                backgroundColor: shizukuMeta.softBgVar,
                color: shizukuMeta.colorVar,
              }}
            >
              <ShieldCheck className="w-4 h-4 shrink-0" />
              <span>{shizukuTruth.shortBadge}</span>
            </button>
          </div>
        </header>

        {/* Global visible Revertir banner right after applying any reversible change */}
        {lastReversibleAction && (
          <div className="px-4 sm:px-8 pt-3 max-w-[1280px] w-full mx-auto">
            <div
              role="status"
              className="px-4 py-2.5 rounded-2xl border border-[var(--ac-border-strong)] bg-[var(--ac-accent-soft)] flex flex-wrap items-center justify-between gap-2 text-xs"
            >
              <span className="text-[var(--ac-ink)]">
                Último cambio: <strong>{lastReversibleAction.label}</strong>
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => rollbackEntry(lastReversibleAction.entryId)}
                  className="ac-btn-primary px-3.5 py-2 text-xs font-bold rounded-full inline-flex items-center gap-1.5 min-h-[36px] ac-focus"
                >
                  <RotateCcw className="w-3.5 h-3.5" />
                  Deshacer
                </button>
                <button
                  type="button"
                  onClick={dismissLastReversible}
                  aria-label="Ocultar aviso de reversión"
                  className="p-2 rounded-full text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]"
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

      {/* Floating pill bottom navigation (4 destinations: Inicio / Limpiar / Juegos / Sistema) */}
      <nav
        className="lg:hidden fixed bottom-3 left-4 right-4 z-40 rounded-full border border-[var(--ac-border-strong)] bg-[var(--ac-surface)]/95 backdrop-blur-xl shadow-xl h-[68px] px-2 grid grid-cols-4 items-center gap-1"
        style={{ paddingBottom: 'env(safe-area-inset-bottom, 0px)' }}
        aria-label="Navegación principal"
      >
        {PRIMARY_NAV_ITEMS.map((item) => {
          const Icon = item.icon;
          const active = isNavActive(item.id);
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => navigate(item.id)}
              aria-current={active ? 'page' : undefined}
              className={`flex flex-col items-center justify-center min-h-[50px] rounded-full transition-all ac-focus ${
                active
                  ? 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] font-semibold'
                  : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
              }`}
            >
              <Icon className="w-5 h-5" />
              <span className="text-xs leading-tight mt-0.5 whitespace-nowrap">{item.label}</span>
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
