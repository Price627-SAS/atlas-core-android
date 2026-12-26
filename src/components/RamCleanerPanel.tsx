import React, { useState } from 'react';
import { Cpu, ShieldCheck, Zap } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import { executeRamCleanup, PROTECTED_RAM_APPS, RamCleanerLevel } from '../core/ramCleaner';
import { ConfirmModal } from './ConfirmModal';

export function RamCleanerPanel() {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';

  const [level, setLevel] = useState<RamCleanerLevel>('suave');
  const [confirmMaxima, setConfirmMaxima] = useState(false);
  const [beforeAfter, setBeforeAfter] = useState<{ before: string; after: string; levelLabel: string; skipped: number } | null>(null);
  const [guardMessage, setGuardMessage] = useState<string | null>(null);

  const runCleanup = async (targetLevel: RamCleanerLevel, confirmed: boolean) => {
    const telemetry = state.telemetry;
    const beforeLabel =
      telemetry.ramUsedGb !== null && telemetry.ramTotalGb !== null
        ? `${telemetry.ramUsedGb}/${telemetry.ramTotalGb} GB`
        : telemetry.ramTotalGb !== null
          ? `~${telemetry.ramTotalGb} GB (uso real solo en Android)`
          : 'Solo medible en Android';

    const res = executeRamCleanup(
      targetLevel,
      telemetry.ramUsedGb,
      telemetry.ramTotalGb,
      telemetry.tempC,
      telemetry.batteryPct,
      telemetry.charging,
      confirmed,
    );

    if (res.thermalBlocked || res.batteryBlocked) {
      pushToast(res.message, 'danger');
      setGuardMessage(res.message);
      setBeforeAfter(null);
      return;
    }

    if (targetLevel === 'maxima' && !confirmed) {
      setConfirmMaxima(true);
      return;
    }

    setGuardMessage(null);
    const nextUsed =
      telemetry.ramUsedGb !== null
        ? Math.max(0.8, Math.round((telemetry.ramUsedGb - res.freedGb) * 10) / 10)
        : null;
    const afterLabel =
      nextUsed !== null && telemetry.ramTotalGb !== null
        ? `${nextUsed}/${telemetry.ramTotalGb} GB`
        : 'Sin sonda real en navegador (en Android lee memoria antes/después)';

    setBeforeAfter({
      before: beforeLabel,
      after: afterLabel,
      levelLabel: targetLevel === 'suave' ? 'Suave' : targetLevel === 'fuerte' ? 'Fuerte' : 'Máxima',
      skipped: res.protectedSkippedCount,
    });

    if (nextUsed !== null) {
      setState((prev) => ({
        ...prev,
        telemetry: {
          ...prev.telemetry,
          ramUsedGb: nextUsed,
        },
      }));
    }

    await executePsevj({
      action:
        targetLevel === 'maxima'
          ? `Liberar memoria · Máxima (No se puede deshacer en apps cerradas)`
          : `Liberar memoria (${targetLevel === 'suave' ? 'Suave' : 'Fuerte'})`,
      moduleId: 'atlas.ram_cleaner',
      command: `atlas memory clean --level ${targetLevel} --protected-skipped ${res.protectedSkippedCount}`,
      risk: targetLevel === 'maxima' ? 'Avanzado' : 'Normal',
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
              {isBeginner ? 'Liberar memoria' : 'Limpieza de RAM con guardas y lista intocable'}
            </h2>
            <p className="text-xs text-[var(--ac-ink-muted)] mt-0.5">
              {isBeginner
                ? 'Cierra tareas inactivas protegiendo tus apps de banco, mensajería y Atlas Core. No promete mejoras mágicas.'
                : 'Niveles Suave, Fuerte y Máxima con protección de apps intocables, guardas térmicas/batería y lectura antes/después.'}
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
                  ? 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)] shadow-sm'
                  : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
              }`}
            >
              {lvl === 'suave' ? 'Suave' : lvl === 'fuerte' ? 'Fuerte' : 'Máxima'}
            </button>
          ))}
        </div>
      </div>

      <p className="text-[11px] text-[var(--ac-ink-muted)] leading-relaxed px-3 py-2 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)]">
        Honestidad técnica: Atlas Core no promete liberar RAM imposible ni «multiplicar» memoria física; Android recicla procesos en caché por sí solo y aquí únicamente se recortan tareas inactivas respetando la lista protegida.
      </p>

      {guardMessage && (
        <p className="text-xs p-3 rounded-[var(--ac-radius-sm)] bg-[var(--ac-danger-soft)] text-[var(--ac-danger)] border border-[var(--ac-danger)]/40 leading-relaxed">
          {guardMessage}
        </p>
      )}

      {beforeAfter && (
        <div className="p-3.5 rounded-[var(--ac-radius-sm)] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] space-y-1.5 text-xs">
          <p className="font-semibold text-[var(--ac-ink)]">
            Resultado ({beforeAfter.levelLabel}) · {beforeAfter.skipped} categorías protegidas intactas
          </p>
          <p className="text-[var(--ac-ink-muted)]">
            <strong>Antes:</strong> {beforeAfter.before}
          </p>
          <p className="text-[var(--ac-ink-muted)]">
            <strong>Después:</strong> {beforeAfter.after}
          </p>
        </div>
      )}

      {/* Protected Apps List (Intocables) */}
      <div className="p-4 rounded-[var(--ac-radius-sm)] border border-[var(--ac-border)] bg-[var(--ac-surface-2)] space-y-2">
        <div className="flex items-center gap-2 text-xs font-semibold text-[var(--ac-ok)]">
          <ShieldCheck className="w-4 h-4 shrink-0" />
          <span>Lista protegida intocable (jamás se cierra):</span>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-xs">
          {PROTECTED_RAM_APPS.map((app) => (
            <div key={app.id} className="p-2 rounded bg-[var(--ac-surface)] border border-[var(--ac-border)] flex items-center justify-between gap-2">
              <span className="font-medium truncate">{app.name}</span>
              <span className="text-[10px] font-mono-tabular uppercase px-1.5 py-0.5 rounded bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)]">
                {app.category}
              </span>
            </div>
          ))}
        </div>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
        <div className="text-xs text-[var(--ac-ink-muted)] space-y-0.5">
          <p>
            {level === 'maxima'
              ? 'Nivel Máximo: cierra apps en segundo plano y su trabajo sin guardar (No se puede deshacer en esa sesión).'
              : level === 'fuerte'
                ? 'Nivel Fuerte: limpia procesos inactivos respetando las apps protegidas.'
                : 'Nivel Suave: limpieza ligera sin cerrar sesiones activas.'}
          </p>
        </div>

        <button
          type="button"
          onClick={() => runCleanup(level, level !== 'maxima')}
          className="ac-btn-primary px-5 py-2.5 text-xs font-bold min-h-[42px] inline-flex items-center gap-2 ac-focus"
        >
          <Zap className="w-4 h-4" />
          {level === 'maxima'
            ? 'Liberar memoria · Máxima (No se puede deshacer)'
            : isBeginner
              ? 'Liberar memoria'
              : `Ejecutar limpieza [${level.toUpperCase()}]`}
        </button>
      </div>

      <ConfirmModal
        open={confirmMaxima}
        title="Limpieza máxima de memoria — No se puede deshacer"
        description="Vas a cerrar procesos en segundo plano de forma agresiva. Las aplicaciones pausadas podrían cerrarse y perder trabajo o texto sin guardar."
        warning="No se puede deshacer el cierre de procesos en curso. Se respetan estrictamente tus apps de banco, mensajería, Atlas Core y sistema."
        requireSecondCheck
        danger
        secondCheckLabel="Entiendo que esta acción cerrará apps en pausa y NO se puede deshacer."
        confirmLabel="Liberar memoria (Máxima)"
        onClose={() => setConfirmMaxima(false)}
        onConfirm={() => {
          setConfirmMaxima(false);
          runCleanup('maxima', true);
        }}
      />
    </div>
  );
}
