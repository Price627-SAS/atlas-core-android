/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import React, { useEffect, useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  Blocks,
  CheckCircle2,
  ChevronRight,
  Gamepad2,
  Home,
  RotateCcw,
  Search,
  Settings,
  Trash2,
  X,
} from 'lucide-react';
import { AtlasProvider, useAtlas } from './core/AtlasContext';
import { NAV_LABELS } from './core/i18n';
import { AtlasRoute, NavSection } from './types/atlas';
import {
  canGoBack,
  canGoForward,
  createInitialNavHistory,
  getRouteBreadcrumbItems,
  goBackHistory,
  goForwardHistory,
  isSecondaryRoute,
  NavHistoryState,
  normalizeRoute,
  pushRouteHistory,
  serializeRouteToHash,
} from './core/navigation';
import { resolveLauncherIcon } from './core/launcherIcons';
import { APP_VERSION } from './core/updateChecker';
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
import { DailyPhraseBar } from './components/DailyPhraseBar';

const NAV_ITEMS: { id: NavSection; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
  { id: 'inicio', label: 'Inicio', icon: Home },
  { id: 'juegos', label: 'Juegos', icon: Gamepad2 },
  { id: 'limpiar', label: 'Limpiar', icon: Trash2 },
  { id: 'modulos', label: 'Catálogo', icon: Blocks },
  { id: 'sistema', label: 'Ajustes', icon: Settings },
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
  const { state, runTodoListo, toasts, dismissToast, lastReversibleAction, rollbackEntry, dismissLastReversible } = useAtlas();
  const [navHistory, setNavHistory] = useState<NavHistoryState>(() => createInitialNavHistory());
  const [searchOpen, setSearchOpen] = useState(false);

  const currentRoute = navHistory.entries[navHistory.index] ?? { section: 'inicio' as NavSection };
  const section = currentRoute.section;
  const backAvailable = canGoBack(navHistory);
  const forwardAvailable = canGoForward(navHistory);
  const secondary = isSecondaryRoute(currentRoute);
  const breadcrumbItems = getRouteBreadcrumbItems(currentRoute);

  const labels = NAV_LABELS[state.locale];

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

  // Sync browser Back/Forward history (predictive-style navigation mirror in web preview)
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
    if (backAvailable) {
      setNavHistory((prev) => goBackHistory(prev));
      if (typeof window !== 'undefined') window.history.back();
    } else if (secondary) {
      navigate({ section: 'inicio' });
    }
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleForward = () => {
    if (!forwardAvailable) return;
    setNavHistory((prev) => goForwardHistory(prev));
    if (typeof window !== 'undefined') window.history.forward();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const isNavActive = (itemId: NavSection): boolean => {
    if (section === 'herramientas' || section === 'desarrollador') return itemId === 'inicio';
    return section === itemId;
  };

  return (
    <div className="min-h-screen flex bg-[var(--ac-bg)] text-[var(--ac-ink)]">
      {/* Navegación principal */}
      <aside className="hidden lg:flex lg:flex-col lg:w-64 lg:shrink-0 my-3 ml-4 rounded-[26px] border border-[var(--ac-border)] bg-[var(--ac-surface)]/95 backdrop-blur-xl shadow-lg sticky top-3 h-[calc(100vh-1.5rem)] z-20">
        <div className="px-5 h-16 flex items-center gap-3 border-b border-[var(--ac-border)]">
          <AtlasMark variantId={state.launcherIconId} />
          <div className="min-w-0">
            <span className="font-display text-lg font-bold tracking-tight whitespace-nowrap block leading-tight">
              Atlas Core
            </span>
            <span className="text-[10px] text-[var(--ac-ink-muted)] font-mono-tabular block leading-none mt-0.5">
              v{APP_VERSION}
            </span>
          </div>
        </div>

        <nav className="flex-1 p-3 space-y-1.5 overflow-y-auto" aria-label="Navegación principal">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = isNavActive(item.id);
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => navigate(item.id)}
                aria-current={active ? 'page' : undefined}
                className={`w-full flex items-center gap-3 px-3.5 py-2.5 text-sm font-medium rounded-full min-h-[44px] transition-all whitespace-nowrap ac-focus ${
                  active
                    ? 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] border border-[var(--ac-border-strong)] font-semibold'
                    : 'text-[var(--ac-ink-muted)] border border-transparent hover:bg-[var(--ac-surface-2)] hover:text-[var(--ac-ink)]'
                }`}
              >
                <Icon className="w-4 h-4 shrink-0" />
                <span>{labels[item.id]}</span>
              </button>
            );
          })}
        </nav>

        <div className="p-4 border-t border-[var(--ac-border)] text-xs text-[var(--ac-ink-muted)] leading-snug rounded-b-[26px]">
          <p className="font-medium text-[var(--ac-ink)]">Atlas Core · Price627-SAS</p>
          <p className="mt-0.5 font-mono-tabular text-[10px] text-[var(--ac-ink-muted)]">Price627-SAS · v{APP_VERSION}</p>
        </div>
      </aside>

      {/* Main content area */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Clean single-row Top Bar + Back / Forward / Breadcrumbs */}
        <header className="sticky top-0 z-30 px-4 sm:px-8 py-2.5 ac-glass border-x-0 border-t-0 space-y-1.5">
          <div className="h-11 flex items-center justify-between gap-3">
            <div className="flex items-center gap-2 min-w-0">
              {(secondary || backAvailable) && (
                <button
                  type="button"
                  onClick={handleBack}
                  className="ac-btn-secondary px-2.5 py-1.5 text-xs font-semibold min-h-[36px] inline-flex items-center gap-1 shrink-0 ac-focus"
                  aria-label="Volver"
                >
                  <ArrowLeft className="w-3.5 h-3.5" />
                  <span>Volver</span>
                </button>
              )}

              {forwardAvailable && (
                <button
                  type="button"
                  onClick={handleForward}
                  className="ac-btn-secondary px-2.5 py-1.5 text-xs font-semibold min-h-[36px] inline-flex items-center gap-1 shrink-0 ac-focus"
                  aria-label="Adelante"
                >
                  <span className="hidden sm:inline">Adelante</span>
                  <ArrowRight className="w-3.5 h-3.5" />
                </button>
              )}

              {!secondary && !backAvailable && (
                <div className="lg:hidden flex items-center gap-2 shrink-0">
                  <AtlasMark variantId={state.launcherIconId} />
                  <span className="font-display text-base font-bold whitespace-nowrap">Atlas Core</span>
                </div>
              )}
            </div>

            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={() => setSearchOpen(true)}
                aria-label="Buscar funciones"
                className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[38px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
              >
                <Search className="w-4 h-4 shrink-0" />
                <span className="hidden sm:inline">{state.locale === 'en' ? 'Search' : 'Buscar'}</span>
                <span className="hidden md:inline font-mono-tabular text-[10px] text-[var(--ac-ink-muted)]">Ctrl+K</span>
              </button>

              <button
                type="button"
                onClick={() => runTodoListo()}
                className="ac-btn-gradient px-3.5 py-2 text-xs font-bold min-h-[38px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
              >
                <CheckCircle2 className="w-4 h-4 shrink-0" />
                <span>{state.locale === 'en' ? 'Check all' : 'Comprobar todo'}</span>
              </button>
            </div>
          </div>

          {/* Dedicated breadcrumb row: full readable labels, horizontal scroll if narrow, never P. > C. */}
          <nav
            aria-label="Migas de pan"
            className="flex items-center gap-1.5 text-xs sm:text-[13px] text-[var(--ac-ink)] overflow-x-auto whitespace-nowrap pb-0.5 border-t border-[var(--ac-border)]/60 pt-1.5"
          >
            {breadcrumbItems.map((crumb, idx) => {
              const isLast = idx === breadcrumbItems.length - 1;
              return (
                <React.Fragment key={`${crumb.label}-${idx}`}>
                  {idx > 0 && <ChevronRight className="w-3.5 h-3.5 shrink-0 text-[var(--ac-ink-muted)]" />}
                  {isLast ? (
                    <span className="font-semibold text-[var(--ac-accent)] whitespace-nowrap shrink-0">
                      {crumb.label}
                    </span>
                  ) : (
                    <button
                      type="button"
                      onClick={() => navigate(crumb.route)}
                      className="whitespace-nowrap shrink-0 font-medium text-[var(--ac-ink)] hover:text-[var(--ac-accent)] hover:underline ac-focus rounded px-1 py-0.5"
                    >
                      {crumb.label}
                    </button>
                  )}
                </React.Fragment>
              );
            })}
          </nav>
        </header>

        {/* Global visible Revertir banner right after applying any reversible change */}
        {lastReversibleAction && (
          <div className="px-4 sm:px-8 pt-3 max-w-[1320px] w-full mx-auto">
            <div
              role="status"
              className="px-4 py-2.5 rounded-[16px] border border-[var(--ac-accent)]/60 bg-[var(--ac-accent-soft)] flex flex-wrap items-center justify-between gap-2 text-xs"
            >
              <span className="text-[var(--ac-ink)]">
                Último cambio aplicado: <strong>{lastReversibleAction.label}</strong>
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => rollbackEntry(lastReversibleAction.entryId)}
                  className="ac-btn-primary px-3 py-1.5 text-xs font-bold inline-flex items-center gap-1.5 min-h-[32px] ac-focus"
                >
                  <RotateCcw className="w-3.5 h-3.5" />
                  Revertir
                </button>
                <button
                  type="button"
                  onClick={dismissLastReversible}
                  aria-label="Ocultar aviso de reversión"
                  className="p-1.5 rounded-lg text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          </div>
        )}

        {/* Active View */}
        <main className="flex-1 px-4 sm:px-8 py-6 sm:py-8 pb-36 lg:pb-16 max-w-[1320px] w-full mx-auto min-w-0 space-y-4">
          <DailyPhraseBar
            routeKey={serializeRouteToHash(currentRoute)}
            enabled={state.dailyPhrasesEnabled ?? true}
          />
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
            />
          )}
          {section === 'diario' && <DiarioView />}
          {section === 'auditoria' && <AuditoriaView />}
        </main>
      </div>

      {/* Navegación móvil */}
      <nav
        className="lg:hidden fixed bottom-3 left-3 right-3 z-40 rounded-full border border-[var(--ac-border-strong)] bg-[var(--ac-surface)]/95 backdrop-blur-xl shadow-2xl h-16 px-2 grid grid-cols-5 items-center gap-1"
        aria-label="Navegación principal"
      >
        {NAV_ITEMS.map((item) => {
          const Icon = item.icon;
          const active = isNavActive(item.id);
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => navigate(item.id)}
              aria-current={active ? 'page' : undefined}
              className={`flex flex-col items-center justify-center h-12 rounded-full transition-all ac-focus ${
                active ? 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] border border-[var(--ac-border-strong)]' : 'text-[var(--ac-ink-muted)] border border-transparent'
              }`}
            >
              <Icon className="w-4 h-4" />
              <span className="text-[10px] font-medium mt-0.5 truncate max-w-full">{item.label}</span>
            </button>
          );
        })}
      </nav>

      {/* Global Search modal */}
      <GlobalSearch open={searchOpen} onClose={() => setSearchOpen(false)} onNavigate={navigate} />

      {/* Interactive Apex HUD + Tactical Crosshair Preview */}
      <ApexHudPreview />

      {/* Toast stack (positioned safely above mobile nav) */}
      <div
        className="fixed bottom-20 lg:bottom-6 right-4 left-4 sm:left-auto z-50 flex flex-col gap-2 max-w-sm pointer-events-none"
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
              <X className="w-3.5 h-3.5" />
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
