import React from 'react';
import { X } from 'lucide-react';

interface ConfirmModalProps {
  open: boolean;
  title: string;
  description: string;
  warning?: string;
  requireSecondCheck?: boolean;
  secondCheckLabel?: string;
  confirmLabel?: string;
  cancelLabel?: string;
  danger?: boolean;
  children?: React.ReactNode;
  onConfirm: () => void;
  onClose: () => void;
}

export function ConfirmModal({
  open,
  title,
  description,
  warning,
  requireSecondCheck = false,
  secondCheckLabel = 'Entiendo el riesgo y confirmo esta acción.',
  confirmLabel = 'Confirmar',
  cancelLabel = 'Cancelar',
  danger = false,
  children,
  onConfirm,
  onClose,
}: ConfirmModalProps) {
  const [checked, setChecked] = React.useState(false);

  React.useEffect(() => {
    if (!open) setChecked(false);
  }, [open]);

  React.useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="atlas-modal-title"
      onClick={onClose}
    >
      <div
        className="ac-surface w-full max-w-lg p-6 shadow-2xl max-h-[90vh] overflow-y-auto"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-4">
          <h3 id="atlas-modal-title" className="font-display text-xl font-semibold leading-tight">
            {title}
          </h3>
          <button
            type="button"
            onClick={onClose}
            aria-label="Cerrar"
            className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-lg hover:bg-[var(--ac-surface-2)] ac-focus shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <p className="mt-3 text-sm leading-relaxed text-[var(--ac-ink-muted)]">{description}</p>

        {warning && (
          <div
            className="mt-4 p-3.5 text-sm leading-relaxed rounded-xl border"
            style={{
              backgroundColor: danger ? 'var(--ac-danger-soft)' : 'var(--ac-warn-soft)',
              borderColor: danger ? 'var(--ac-danger)' : 'var(--ac-warn)',
              color: 'var(--ac-ink)',
            }}
          >
            {warning}
          </div>
        )}

        {children && <div className="mt-4">{children}</div>}

        {requireSecondCheck && (
          <label className="mt-4 flex items-start gap-3 cursor-pointer select-none min-h-[44px] py-1">
            <input
              type="checkbox"
              checked={checked}
              onChange={(e) => setChecked(e.target.checked)}
              className="mt-1 h-4 w-4 accent-[var(--ac-accent)]"
            />
            <span className="text-sm leading-snug">{secondCheckLabel}</span>
          </label>
        )}

        <div className="mt-6 flex items-center justify-end gap-3">
          <button
            type="button"
            onClick={onClose}
            className="ac-btn-secondary px-4 py-2.5 text-sm font-medium min-h-[44px] whitespace-nowrap ac-focus"
          >
            {cancelLabel}
          </button>
          <button
            type="button"
            disabled={requireSecondCheck && !checked}
            onClick={() => {
              onConfirm();
              onClose();
            }}
            className={`px-4 py-2.5 text-sm font-medium min-h-[44px] whitespace-nowrap rounded-full transition-opacity disabled:opacity-40 disabled:cursor-not-allowed ac-focus ${
              danger ? 'text-white' : ''
            }`}
            style={{
              backgroundColor: danger ? 'var(--ac-danger)' : 'var(--ac-accent)',
              color: danger ? undefined : 'var(--ac-accent-ink)',
            }}
          >
            {confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}
