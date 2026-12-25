/**
 * Modal de confirmación proporcional al riesgo para herramientas internas de Lilith IA.
 * - Cancelar, cerrar o timeout (60 s) = DENEGACIÓN POR DEFECTO (no ejecuta nada).
 * - Sin aprobaciones generales permanentes: como máximo preferencia individual revocable
 *   solo para una herramienta de riesgo Bajo (desactivada por defecto).
 * - Riesgo Crítico: doble confirmación obligatoria.
 */

import React, { useEffect, useState } from 'react';
import { AlertTriangle, Clock, ShieldCheck, X } from 'lucide-react';
import {
  LILITH_RISK_META,
  PendingLilithToolCall,
} from '../core/lilithTools';

interface LilithToolModalProps {
  pending: PendingLilithToolCall | null;
  isBeginner: boolean;
  onApprove: (allowLowRiskFutureForThisTool: boolean) => void;
  onReject: (reason: 'rejected' | 'timeout') => void;
}

export function LilithToolModal({
  pending,
  isBeginner,
  onApprove,
  onReject,
}: LilithToolModalProps) {
  const [secondsLeft, setSecondsLeft] = useState(60);
  const [allowLowRiskFuture, setAllowLowRiskFuture] = useState(false);
  const [doubleConfirmed, setDoubleConfirmed] = useState(false);

  useEffect(() => {
    if (!pending) return;
    setAllowLowRiskFuture(false);
    setDoubleConfirmed(false);
    const update = () => {
      const remainingMs = Math.max(0, pending.timeoutMs - (Date.now() - pending.createdAtMs));
      const sec = Math.ceil(remainingMs / 1000);
      setSecondsLeft(sec);
      if (remainingMs <= 0) {
        onReject('timeout');
      }
    };
    update();
    const timer = window.setInterval(update, 1000);
    return () => window.clearInterval(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [pending?.callId]);

  if (!pending) return null;

  const riskMeta = LILITH_RISK_META[pending.tool.risk];
  const badgeClasses =
    riskMeta.tone === 'ok'
      ? 'bg-[var(--ac-ok-soft)] text-[var(--ac-ok)] border-[var(--ac-ok)]/40'
      : riskMeta.tone === 'warn'
        ? 'bg-[var(--ac-warn-soft)] text-[var(--ac-warn)] border-[var(--ac-warn)]/40'
        : 'bg-[var(--ac-danger-soft)] text-[var(--ac-danger)] border-[var(--ac-danger)]/40';

  const canConfirm = !pending.requiresDoubleConfirm || doubleConfirmed;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/65 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="lilith-tool-confirm-title"
      onClick={() => onReject('rejected')}
    >
      <div
        className="w-full max-w-md rounded-[22px] bg-[var(--ac-surface)] border border-[var(--ac-border-strong)] p-5 shadow-2xl space-y-4"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-center gap-2.5 min-w-0">
            {riskMeta.tone === 'ok' ? (
              <ShieldCheck className="w-5 h-5 text-[var(--ac-accent)] shrink-0" />
            ) : (
              <AlertTriangle className="w-5 h-5 text-[var(--ac-warn)] shrink-0" />
            )}
            <div className="min-w-0">
              <h2 id="lilith-tool-confirm-title" className="font-display text-base font-bold text-[var(--ac-ink)] truncate">
                Confirmar acción de Lilith
              </h2>
              <p className="text-[11px] text-[var(--ac-ink-muted)] truncate">{pending.tool.displayTitle}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => onReject('rejected')}
            aria-label="Cerrar y denegar"
            className="p-1.5 rounded-full hover:bg-[var(--ac-surface-2)] text-[var(--ac-ink-muted)]"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
          <span className={`px-2.5 py-1 rounded-full border font-semibold ${badgeClasses}`}>
            Riesgo: {riskMeta.label}
          </span>
          <span className="inline-flex items-center gap-1 text-[11px] font-mono-tabular text-[var(--ac-ink-muted)]">
            <Clock className="w-3.5 h-3.5" />
            Se cancela en {secondsLeft}s
          </span>
        </div>

        <div className="space-y-2.5 text-xs">
          <div className="p-3 rounded-[14px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] space-y-1">
            <p className="font-semibold text-[var(--ac-ink)]">Qué hará Lilith</p>
            <p className="text-[var(--ac-ink-muted)] leading-relaxed">{pending.humanPlanSummary}</p>
          </div>

          <div className="p-3 rounded-[14px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] space-y-1">
            <p className="font-semibold text-[var(--ac-ink)]">Datos que se usarán</p>
            <p className="font-mono-tabular text-[11px] text-[var(--ac-ink)] break-all">
              {pending.redactedArgsJson === '{}' ? 'Sin parámetros adicionales' : pending.redactedArgsJson}
            </p>
          </div>

          <div className="p-3 rounded-[14px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] space-y-1">
            <p className="font-semibold text-[var(--ac-ink)]">
              {pending.tool.reversible ? 'Cómo revertirlo' : 'Acción irreversible'}
            </p>
            <p className="text-[var(--ac-ink-muted)] leading-relaxed">{pending.consequences}</p>
          </div>

          {!isBeginner && (
            <p className="text-[10px] font-mono-tabular text-[var(--ac-ink-muted)]">
              tool={pending.tool.id} · criterio: {riskMeta.criterion}
            </p>
          )}
        </div>

        {pending.tool.risk === 'LOW' && !pending.tool.readOnly && (
          <label className="flex items-start gap-2 text-xs text-[var(--ac-ink)] cursor-pointer select-none">
            <input
              type="checkbox"
              checked={allowLowRiskFuture}
              onChange={(e) => setAllowLowRiskFuture(e.target.checked)}
              className="mt-0.5 accent-[var(--ac-accent)]"
            />
            <span>
              Permitir automáticamente <strong>solo</strong> «{pending.tool.displayTitle}» (riesgo bajo, revocable en el Diario de Lilith).
            </span>
          </label>
        )}

        {pending.requiresDoubleConfirm && (
          <label className="flex items-start gap-2 text-xs text-[var(--ac-danger)] font-medium cursor-pointer select-none p-2.5 rounded-[12px] bg-[var(--ac-danger-soft)] border border-[var(--ac-danger)]/40">
            <input
              type="checkbox"
              checked={doubleConfirmed}
              onChange={(e) => setDoubleConfirmed(e.target.checked)}
              className="mt-0.5 accent-[var(--ac-danger)]"
            />
            <span>
              Doble confirmación: entiendo que esta acción de riesgo crítico es irreversible y autorizo ejecutarla ahora.
            </span>
          </label>
        )}

        <div className="flex gap-2 pt-1">
          <button
            type="button"
            onClick={() => onReject('rejected')}
            className="flex-1 ac-btn-secondary py-2.5 text-xs font-semibold min-h-[42px] ac-focus"
          >
            Denegar / Cancelar
          </button>
          <button
            type="button"
            disabled={!canConfirm}
            onClick={() => onApprove(allowLowRiskFuture)}
            className={`flex-1 py-2.5 rounded-[12px] text-xs font-semibold min-h-[42px] transition-opacity ac-focus ${
              pending.tool.risk === 'HIGH' || pending.tool.risk === 'CRITICAL'
                ? 'bg-[var(--ac-danger)] text-white disabled:opacity-40'
                : 'ac-btn-primary disabled:opacity-40'
            }`}
          >
            {pending.requiresDoubleConfirm ? 'Confirmar (2/2)' : 'Autorizar y ejecutar'}
          </button>
        </div>
      </div>
    </div>
  );
}
