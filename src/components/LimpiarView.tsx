import React, { useState } from 'react';
import { HardDrive, Cpu, FolderMinus } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { AtlasRoute, LimpiarSubTab, NavSection } from '../types/atlas';
import { RamCleanerPanel } from './RamCleanerPanel';
import { StorageCleanerPanel } from './StorageCleanerPanel';

interface LimpiarViewProps {
  activeTab?: LimpiarSubTab;
  onTabChange?: (tab: LimpiarSubTab) => void;
  onNavigate?: (target: NavSection | AtlasRoute) => void;
}

export function LimpiarView({ activeTab, onTabChange, onNavigate }: LimpiarViewProps = {}) {
  const { state, setState, executePsevj } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';
  const [internalTab, setInternalTab] = useState<LimpiarSubTab>('memoria');
  const subTab = activeTab ?? internalTab;
  const setTab = (next: LimpiarSubTab) => {
    if (onTabChange) {
      onTabChange(next);
    } else {
      setInternalTab(next);
    }
  };

  const runFstrim = async () => {
    await executePsevj({
      action: isBeginner ? 'Optimizar almacenamiento' : 'Mantenimiento sm fstrim',
      moduleId: 'atlas.telemetry_touch_storage_suite',
      command: 'sm fstrim',
      risk: 'Avanzado',
      requiresUid2000: true,
      requiresFstrimGuards: true,
      probeStatus: 'APPLIED_NO_PROBE',
      exitCode: 0,
      reversible: false,
      diagnosticDetail: isBeginner
        ? 'Se optimizó el almacenamiento. No se hizo una comprobación posterior, así que no está verificado.'
        : 'exit=0 sin sonda posterior real disponible en este entorno; marcado Aplicado sin sonda (no verificado).',
      beforeValue: state.settings.lastFstrim,
      afterValue: new Date().toISOString(),
      apply: (s) => ({ ...s, settings: { ...s.settings, lastFstrim: new Date().toISOString() } }),
    });
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight">
            {isBeginner ? 'Limpiar y liberar espacio' : 'Limpieza de memoria, archivos y restos'}
          </h1>
          <p className="text-sm text-[var(--ac-ink-muted)] mt-1">
            {isBeginner
              ? 'Libera memoria protegiendo tus apps clave y limpia cachés, repetidos, archivos grandes o restos con confirmación.'
              : 'Reúne limpieza de RAM (Suave/Fuerte/Máxima con guardas), análisis de duplicados/grandes/restos y mantenimiento seguro.'}
          </p>
        </div>

        <div className="flex flex-wrap gap-1 p-1 ac-surface-muted w-fit">
          <button
            type="button"
            onClick={() => setTab('memoria')}
            className={`px-3 py-2 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[38px] inline-flex items-center gap-1.5 ac-focus ${
              subTab === 'memoria' ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
            }`}
          >
            <Cpu className="w-3.5 h-3.5 text-[var(--ac-accent)]" />
            <span>Memoria RAM</span>
          </button>
          <button
            type="button"
            onClick={() => setTab('archivos')}
            className={`px-3 py-2 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[38px] inline-flex items-center gap-1.5 ac-focus ${
              subTab === 'archivos' ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
            }`}
          >
            <HardDrive className="w-3.5 h-3.5 text-[var(--ac-accent)]" />
            <span>Archivos y cachés</span>
          </button>
          <button
            type="button"
            onClick={() => setTab('restos')}
            className={`px-3 py-2 text-xs font-medium rounded-[calc(var(--ac-radius-sm)-2px)] min-h-[38px] inline-flex items-center gap-1.5 ac-focus ${
              subTab === 'restos' ? 'bg-[var(--ac-surface)] shadow-sm' : 'text-[var(--ac-ink-muted)]'
            }`}
          >
            <FolderMinus className="w-3.5 h-3.5 text-[var(--ac-accent)]" />
            <span>Restos de apps</span>
          </button>
        </div>
      </div>

      {subTab === 'memoria' && <RamCleanerPanel />}

      {(subTab === 'archivos' || subTab === 'restos') && (
        <div className="space-y-6">
          <StorageCleanerPanel
            initialSubTab={subTab === 'restos' ? 'restos' : 'limpiar'}
            onOpenPermissions={() => onNavigate?.({ section: 'herramientas', category: 'apps' })}
          />

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="ac-surface p-6 space-y-4">
              <div className="flex items-center gap-2">
                <HardDrive className="w-4 h-4 text-[var(--ac-accent)]" />
                <h2 className="font-display text-lg font-semibold">Uso de almacenamiento real</h2>
              </div>
              <div className="space-y-2">
                <div className="flex justify-between text-xs">
                  <span className="text-[var(--ac-ink-muted)]">
                    {isBeginner ? 'Espacio en navegador' : state.telemetry.isBrowserStorageReal ? 'Cuota web disponible' : 'Espacio ocupado'}
                  </span>
                  <span className="font-mono-tabular">
                    {state.telemetry.storageTotalGb !== null
                      ? `${state.telemetry.storageUsedGb ?? 0} GB / ${state.telemetry.storageTotalGb} GB`
                      : 'Solo en Android'}
                  </span>
                </div>
                <div className="h-2.5 rounded-full bg-[var(--ac-surface-2)] overflow-hidden">
                  <div
                    className="h-full rounded-full bg-[var(--ac-accent)]"
                    style={{
                      width:
                        state.telemetry.storageTotalGb !== null && state.telemetry.storageTotalGb > 0
                          ? `${Math.min(100, ((state.telemetry.storageUsedGb ?? 0) / state.telemetry.storageTotalGb) * 100)}%`
                          : '0%',
                    }}
                  />
                </div>
              </div>
              <p className="text-xs text-[var(--ac-ink-muted)] leading-relaxed">
                En el teléfono Android se leen las carpetas y volúmenes reales sin inventar cifras ficticias de caché o basura.
              </p>
            </div>

            <div className="ac-surface p-6 space-y-4">
              <h2 className="font-display text-lg font-semibold">
                {isBeginner ? 'Mantenimiento de almacenamiento' : 'Mantenimiento flash (sm fstrim)'}
              </h2>
              <p className="text-sm text-[var(--ac-ink-muted)] leading-relaxed">
                Exige temperatura Normal (≤38 °C) y batería ≥30% (o cargando). Actual:{' '}
                {state.telemetry.tempC !== null
                  ? `${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (prueba)' : ''}`
                  : 'Temp N/D'}{' '}
                · {state.telemetry.batteryPct !== null ? `${state.telemetry.batteryPct}%` : 'Batería N/D'}{' '}
                {state.telemetry.charging === null ? '' : state.telemetry.charging ? '(cargando)' : '(sin carga)'}.
              </p>
              <div className="flex flex-wrap items-center gap-3">
                <button
                  type="button"
                  onClick={runFstrim}
                  className="ac-btn-primary px-5 py-2.5 text-sm font-medium min-h-[44px] ac-focus"
                >
                  {isBeginner ? 'Optimizar almacenamiento' : 'Ejecutar sm fstrim'}
                </button>
              </div>
              <label className="flex items-center justify-between gap-3 pt-3 border-t border-[var(--ac-border)] cursor-pointer text-xs">
                <span>Reintentar automáticamente al enfriar (≤38 °C)</span>
                <input
                  type="checkbox"
                  checked={state.settings.fstrimRetryWhenCool}
                  onChange={(e) =>
                    setState((prev) => ({
                      ...prev,
                      settings: { ...prev.settings, fstrimRetryWhenCool: e.target.checked },
                    }))
                  }
                  className="h-4 w-4 accent-[var(--ac-accent)]"
                />
              </label>
              {state.settings.lastFstrim && (
                <p className="text-xs text-[var(--ac-ink-muted)]">
                  Último registro: {new Date(state.settings.lastFstrim).toLocaleString()}
                </p>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
