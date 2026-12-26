import React, { useEffect, useState } from 'react';
import { Monitor, RotateCcw, ShieldCheck, Timer, Type } from 'lucide-react';
import { useAtlas } from '../core/AtlasContext';
import {
  applyDpiOnly,
  applyResolutionOnly,
  applySmallestWidthOnly,
  BANK_MODE_DURATIONS_MIN,
  BankModeSession,
  computeDpiForSmallestWidth,
  computeSmallestWidthDp,
  DEVICE_RESOLUTION_PRESETS,
  DISPLAY_CONFIRM_TIMEOUT_SEC,
  DisplayState,
  enterBankMode,
  exitBankMode,
  parseAndValidateDpi,
  parseAndValidateResolution,
  parseAndValidateSmallestWidth,
  SMALLEST_WIDTH_PRESETS,
} from '../core/bankAndDisplay';

const BANK_SESSION_KEY = 'atlas_core_bank_session_v1';
const DISPLAY_STATE_KEY = 'atlas_core_display_independent_v1';

interface PendingDisplayChange {
  kind: 'resolution' | 'dpi' | 'smallestWidth';
  prevValue: string | number | null;
  nextValue: string | number | null;
  remainingSec: number;
}

interface BankAndDisplayPanelProps {
  mode?: 'all' | 'display' | 'bank';
}

export function BankAndDisplayPanel({ mode = 'all' }: BankAndDisplayPanelProps = {}) {
  const { state, setState, executePsevj, pushToast } = useAtlas();
  const isBeginner = state.uxMode === 'principiante';

  const [durationMin, setDurationMin] = useState<number>(30);
  const [bankSession, setBankSession] = useState<BankModeSession | null>(() => {
    try {
      const raw = window.localStorage.getItem(BANK_SESSION_KEY);
      if (!raw) return null;
      const parsed = JSON.parse(raw) as BankModeSession;
      return parsed?.active && parsed.expiresAtMs > Date.now() ? parsed : null;
    } catch {
      return null;
    }
  });
  const [remainingBankSec, setRemainingBankSec] = useState<number>(0);

  const [displayState, setDisplayState] = useState<DisplayState>(() => {
    try {
      const raw = window.localStorage.getItem(DISPLAY_STATE_KEY);
      if (raw) return JSON.parse(raw) as DisplayState;
    } catch {
      // ignore
    }
    return {
      resolutionOverride: state.settings.wmSizeOverride ?? null,
      dpiOverride: state.settings.dpiOverride ?? null,
      smallestWidthDp: state.settings.smallestWidthOverrideDp ?? null,
      resolutionProbe: 'NOT_APPLICABLE',
      dpiProbe: 'NOT_APPLICABLE',
      smallestWidthProbe: 'NOT_APPLICABLE',
    };
  });

  const [prevResolution, setPrevResolution] = useState<string | null>(null);
  const [prevDpi, setPrevDpi] = useState<number | null>(null);
  const [prevSw, setPrevSw] = useState<number | null>(null);

  const [resInput, setResInput] = useState<string>(displayState.resolutionOverride ?? '');
  const [dpiInput, setDpiInput] = useState<string>(displayState.dpiOverride !== null ? String(displayState.dpiOverride) : '');
  const [swInput, setSwInput] = useState<string>(
    displayState.smallestWidthDp != null ? String(displayState.smallestWidthDp) : '',
  );
  const [resError, setResError] = useState<string | null>(null);
  const [dpiError, setDpiError] = useState<string | null>(null);
  const [swError, setSwError] = useState<string | null>(null);
  const [pending, setPending] = useState<PendingDisplayChange | null>(null);

  const detectedViewportSw = Math.min(window.innerWidth || 360, window.innerHeight || 800);
  const estimatedRealSwDp = computeSmallestWidthDp(1080, 2400, displayState.dpiOverride ?? 420);

  useEffect(() => {
    try {
      if (bankSession) {
        window.localStorage.setItem(BANK_SESSION_KEY, JSON.stringify(bankSession));
      } else {
        window.localStorage.removeItem(BANK_SESSION_KEY);
      }
    } catch {
      // ignore
    }
  }, [bankSession]);

  useEffect(() => {
    try {
      window.localStorage.setItem(DISPLAY_STATE_KEY, JSON.stringify(displayState));
    } catch {
      // ignore
    }
  }, [displayState]);

  const handleExitBank = async (expired = false) => {
    if (!bankSession) return;
    const snap = bankSession;
    setBankSession(null);
    setRemainingBankSec(0);
    await executePsevj({
      action: expired ? 'Modo Banco finalizado (temporizador)' : 'Salir de Modo Banco y restaurar ajustes',
      moduleId: 'atlas.bank_mode',
      command: 'atlas bank-mode exit',
      risk: 'Seguro',
      skipAllowlist: true,
      reversible: false,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (prev) => exitBankMode(prev, snap),
    });
  };

  useEffect(() => {
    if (!bankSession) {
      setRemainingBankSec(0);
      return;
    }
    const tick = () => {
      const sec = Math.max(0, Math.ceil((bankSession.expiresAtMs - Date.now()) / 1000));
      setRemainingBankSec(sec);
      if (sec <= 0) {
        handleExitBank(true);
      }
    };
    tick();
    const id = window.setInterval(tick, 1000);
    return () => window.clearInterval(id);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [bankSession]);

  // Auto-revert countdown if user doesn't confirm resolution, DPI or smallest width change
  useEffect(() => {
    if (!pending) return;
    if (pending.remainingSec <= 0) {
      if (pending.kind === 'resolution') {
        const prevRes = pending.prevValue as string | null;
        setDisplayState((d) => ({ ...d, resolutionOverride: prevRes, resolutionProbe: 'NOT_APPLICABLE' }));
        setState((s) => ({ ...s, settings: { ...s.settings, wmSizeOverride: prevRes } }));
        setResInput(prevRes ?? '');
      } else if (pending.kind === 'dpi') {
        const prevDpiVal = pending.prevValue as number | null;
        setDisplayState((d) => ({ ...d, dpiOverride: prevDpiVal, dpiProbe: 'NOT_APPLICABLE' }));
        setState((s) => ({ ...s, settings: { ...s.settings, dpiOverride: prevDpiVal } }));
        setDpiInput(prevDpiVal !== null ? String(prevDpiVal) : '');
      } else {
        const prevSwVal = pending.prevValue as number | null;
        const recomputedDpi = prevSwVal !== null ? computeDpiForSmallestWidth(1080, 2400, prevSwVal) : null;
        setDisplayState((d) => ({
          ...d,
          smallestWidthDp: prevSwVal,
          dpiOverride: recomputedDpi,
          smallestWidthProbe: 'NOT_APPLICABLE',
        }));
        setState((s) => ({
          ...s,
          settings: { ...s.settings, smallestWidthOverrideDp: prevSwVal, dpiOverride: recomputedDpi },
        }));
        setSwInput(prevSwVal !== null ? String(prevSwVal) : '');
      }
      setPending(null);
      pushToast('No confirmaste el cambio a tiempo. Se revirtió automáticamente.', 'warn');
      return;
    }
    const id = window.setTimeout(() => {
      setPending((p) => (p ? { ...p, remainingSec: p.remainingSec - 1 } : null));
    }, 1000);
    return () => window.clearTimeout(id);
  }, [pending, pushToast, setState]);

  const handleEnterBank = async () => {
    const { nextState, session } = enterBankMode(state, durationMin);
    setBankSession(session);
    await executePsevj({
      action: `Activar Modo Banco (${durationMin} min)`,
      moduleId: 'atlas.bank_mode',
      command: `atlas bank-mode enter --minutes ${durationMin}`,
      risk: 'Seguro',
      skipAllowlist: true,
      reversible: false,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: () => nextState,
    });
  };

  const applyResolutionTarget = (normalized: string | null) => {
    setResError(null);
    const currentRes = displayState.resolutionOverride;
    setPrevResolution(currentRes);
    setDisplayState((d) => applyResolutionOnly(d, normalized));
    setState((s) => ({ ...s, settings: { ...s.settings, wmSizeOverride: normalized } }));
    setResInput(normalized ?? '');
    setPending({
      kind: 'resolution',
      prevValue: currentRes,
      nextValue: normalized,
      remainingSec: DISPLAY_CONFIRM_TIMEOUT_SEC,
    });
  };

  const handlePreviewAndApplyRes = () => {
    const check = parseAndValidateResolution(resInput);
    if (!check.valid) {
      setResError(check.reason);
      return;
    }
    applyResolutionTarget(check.normalized);
  };

  const applyDpiTarget = (normalized: number | null) => {
    setDpiError(null);
    const currentDpi = displayState.dpiOverride;
    setPrevDpi(currentDpi);
    setDisplayState((d) => applyDpiOnly(d, normalized));
    setState((s) => ({ ...s, settings: { ...s.settings, dpiOverride: normalized } }));
    setDpiInput(normalized !== null ? String(normalized) : '');
    setPending({
      kind: 'dpi',
      prevValue: currentDpi,
      nextValue: normalized,
      remainingSec: DISPLAY_CONFIRM_TIMEOUT_SEC,
    });
  };

  const handlePreviewAndApplyDpi = () => {
    const check = parseAndValidateDpi(dpiInput);
    if (!check.valid) {
      setDpiError(check.reason);
      return;
    }
    applyDpiTarget(check.normalized);
  };

  const applySmallestWidthTarget = (normalizedSw: number | null) => {
    setSwError(null);
    const currentSw = displayState.smallestWidthDp ?? null;
    setPrevSw(currentSw);
    const targetDpi = normalizedSw !== null ? computeDpiForSmallestWidth(1080, 2400, normalizedSw) : null;
    setDisplayState((d) => applySmallestWidthOnly(d, normalizedSw, targetDpi));
    setState((s) => ({
      ...s,
      settings: {
        ...s.settings,
        smallestWidthOverrideDp: normalizedSw,
        dpiOverride: targetDpi,
      },
    }));
    setSwInput(normalizedSw !== null ? String(normalizedSw) : '');
    setDpiInput(targetDpi !== null ? String(targetDpi) : '');
    setPending({
      kind: 'smallestWidth',
      prevValue: currentSw,
      nextValue: normalizedSw,
      remainingSec: DISPLAY_CONFIRM_TIMEOUT_SEC,
    });
  };

  const handlePreviewAndApplySw = () => {
    const check = parseAndValidateSmallestWidth(swInput);
    if (!check.valid) {
      setSwError(check.reason);
      return;
    }
    applySmallestWidthTarget(check.normalized);
  };

  const handleRestoreResolutionFactory = async () => {
    const before = displayState.resolutionOverride;
    setPrevResolution(before);
    setDisplayState((d) => ({ ...d, resolutionOverride: null, resolutionProbe: 'APPLIED_NO_PROBE' }));
    setResInput('');
    setPending(null);
    await executePsevj({
      action: 'Restaurar resolución de fábrica (sin tocar DPI)',
      moduleId: 'atlas.display_resolution',
      command: 'wm size reset',
      risk: 'Normal',
      requiresUid2000: false,
      keyPath: 'settings.wmSizeOverride',
      beforeValue: before,
      afterValue: null,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({ ...s, settings: { ...s.settings, wmSizeOverride: null } }),
    });
  };

  const handleRestoreDpiFactory = async () => {
    const before = displayState.dpiOverride;
    setPrevDpi(before);
    setDisplayState((d) => ({ ...d, dpiOverride: null, dpiProbe: 'APPLIED_NO_PROBE' }));
    setDpiInput('');
    setPending(null);
    await executePsevj({
      action: 'Restaurar tamaño de pantalla (DPI) de fábrica (sin tocar resolución)',
      moduleId: 'atlas.display_dpi',
      command: 'wm density reset',
      risk: 'Normal',
      requiresUid2000: false,
      keyPath: 'settings.dpiOverride',
      beforeValue: before,
      afterValue: null,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({ ...s, settings: { ...s.settings, dpiOverride: null } }),
    });
  };

  const handleRestoreSwFactory = async () => {
    const beforeSw = displayState.smallestWidthDp ?? null;
    setPrevSw(beforeSw);
    setDisplayState((d) => applySmallestWidthOnly(d, null, null));
    setSwInput('');
    setDpiInput('');
    setPending(null);
    await executePsevj({
      action: 'Restaurar ancho mínimo (sw dp) de fábrica',
      moduleId: 'atlas.display_sw',
      command: 'wm density reset',
      risk: 'Normal',
      requiresUid2000: false,
      keyPath: 'settings.smallestWidthOverrideDp',
      beforeValue: beforeSw,
      afterValue: null,
      probeStatus: 'APPLIED_NO_PROBE',
      apply: (s) => ({
        ...s,
        settings: { ...s.settings, smallestWidthOverrideDp: null, dpiOverride: null },
      }),
    });
  };

  const handleConfirmPending = async () => {
    if (!pending) return;
    const item = pending;
    setPending(null);
    if (item.kind === 'resolution') {
      const nextVal = item.nextValue as string | null;
      await executePsevj({
        action: nextVal ? `Vista previa resolución ${nextVal} (solo en Android)` : 'Resolución nativa (solo en Android)',
        moduleId: 'atlas.display_resolution',
        command: nextVal ? `wm size ${nextVal}` : 'wm size reset',
        risk: 'Normal',
        requiresUid2000: false,
        keyPath: 'settings.wmSizeOverride',
        beforeValue: item.prevValue,
        afterValue: nextVal,
        probeStatus: 'APPLIED_NO_PROBE',
        apply: (s) => ({ ...s, settings: { ...s.settings, wmSizeOverride: nextVal } }),
      });
    } else if (item.kind === 'dpi') {
      const nextDpi = item.nextValue as number | null;
      await executePsevj({
        action: nextDpi !== null ? `Vista previa tamaño de pantalla ${nextDpi} DPI (solo en Android)` : 'Tamaño de pantalla nativo (solo en Android)',
        moduleId: 'atlas.display_dpi',
        command: nextDpi !== null ? `wm density ${nextDpi}` : 'wm density reset',
        risk: 'Normal',
        requiresUid2000: false,
        keyPath: 'settings.dpiOverride',
        beforeValue: item.prevValue,
        afterValue: nextDpi,
        probeStatus: 'APPLIED_NO_PROBE',
        apply: (s) => ({ ...s, settings: { ...s.settings, dpiOverride: nextDpi } }),
      });
    } else {
      const nextSw = item.nextValue as number | null;
      const mappedDpi = nextSw !== null ? computeDpiForSmallestWidth(1080, 2400, nextSw) : null;
      await executePsevj({
        action: nextSw !== null ? `Vista previa ancho mínimo ${nextSw} dp (DPI ${mappedDpi})` : 'Ancho mínimo nativo (sw dp)',
        moduleId: 'atlas.display_sw',
        command: mappedDpi !== null ? `wm density ${mappedDpi}` : 'wm density reset',
        risk: 'Normal',
        requiresUid2000: false,
        keyPath: 'settings.smallestWidthOverrideDp',
        beforeValue: item.prevValue,
        afterValue: nextSw,
        probeStatus: 'APPLIED_NO_PROBE',
        apply: (s) => ({
          ...s,
          settings: { ...s.settings, smallestWidthOverrideDp: nextSw, dpiOverride: mappedDpi },
        }),
      });
    }
  };

  const handleRevertPending = () => {
    if (!pending) return;
    setPending((p) => (p ? { ...p, remainingSec: 0 } : null));
  };

  const formatTimer = (sec: number) => {
    const m = Math.floor(sec / 60);
    const s = sec % 60;
    return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  };

  const showBank = mode === 'all' || mode === 'bank';
  const showDisplay = mode === 'all' || mode === 'display';

  return (
    <div className="space-y-5">
      {/* 1. Modo Banco temporal (NO toca resolución ni DPI) */}
      {showBank && (
        <div className="ac-card-expressive p-6 space-y-4">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-[14px] bg-[var(--ac-ok-soft)] flex items-center justify-center shrink-0">
                <ShieldCheck className="w-5 h-5 text-[var(--ac-ok)]" />
              </div>
              <div>
                <h3 className="font-display text-lg font-semibold text-[var(--ac-ink)]">Modo Banco temporal</h3>
                <p className="text-xs text-[var(--ac-ink-muted)] leading-snug">
                  {isBeginner
                    ? 'Pausa ventanas flotantes y ayudas mientras usas apps de banco. Jamás cambia resolución ni tamaño de pantalla.'
                    : 'Suspende overlays/HUD, accesibilidad invasiva, rendimiento fijo y DND con copia previa. Jamás altera resolución ni DPI.'}
                </p>
              </div>
            </div>

            {bankSession && (
              <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-[var(--ac-ok-soft)] border border-[var(--ac-ok)] text-[var(--ac-ok)] text-xs font-mono-tabular font-semibold">
                <Timer className="w-3.5 h-3.5" />
                {formatTimer(remainingBankSec)}
              </span>
            )}
          </div>

          {!bankSession ? (
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-1.5 p-1 ac-surface-muted">
                {BANK_MODE_DURATIONS_MIN.map((m) => (
                  <button
                    key={m}
                    type="button"
                    onClick={() => setDurationMin(m)}
                    className={`px-3 py-1.5 text-xs font-semibold rounded-[10px] min-h-[36px] ac-focus ${
                      durationMin === m
                        ? 'bg-[var(--ac-accent)] text-[var(--ac-accent-ink)]'
                        : 'text-[var(--ac-ink-muted)] hover:text-[var(--ac-ink)]'
                    }`}
                  >
                    {m} min
                  </button>
                ))}
              </div>

              <button
                type="button"
                onClick={handleEnterBank}
                className="ac-btn-gradient px-5 py-2.5 text-xs font-bold min-h-[42px] ac-focus"
              >
                Activar Modo Banco ({durationMin} min)
              </button>
            </div>
          ) : (
            <div className="p-4 rounded-[16px] bg-[var(--ac-surface-2)] border border-[var(--ac-ok)]/50 flex flex-wrap items-center justify-between gap-3">
              <p className="text-xs text-[var(--ac-ink)] leading-snug max-w-xl">
                Modo Banco activo: tus ventanas flotantes y ajustes sensibles están en pausa temporal. Al terminar el tiempo o pulsar salir, todo volverá a como estaba.
              </p>
              <button
                type="button"
                onClick={() => handleExitBank(false)}
                className="ac-btn-secondary px-4 py-2 text-xs font-semibold min-h-[40px] ac-focus"
              >
                Salir y restaurar
              </button>
            </div>
          )}
        </div>
      )}

      {/* Confirmation bar for independent resolution/DPI change */}
      {showDisplay && pending && (
        <div
          className="p-4 rounded-[18px] border border-[var(--ac-warn)] bg-[var(--ac-warn-soft)] flex flex-wrap items-center justify-between gap-3"
          role="alert"
        >
          <p className="text-xs text-[var(--ac-ink)] leading-snug">
            ¿Mantener cambio de{' '}
            <strong>
              {pending.kind === 'resolution'
                ? 'resolución'
                : pending.kind === 'dpi'
                  ? 'tamaño de pantalla (DPI)'
                  : 'ancho mínimo (sw dp)'}
            </strong>{' '}
            a <strong>{pending.nextValue ?? 'nativo'}</strong>? Si no confirmas, se revierte en{' '}
            <span className="font-mono-tabular font-bold">{pending.remainingSec} s</span>. (Vista previa web: cambio real solo en Android).
          </p>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={handleRevertPending}
              className="ac-btn-secondary px-3 py-1.5 text-xs font-semibold min-h-[36px] ac-focus"
            >
              Revertir ahora
            </button>
            <button
              type="button"
              onClick={handleConfirmPending}
              className="ac-btn-gradient px-3.5 py-1.5 text-xs font-bold min-h-[36px] ac-focus"
            >
              Confirmar
            </button>
          </div>
        </div>
      )}

      {/* 2. Resolución y DPI independientes */}
      {showDisplay && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {/* Resolución independiente */}
          <div className="ac-card-expressive p-5 space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2.5">
                <Monitor className="w-4 h-4 text-[var(--ac-accent)] shrink-0" />
                <h3 className="font-display text-base font-semibold">Resolución independiente</h3>
              </div>
              <span className="text-[11px] font-mono-tabular text-[var(--ac-ink-muted)]">
                {displayState.resolutionOverride ?? 'Nativa'}
              </span>
            </div>
            <div className="px-3 py-2 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] text-[11px] space-y-0.5">
              <p className="font-semibold text-[var(--ac-ok)]">
                Aplicado ahora: Solo en Android (sin lectura nativa en navegador)
              </p>
              <p className="text-[var(--ac-ink-muted)]">
                Seleccionado (vista previa): <strong className="text-[var(--ac-ink)]">{displayState.resolutionOverride ?? 'De fábrica'}</strong>
              </p>
            </div>
            <p className="text-xs text-[var(--ac-ink-muted)] leading-snug">
              Sube o baja la resolución sin modificar el tamaño de letras ni iconos (DPI). En el navegador funciona solo como vista previa honesta.
            </p>

            {/* Presets de resolución segura del dispositivo */}
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-1.5">
              {DEVICE_RESOLUTION_PRESETS.map((preset) => {
                const selected = displayState.resolutionOverride === preset.resolution;
                return (
                  <button
                    key={preset.id}
                    type="button"
                    onClick={() => applyResolutionTarget(preset.resolution)}
                    className={`px-2.5 py-2 text-[11px] font-semibold rounded-[12px] border text-left transition-colors ac-focus ${
                      selected
                        ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                        : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink)]'
                    }`}
                  >
                    {isBeginner ? preset.plainLabel : preset.label}
                  </button>
                );
              })}
            </div>

            <div className="flex gap-2">
              <input
                type="text"
                value={resInput}
                onChange={(e) => setResInput(e.target.value)}
                placeholder="Ej. 720x1600 o reset"
                aria-label="Resolución segura"
                className="flex-1 px-3 py-2 text-xs rounded-[12px] border border-[var(--ac-border)] bg-[var(--ac-bg)] text-[var(--ac-ink)] ac-focus"
              />
              <button
                type="button"
                onClick={handlePreviewAndApplyRes}
                className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold min-h-[38px] ac-focus"
              >
                Vista previa
              </button>
            </div>
            {resError && <p className="text-[11px] text-[var(--ac-danger)]">{resError}</p>}

            <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-[var(--ac-border)]">
              <span className="text-[11px] text-[var(--ac-ink-muted)]">
                {displayState.resolutionProbe === 'APPLIED_NO_PROBE'
                  ? 'Solo en Android · Vista previa guardada'
                  : 'Resolución sin cambios'}
              </span>
              <div className="flex items-center gap-2">
                {prevResolution !== displayState.resolutionOverride && (
                  <button
                    type="button"
                    onClick={() => applyResolutionTarget(prevResolution)}
                    className="ac-btn-secondary px-2.5 py-1 text-[11px] font-medium inline-flex items-center gap-1 ac-focus"
                  >
                    <RotateCcw className="w-3 h-3" />
                    Restaurar anterior
                  </button>
                )}
                {displayState.resolutionOverride !== null && (
                  <button
                    type="button"
                    onClick={handleRestoreResolutionFactory}
                    className="ac-btn-secondary px-2.5 py-1 text-[11px] font-medium ac-focus"
                  >
                    Restaurar de fábrica
                  </button>
                )}
              </div>
            </div>
          </div>

          {/* DPI independiente */}
          <div className="ac-card-expressive p-5 space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2.5">
                <Type className="w-4 h-4 text-[var(--ac-accent-secondary,var(--ac-ok))] shrink-0" />
                <h3 className="font-display text-base font-semibold">Tamaño de pantalla (DPI)</h3>
              </div>
              <span className="text-[11px] font-mono-tabular text-[var(--ac-ink-muted)]">
                {displayState.dpiOverride !== null ? `${displayState.dpiOverride} DPI` : 'Nativo'}
              </span>
            </div>
            <div className="px-3 py-2 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] text-[11px] space-y-0.5">
              <p className="font-semibold text-[var(--ac-ok)]">
                Aplicado ahora: Solo en Android (sin lectura nativa en navegador)
              </p>
              <p className="text-[var(--ac-ink-muted)]">
                Seleccionado (vista previa): <strong className="text-[var(--ac-ink)]">{displayState.dpiOverride !== null ? `${displayState.dpiOverride} dpi` : 'De fábrica'}</strong>
              </p>
            </div>
            <p className="text-xs text-[var(--ac-ink-muted)] leading-snug">
              Solo en Android cambia la densidad real. Cambiar el tamaño (DPI) jamás altera la resolución ni Modo Banco.
            </p>
            <div className="flex gap-2">
              <input
                type="text"
                value={dpiInput}
                onChange={(e) => setDpiInput(e.target.value)}
                placeholder="160–640 o reset"
                aria-label="DPI seguro"
                className="flex-1 px-3 py-2 text-xs rounded-[12px] border border-[var(--ac-border)] bg-[var(--ac-bg)] text-[var(--ac-ink)] ac-focus"
              />
              <button
                type="button"
                onClick={handlePreviewAndApplyDpi}
                className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold min-h-[38px] ac-focus"
              >
                Vista previa
              </button>
            </div>
            {dpiError && <p className="text-[11px] text-[var(--ac-danger)]">{dpiError}</p>}

            <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-[var(--ac-border)]">
              <span className="text-[11px] text-[var(--ac-ink-muted)]">
                {displayState.dpiProbe === 'APPLIED_NO_PROBE'
                  ? 'Solo en Android · Vista previa guardada'
                  : 'Tamaño sin cambios'}
              </span>
              <div className="flex items-center gap-2">
                {prevDpi !== displayState.dpiOverride && (
                  <button
                    type="button"
                    onClick={() => applyDpiTarget(prevDpi)}
                    className="ac-btn-secondary px-2.5 py-1 text-[11px] font-medium inline-flex items-center gap-1 ac-focus"
                  >
                    <RotateCcw className="w-3 h-3" />
                    Restaurar anterior
                  </button>
                )}
                {displayState.dpiOverride !== null && (
                  <button
                    type="button"
                    onClick={handleRestoreDpiFactory}
                    className="ac-btn-secondary px-2.5 py-1 text-[11px] font-medium ac-focus"
                  >
                    Restaurar de fábrica
                  </button>
                )}
              </div>
            </div>
          </div>
        </div>
      )}

      {/* 3. Ancho mínimo (smallest width / sw dp) */}
      {showDisplay && (
        <div className="ac-card-expressive p-5 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2.5">
              <Monitor className="w-4 h-4 text-[var(--ac-accent)] shrink-0" />
              <h3 className="font-display text-base font-semibold">Ancho mínimo (Smallest Width · sw dp)</h3>
            </div>
            <span className="text-[11px] font-mono-tabular text-[var(--ac-ink-muted)]">
              {displayState.smallestWidthDp != null
                ? `${displayState.smallestWidthDp} dp`
                : `Viewport actual: ${detectedViewportSw} dp · Est. móvil: ${estimatedRealSwDp} dp`}
            </span>
          </div>

          <div className="px-3 py-2 rounded-[12px] bg-[var(--ac-surface-2)] border border-[var(--ac-border)] text-[11px] space-y-0.5">
            <p className="font-semibold text-[var(--ac-ok)]">
              Aplicado ahora: Solo en Android (en navegador se muestra ancho CSS de ventana: {detectedViewportSw} dp)
            </p>
            <p className="text-[var(--ac-ink-muted)]">
              Objetivo seleccionado:{' '}
              <strong className="text-[var(--ac-ink)]">
                {displayState.smallestWidthDp != null
                  ? `${displayState.smallestWidthDp} dp (equivale aprox. a ${computeDpiForSmallestWidth(1080, 2400, displayState.smallestWidthDp)} DPI en 1080p)`
                  : 'Por defecto del teléfono'}
              </strong>
            </p>
          </div>

          <p className="text-xs text-[var(--ac-ink-muted)] leading-snug">
            Controla cuántos dp horizontales ven las aplicaciones (como en Opciones de desarrollador → Ancho más pequeño). Reinicia las apps abiertas tras cambiar <span className="font-mono-tabular">sw dp</span> para que recalculen su diseño sin cortes.
          </p>

          <div className="flex flex-wrap gap-1.5">
            {SMALLEST_WIDTH_PRESETS.map((presetSw) => {
              const selected = displayState.smallestWidthDp === presetSw;
              return (
                <button
                  key={presetSw}
                  type="button"
                  onClick={() => applySmallestWidthTarget(presetSw)}
                  className={`px-3 py-1.5 text-xs font-semibold rounded-[12px] border min-h-[36px] ac-focus ${
                    selected
                      ? 'border-[var(--ac-accent)] bg-[var(--ac-accent-soft)] text-[var(--ac-accent)]'
                      : 'border-[var(--ac-border)] bg-[var(--ac-surface-2)] text-[var(--ac-ink)]'
                  }`}
                >
                  {presetSw} dp
                </button>
              );
            })}
          </div>

          <div className="flex gap-2">
            <input
              type="text"
              value={swInput}
              onChange={(e) => setSwInput(e.target.value)}
              placeholder="320–720 dp o reset"
              aria-label="Ancho mínimo sw dp"
              className="flex-1 px-3 py-2 text-xs rounded-[12px] border border-[var(--ac-border)] bg-[var(--ac-bg)] text-[var(--ac-ink)] ac-focus"
            />
            <button
              type="button"
              onClick={handlePreviewAndApplySw}
              className="ac-btn-secondary px-3.5 py-2 text-xs font-semibold min-h-[38px] ac-focus"
            >
              Aplicar sw dp
            </button>
          </div>
          {swError && <p className="text-[11px] text-[var(--ac-danger)]">{swError}</p>}

          <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-[var(--ac-border)]">
            <span className="text-[11px] text-[var(--ac-warn)]">
              Aviso: reinicia apps en memoria tras aplicar si notas iconos o barras reescaladas.
            </span>
            <div className="flex items-center gap-2">
              {prevSw !== (displayState.smallestWidthDp ?? null) && (
                <button
                  type="button"
                  onClick={() => applySmallestWidthTarget(prevSw)}
                  className="ac-btn-secondary px-2.5 py-1 text-[11px] font-medium inline-flex items-center gap-1 ac-focus"
                >
                  <RotateCcw className="w-3 h-3" />
                  Restaurar anterior
                </button>
              )}
              {displayState.smallestWidthDp != null && (
                <button
                  type="button"
                  onClick={handleRestoreSwFactory}
                  className="ac-btn-secondary px-2.5 py-1 text-[11px] font-medium ac-focus"
                >
                  Restaurar sw dp de fábrica
                </button>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
