/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import React, { useEffect, useState } from 'react';
import {
  Blocks,
  BookLock,
  CheckCircle2,
  Gamepad2,
  Home,
  MoreHorizontal,
  Search,
  Settings,
  ShieldCheck,
  Sparkles,
  Wrench,
  X,
} from 'lucide-react';
import { AtlasProvider, useAtlas } from './core/AtlasContext';
import { NAV_LABELS, UI_TEXT } from './core/i18n';
import { NavSection } from './types/atlas';
import { InicioView } from './components/InicioView';
import { JuegosView } from './components/JuegosView';
import { HerramientasView } from './components/HerramientasView';
import { ModulosView } from './components/ModulosView';
import { AuditoriaView } from './components/AuditoriaView';
import { DiarioView } from './components/DiarioView';
import { IaView } from './components/IaView';
import { SistemaView } from './components/SistemaView';
import { GlobalSearch } from './components/GlobalSearch';
import { ApexHudPreview } from './components/ApexHudPreview';

const NAV_ITEMS: { id: NavSection; icon: React.ComponentType<{ className?: string }> }[] = [
  { id: 'inicio', icon: Home },
  { id: 'juegos', icon: Gamepad2 },
  { id: 'herramientas', icon: Wrench },
  { id: 'modulos', icon: Blocks },
  { id: 'auditoria', icon: ShieldCheck },
  { id: 'diario', icon: BookLock },
  { id: 'ia', icon: Sparkles },
  { id: 'sistema', icon: Settings },
];

const MOBILE_PRIMARY: NavSection[] = ['inicio', 'juegos', 'herramientas'];
const MOBILE_EXTRA: NavSection[] = ['ia', 'modulos', 'sistema', 'diario', 'auditoria'];

function AtlasMark() {
  return (
    <svg width="26" height="26" viewBox="0 0 28 28" fill="none" aria-hidden="true" className="shrink-0">
      <rect width="28" height="28" rx="8" fill="var(--ac-accent)" />
      <path d="M14 6.5L21 20.5H17.4L14 13.2L10.6 20.5H7L14 6.5Z" fill="var(--ac-accent-ink)" />
      <circle cx="14" cy="19.5" r="1.6" fill="var(--ac-accent-ink)" />
    </svg>
  );
}

function AtlasShell() {
  const { state, runTodoListo, toasts, dismissToast } = useAtlas();
  const [section, setSection] = useState<NavSection>('inicio');
  const [searchOpen, setSearchOpen] = useState(false);
  const [moreSheetOpen, setMoreSheetOpen] = useState(false);

  const labels = NAV_LABELS[state.locale];
  const t = UI_TEXT[state.locale];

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

  const navigate = (next: NavSection) => {
    setSection(next);
    setMoreSheetOpen(false);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  return (
    <div className="min-h-screen flex bg-[var(--ac-bg)] text-[var(--ac-ink)]">
      {/* Desktop Left Navigation Rail */}
      <aside className="hidden lg:flex lg:flex-col lg:w-64 lg:shrink-0 border-r border-[var(--ac-border)] bg-[var(--ac-surface)] sticky top-0 h-screen">
        <div className="px-5 h-16 flex items-center gap-3 border-b border-[var(--ac-border)]">
          <AtlasMark />
          <span className="font-display text-lg font-bold tracking-tight whitespace-nowrap">
            Atlas Core
          </span>
        </div>

        <nav className="flex-1 p-3 space-y-1 overflow-y-auto" aria-label="Navegación principal">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = section === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => navigate(item.id)}
                aria-current={active ? 'page' : undefined}
                className={`w-full flex items-center gap-3 px-3.5 py-2.5 text-sm font-medium rounded-[var(--ac-radius-sm)] min-h-[44px] transition-colors whitespace-nowrap ac-focus ${
                  active
                    ? 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                    : 'text-[var(--ac-ink-muted)] hover:bg-[var(--ac-surface-2)] hover:text-[var(--ac-ink)]'
                }`}
              >
                <Icon className="w-4 h-4 shrink-0" />
                <span>{labels[item.id]}</span>
              </button>
            );
          })}
        </nav>

        <div className="p-4 border-t border-[var(--ac-border)] text-xs text-[var(--ac-ink-muted)] leading-snug">
          <p className="font-medium text-[var(--ac-ink)]">Price627-SAS</p>
          <p className="mt-0.5 font-mono-tabular text-[11px]">com.atlascore.android</p>
        </div>
      </aside>

      {/* Main content area */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Clean single-row Top Bar */}
        <header className="sticky top-0 z-30 h-14 sm:h-16 px-4 sm:px-8 ac-glass border-x-0 border-t-0 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3 min-w-0">
            <div className="lg:hidden flex items-center gap-2 shrink-0">
              <AtlasMark />
              <span className="font-display text-base font-bold whitespace-nowrap">Atlas Core</span>
            </div>
            <span className="hidden lg:inline text-sm text-[var(--ac-ink-muted)] whitespace-nowrap">
              Atlas Core <span className="mx-1.5">/</span> <strong className="font-medium text-[var(--ac-ink)]">{labels[section]}</strong>
            </span>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => setSearchOpen(true)}
              aria-label="Buscar funciones"
              className="ac-btn-secondary px-3 py-2 text-xs font-medium min-h-[40px] inline-flex items-center gap-2 whitespace-nowrap ac-focus"
            >
              <Search className="w-4 h-4 shrink-0" />
              <span className="hidden sm:inline">{state.locale === 'en' ? 'Search' : 'Buscar'}</span>
              <span className="hidden md:inline font-mono-tabular text-[10px] text-[var(--ac-ink-muted)]">Ctrl+K</span>
            </button>

            <button
              type="button"
              onClick={() => runTodoListo()}
              className="ac-btn-primary px-3.5 py-2 text-xs font-semibold min-h-[40px] inline-flex items-center gap-1.5 whitespace-nowrap ac-focus"
            >
              <CheckCircle2 className="w-4 h-4 shrink-0" />
              <span>{t.todoListo}</span>
            </button>
          </div>
        </header>

        {/* Active View */}
        <main className="flex-1 px-4 sm:px-8 py-6 sm:py-8 pb-28 lg:pb-12 max-w-[1320px] w-full mx-auto">
          {MOBILE_EXTRA.includes(section) && (
            <div className="mb-5 flex gap-1.5 overflow-x-auto pb-1">
              {([
                { id: 'ia', label: 'Agente IA' },
                { id: 'modulos', label: 'Módulos' },
                { id: 'sistema', label: 'Sistema' },
                { id: 'diario', label: 'Diario' },
                { id: 'auditoria', label: 'Auditoría' },
              ] as const).map((seg) => {
                const active = section === seg.id;
                return (
                  <button
                    key={seg.id}
                    type="button"
                    onClick={() => navigate(seg.id)}
                    className={`px-3.5 py-2 text-xs font-medium rounded-full border whitespace-nowrap transition-colors ac-focus ${
                      active
                        ? 'bg-[var(--ac-accent-soft)] border-[var(--ac-accent)] text-[var(--ac-accent)]'
                        : 'bg-[var(--ac-surface)] border-[var(--ac-border)] text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                    }`}
                  >
                    {seg.label}
                  </button>
                );
              })}
            </div>
          )}
          {section === 'inicio' && <InicioView onNavigate={navigate} />}
          {section === 'juegos' && <JuegosView />}
          {section === 'herramientas' && <HerramientasView />}
          {section === 'modulos' && <ModulosView />}
          {section === 'auditoria' && <AuditoriaView />}
          {section === 'diario' && <DiarioView />}
          {section === 'ia' && <IaView />}
          {section === 'sistema' && <SistemaView />}
        </main>
      </div>

      {/* Floating Capsule Mobile Nav Bar (v4.0 Material 3 Expressive) */}
      <nav
        className="lg:hidden fixed bottom-3 left-3 right-3 z-40 rounded-full border border-[var(--ac-border-strong)] bg-[var(--ac-surface)]/92 backdrop-blur-xl shadow-2xl h-16 px-2 grid grid-cols-4 items-center gap-1"
        aria-label="Navegación principal"
      >
        {([
          { id: 'inicio', label: 'Panel', icon: Home },
          { id: 'juegos', label: 'Juegos', icon: Gamepad2 },
          { id: 'herramientas', label: 'Herramientas', icon: Wrench },
        ] as const).map((item) => {
          const Icon = item.icon;
          const active = section === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => navigate(item.id)}
              aria-current={active ? 'page' : undefined}
              className={`flex flex-col items-center justify-center h-12 rounded-full transition-all ac-focus ${
                active ? 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] scale-[1.03]' : 'text-[var(--ac-ink-muted)]'
              }`}
            >
              <Icon className="w-4 h-4" />
              <span className="text-[10px] font-medium mt-0.5 truncate max-w-full">{item.label}</span>
            </button>
          );
        })}

        <button
          type="button"
          onClick={() => navigate(MOBILE_EXTRA.includes(section) ? section : 'ia')}
          aria-current={MOBILE_EXTRA.includes(section) ? 'page' : undefined}
          className={`flex flex-col items-center justify-center h-12 rounded-full transition-all ac-focus ${
            MOBILE_EXTRA.includes(section) ? 'bg-[var(--ac-accent-soft)] text-[var(--ac-accent)] scale-[1.03]' : 'text-[var(--ac-ink-muted)]'
          }`}
        >
          <Sparkles className="w-4 h-4" />
          <span className="text-[10px] font-medium mt-0.5 truncate max-w-full">Centro Core</span>
        </button>
      </nav>

      {/* Mobile "Más" bottom sheet */}
      {moreSheetOpen && (
        <div
          className="lg:hidden fixed inset-0 z-50 bg-black/50 backdrop-blur-sm flex items-end"
          role="dialog"
          aria-modal="true"
          onClick={() => setMoreSheetOpen(false)}
        >
          <div
            className="w-full ac-surface rounded-b-none rounded-t-3xl p-5 space-y-3"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="w-10 h-1 rounded-full bg-[var(--ac-border-strong)] mx-auto mb-1" />
            <div className="grid grid-cols-2 gap-2.5">
              {MOBILE_EXTRA.map((id) => {
                const item = NAV_ITEMS.find((n) => n.id === id)!;
                const Icon = item.icon;
                const active = section === id;
                return (
                  <button
                    key={id}
                    type="button"
                    onClick={() => navigate(id)}
                    className={`flex items-center gap-3 p-3.5 rounded-[var(--ac-radius-sm)] border min-h-[52px] text-sm font-medium ac-focus ${
                      active
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                        : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)]'
                    }`}
                  >
                    <Icon className="w-4 h-4 shrink-0" />
                    <span>{labels[id]}</span>
                  </button>
                );
              })}
            </div>
          </div>
        </div>
      )}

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
