import React, { useState } from 'react';
import { AlertTriangle, Cpu, ShieldCheck, Zap } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { executeRamCleanup, RamCleanResult, RamCleanerLevel } from '../core/ramCleaner';
import { AtlasSwitch } from './AtlasSwitch';
import { ConfirmModal } from './ConfirmModal';

export function RamCleanerPanel() {
  const { state, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';

  const [level, setLevel] = useState<RamCleanerLevel>('suave');
  const [confirmMaxima, setConfirmMaxima] = useState(false);
  const [confirmStandard, setConfirmStandard] = useState(false);
  const [includeGamesInMaxima, setIncludeGamesInMaxima] = useState(false);
  const [lastResult, setLastResult] = useState<RamCleanResult | null>(null);
  const [guardMessage, setGuardMessage] = useState<string | null>(null);
  const [showClosed, setShowClosed] = useState(true);
  const [showNonClosable, setShowNonClosable] = useState(true);

  const runCleanup = async (targetLevel: RamCleanerLevel, confirmed: boolean, includeGames: boolean) => {
    const telemetry = state.telemetry;
    const res = executeRamCleanup(
      targetLevel,
      telemetry.ramUsedGb,
      telemetry.ramTotalGb,
      telemetry.tempC,
      telemetry.batteryPct,
      telemetry.charging,
      confirmed,
      includeGames,
    );

    if (res.thermalBlocked || res.batteryBlocked) {
      pushToast(res.message, 'danger');
      setGuardMessage(res.message);
      setLastResult(null);
      return;
    }

    if (!confirmed) {
      if (targetLevel === 'maxima') {
        setConfirmMaxima(true);
      } else {
        setConfirmStandard(true);
      }
      return;
    }

    setGuardMessage(null);
    setLastResult(res);

    await executePsevj({
      action:
        targetLevel === 'maxima'
          ? `Boost RAM · Máxima (vista previa web; cierre real en APK)`
          : `Boost RAM · ${targetLevel === 'suave' ? 'Suave' : 'Fuerte'} (vista previa web)`,
      moduleId: 'atlas.ram_booster',
      command: `boost:${targetLevel} games=${includeGames ? '1' : '0'} preview=web`,
      risk: targetLevel === 'maxima' ? 'Riesgo' : 'Normal',
      requiresUid2000: false,
      reversible: false,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => s,
    });
  };

  return (
    <div className="ac-surface p-6 space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-[14px] bg-[var(--ac-accent-soft)] flex items-center justify-center shrink-0">
            <Cpu className="w-5 h-5 text-[var(--ac-accent)]" />
          </div>
          <div>
            <h2 className="font-display text-base font-semibold">
              {isBeginner ? 'Liberar memoria de apps en segundo plano' : 'Liberación profunda de RAM y cachés (Suave / Fuerte / Máxima)'}
            </h2>
            <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
              {isBeginner
                ? 'En el teléfono te pide confirmar antes de cerrar apps y te muestra cuáles sí se cerraron y cuáles Android protegió.'
                : 'Cierra apps de usuario/sistema según nivel con confirmación previa, midiendo memoria libre antes y después.'}
            </p>
          </div>
        </div>

        <div className="flex items-center gap-1.5 p-1 ac-surface-muted w-fit">
          {(['suave', 'fuerte', 'maxima'] as const).map((lvl) => (
            <button
              key={lvl}
              type="button"
              onClick={() => setLevel(lvl)}
              className={`px-3 py-1.5 text-xs font-semibold rounded-[10px] min-h-[34px] uppercase tracking-wide ac-focus ${
                level === lvl
                  ? lvl === 'maxima'
                    ? 'bg-[var(--ac-danger)] text-white shadow-sm'
                    : 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)] shadow-sm'
                  : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
              }`}
            >
              {lvl === 'suave' ? 'Suave' : lvl === 'fuerte' ? 'Fuerte' : 'Máxima (!)'}
            </button>
          ))}
        </div>
      </div>

      {/* Honest web preview banner */}
      <div className="p-3.5 rounded-[14px] bg-[var(--ac-warn-soft)] border border-[var(--ac-warn)]/40 text-xs text-[var(--ac-ink)] flex items-start gap-2.5 leading-relaxed">
        <AlertTriangle className="w-4 h-4 text-[var(--ac-warn)] shrink-0 mt-0.5" />
        <div>
          <strong className="text-[var(--ac-warn)]">Vista previa sin aplicar en el teléfono:</strong>{' '}
          {isBeginner
            ? 'liberar memoria de apps en segundo plano y medir el espacio real solo funciona dentro de la app Android. Aquí no se inventan cifras.'
            : 'el cierre real de procesos y la medición de memoria antes/después ocurren únicamente en la app Android.'}{' '}
          Atlas Core <strong>nunca modifica juegos</strong>.
        </div>
      </div>

      {guardMessage && (
        <p className="text-xs p-3 rounded-[var(--ac-radius-sm)] bg-[var(--ac-danger-soft)] text-[var(--ac-danger)] border border-[var(--ac-danger)]/40 leading-relaxed">
          {guardMessage}
        </p>
      )}

      {lastResult && (
        <div className="p-4 rounded-[14px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] space-y-3 text-xs">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="font-semibold text-[var(--ac-ink)]">
              Estructura del informe ({lastResult.level === 'suave' ? 'Suave' : lastResult.level === 'fuerte' ? 'Fuerte' : 'Máxima'})
            </span>
            <span className="px-2 py-0.5 rounded-full bg-[var(--ac-surface)] border border-[var(--ac-border)] text-[10px] font-semibold text-[var(--ac-warn)]">
              Vista previa web · sin sonda real
            </span>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
            <div className="p-3 rounded-[10px] bg-[var(--ac-surface)] border border-[var(--ac-border)]">
              <p className="text-[10px] text-[var(--ac-ink-muted)]">RAM libre antes</p>
              <p className="font-semibold font-mono-tabular text-[var(--ac-ink)] mt-0.5">N/D en navegador (en APK: MemoryInfo)</p>
            </div>
            <div className="p-3 rounded-[10px] bg-[var(--ac-surface)] border border-[var(--ac-border)]">
              <p className="text-[10px] text-[var(--ac-ink-muted)]">RAM libre después / diferencia</p>
              <p className="font-semibold font-mono-tabular text-[var(--ac-ink)] mt-0.5">N/D en navegador (cero cifras inventadas)</p>
            </div>
          </div>

          <p className="text-[11px] text-[var(--ac-ink-muted)] leading-relaxed">{lastResult.message}</p>

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => setShowClosed((v) => !v)}
              className="ac-btn-secondary px-3 py-1.5 text-[11px] font-semibold text-[var(--ac-ok)]"
            >
              Objetivos a cerrar ({lastResult.closedPreview.length})
            </button>
            <button
              type="button"
              onClick={() => setShowNonClosable((v) => !v)}
              className="ac-btn-secondary px-3 py-1.5 text-[11px] font-semibold text-[var(--ac-warn)]"
            >
              No cerrables / excluidas ({lastResult.nonClosablePreview.length})
            </button>
          </div>

          {showClosed && (
            <div className="space-y-1 pt-2 border-t border-[var(--ac-border)]">
              {lastResult.closedPreview.map((app) => (
                <div key={app.packageName} className="text-[11px] text-[var(--ac-ok)]">
                  • <strong>{app.label}</strong>{app.isSystem ? ' [Sistema]' : ''} — {app.reason}
                </div>
              ))}
            </div>
          )}

          {showNonClosable && (
            <div className="space-y-1 pt-2 border-t border-[var(--ac-border)]">
              {lastResult.nonClosablePreview.map((app) => (
                <div key={app.packageName} className="text-[11px] text-[var(--ac-ink-muted)]">
                  • <strong>{app.label}</strong>{app.isSystem ? ' [Sistema]' : ''} — {app.reason}
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {/* Level description */}
      <div className="p-3.5 rounded-[14px] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] flex items-start gap-2.5 text-xs">
        <ShieldCheck className="w-4 h-4 text-[var(--ac-accent)] shrink-0 mt-0.5" />
        <p className="text-[var(--ac-ink-muted)] leading-relaxed">
          {level === 'maxima'
            ? 'Nivel Máxima (!): intenta cerrar ABSOLUTAMENTE todas las apps de usuario y de sistema cerrables, sin importar el riesgo (tú decides). Refresca cachés y memoria del sistema. Requiere doble confirmación.'
            : level === 'fuerte'
              ? 'Nivel Fuerte: detiene todas las apps de usuario no esenciales (force-stop vía Shizuku o API estándar) y recorta cachés internas.'
              : 'Nivel Suave: limpieza ligera de tareas inactivas respetando banca, mensajería, juegos y apps de sistema.'}
        </p>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
        <span className="text-[11px] text-[var(--ac-ink-muted)]">
          Toda ejecución se registra en el Diario con la diferencia real medida.
        </span>

        <button
          type="button"
          onClick={() => runCleanup(level, false, includeGamesInMaxima)}
          className={`px-5 py-2.5 rounded-[var(--ac-radius-sm)] text-xs font-bold min-h-[42px] inline-flex items-center gap-2 ac-focus ${
            level === 'maxima'
              ? 'bg-[var(--ac-danger)] text-white hover:opacity-95'
              : 'ac-btn-primary'
          }`}
        >
          <Zap className="w-4 h-4" />
          {level === 'maxima'
            ? 'Simular Máxima (doble confirmación)'
            : `Probar nivel ${level === 'suave' ? 'Suave' : 'Fuerte'} (vista previa)`}
        </button>
      </div>

      <ConfirmModal
        open={confirmMaxima}
        title="Boost Máximo — Doble confirmación (irreversible)"
        description="En el APK Android intentará cerrar TODAS las apps de usuario y de sistema cerrables, sin importar el riesgo (tú decides). Puede cerrar banca, mensajería, notificaciones o trabajo sin guardar. Atlas Core nunca inyecta en juegos."
        warning="Las apps que el núcleo Android/OEM impida cerrar se reportarán honestamente con su motivo exacto. En navegador solo se muestra la vista previa."
        requireSecondCheck
        danger
        secondCheckLabel="Entiendo el riesgo, que no se puede deshacer y deseo continuar."
        confirmLabel="Ejecutar Máxima (vista previa)"
        onClose={() => setConfirmMaxima(false)}
        onConfirm={() => {
          setConfirmMaxima(false);
          runCleanup('maxima', true, includeGamesInMaxima);
        }}
      >
        <div className="p-3 rounded-[10px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
          <AtlasSwitch
            checked={includeGamesInMaxima}
            onChange={setIncludeGamesInMaxima}
            label="Incluir juegos abiertos (solo cierre normal, sin inyección)"
          />
        </div>
      </ConfirmModal>

      <ConfirmModal
        open={confirmStandard}
        title={`Confirmar Boost ${level === 'fuerte' ? 'Fuerte' : 'Suave'} (vista previa)`}
        description={
          level === 'fuerte'
            ? 'En el APK Android intentará cerrar apps de usuario no esenciales y recortar cachés internas. Sin tu confirmación no se cierra ningún proceso.'
            : 'En el APK Android intentará cerrar apps inactivas en segundo plano respetando apps esenciales y juegos. Sin tu confirmación no se cierra ningún proceso.'
        }
        warning="En el navegador solo se muestra la vista previa del informe, sin cerrar procesos reales ni inventar MB liberados."
        confirmLabel={`Confirmar ${level === 'fuerte' ? 'Fuerte' : 'Suave'}`}
        onClose={() => setConfirmStandard(false)}
        onConfirm={() => {
          setConfirmStandard(false);
          runCleanup(level, true, false);
        }}
      />
    </div>
  );
}
