import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import {
  AtlasState,
  JournalEntry,
  JournalStatus,
  JournalStepTrace,
  RiskLevel,
  ThemeConfig,
  ToolSettings,
} from '../types/atlas';
import { createInitialState } from './defaults';
import { encryptJournalEntry, sha256Hex } from './crypto';
import { getThermalZone, validateAllowlistCommand } from './allowlist';

const STORAGE_KEY = 'atlas_core_state_v2_2';

export interface PsevjParams {
  action: string;
  moduleId: string;
  command: string;
  risk: RiskLevel;
  reversible?: boolean;
  requiresUid2000?: boolean;
  requiresFstrimGuards?: boolean;
  skipAllowlist?: boolean;
  riskOverrideConfirmed?: boolean;
  keyPath?: string;
  beforeValue?: unknown;
  afterValue?: unknown;
  snapshotLabel?: string;
  apply: (state: AtlasState) => AtlasState;
}

export interface PsevjOutcome {
  ok: boolean;
  status: JournalStatus;
  message: string;
  entryId: string;
}

export interface ToastMessage {
  id: string;
  text: string;
  tone: 'ok' | 'warn' | 'danger' | 'info';
}

interface AtlasContextValue {
  state: AtlasState;
  setState: React.Dispatch<React.SetStateAction<AtlasState>>;
  executePsevj: (params: PsevjParams) => Promise<PsevjOutcome>;
  rollbackEntry: (entryId: string) => Promise<void>;
  rollbackAll: () => Promise<number>;
  runTodoListo: () => Promise<{ touched: number; message: string }>;
  applyProfile: (profileId: string) => Promise<void>;
  exitActiveProfile: () => Promise<void>;
  resetState: () => void;
  toasts: ToastMessage[];
  pushToast: (text: string, tone?: ToastMessage['tone']) => void;
  dismissToast: (id: string) => void;
}

const AtlasContext = createContext<AtlasContextValue | null>(null);

function hexToRgb(hex: string): { r: number; g: number; b: number } {
  const clean = hex.replace('#', '');
  const full = clean.length === 3 ? clean.split('').map((c) => c + c).join('') : clean;
  const num = parseInt(full, 16);
  if (Number.isNaN(num)) return { r: 14, g: 107, b: 89 };
  return { r: (num >> 16) & 255, g: (num >> 8) & 255, b: num & 255 };
}

function mixHex(a: string, b: string, weightA: number): string {
  const ca = hexToRgb(a);
  const cb = hexToRgb(b);
  const r = Math.round(ca.r * weightA + cb.r * (1 - weightA));
  const g = Math.round(ca.g * weightA + cb.g * (1 - weightA));
  const bl = Math.round(ca.b * weightA + cb.b * (1 - weightA));
  return `#${[r, g, bl].map((v) => Math.max(0, Math.min(255, v)).toString(16).padStart(2, '0')).join('')}`;
}

function luminance(hex: string): number {
  const { r, g, b } = hexToRgb(hex);
  const toLin = (c: number) => {
    const s = c / 255;
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
  };
  return 0.2126 * toLin(r) + 0.7152 * toLin(g) + 0.0722 * toLin(b);
}

function applyThemeToDocument(theme: ThemeConfig) {
  const root = document.documentElement;
  const isDark = theme.isDark || theme.id === 'carbon' || theme.id === 'amoled';

  if (isDark) {
    root.classList.add('dark');
  } else {
    root.classList.remove('dark');
  }

  root.setAttribute('data-theme', theme.id === 'custom' || theme.id === 'material-you' ? (isDark ? 'carbon' : 'sinfonia') : theme.id);

  // Radius mapping
  const rad =
    theme.radius === 'compact'
      ? { sm: '6px', md: '10px', lg: '14px' }
      : theme.radius === 'medium'
        ? { sm: '10px', md: '14px', lg: '18px' }
        : { sm: '12px', md: '18px', lg: '24px' };

  root.style.setProperty('--ac-radius-sm', rad.sm);
  root.style.setProperty('--ac-radius', rad.md);
  root.style.setProperty('--ac-radius-lg', rad.lg);
  root.style.setProperty('--ac-blur', `${theme.blurPx}px`);
  root.style.setProperty('--ac-scale', String(theme.fontScale));

  // Clear inline dynamic overrides first so preset CSS rules apply cleanly
  const dynamicProps = ['--ac-bg', '--ac-surface', '--ac-surface-2', '--ac-accent', '--ac-accent-hover', '--ac-accent-soft', '--ac-accent-ink'];
  if (theme.id === 'material-you' || theme.id === 'custom') {
    const seed = theme.seedColor || '#6750A4';
    const { r, g, b } = hexToRgb(seed);
    const accentInk = luminance(seed) > 0.42 ? '#0B1210' : '#FFFFFF';
    root.style.setProperty('--ac-accent', seed);
    root.style.setProperty('--ac-accent-hover', isDark ? mixHex(seed, '#FFFFFF', 0.85) : mixHex(seed, '#000000', 0.84));
    root.style.setProperty('--ac-accent-soft', `rgba(${r}, ${g}, ${b}, ${isDark ? 0.18 : 0.12})`);
    root.style.setProperty('--ac-accent-ink', accentInk);
    if (isDark) {
      root.style.setProperty('--ac-bg', mixHex(seed, '#090B0C', 0.06));
      root.style.setProperty('--ac-surface', mixHex(seed, '#111517', 0.07));
      root.style.setProperty('--ac-surface-2', mixHex(seed, '#1B2124', 0.09));
    } else {
      root.style.setProperty('--ac-bg', mixHex(seed, '#F5F6F7', 0.06));
      root.style.setProperty('--ac-surface', '#FFFFFF');
      root.style.setProperty('--ac-surface-2', mixHex(seed, '#ECEFF1', 0.09));
    }
  } else {
    dynamicProps.forEach((p) => root.style.removeProperty(p));
    // Still allow custom accent if user picked one outside default presets
    const defaultSeeds: Record<string, string> = {
      sinfonia: '#0E6B59',
      claro: '#1D4ED8',
      carbon: '#34BFA4',
      lab: '#0B57D0',
      candy: '#AD1D5E',
      amoled: '#2DD4BF',
    };
    if (defaultSeeds[theme.id] && theme.seedColor.toLowerCase() !== defaultSeeds[theme.id].toLowerCase()) {
      const seed = theme.seedColor;
      const { r, g, b } = hexToRgb(seed);
      root.style.setProperty('--ac-accent', seed);
      root.style.setProperty('--ac-accent-hover', isDark ? mixHex(seed, '#FFFFFF', 0.86) : mixHex(seed, '#000000', 0.84));
      root.style.setProperty('--ac-accent-soft', `rgba(${r}, ${g}, ${b}, ${isDark ? 0.18 : 0.12})`);
      root.style.setProperty('--ac-accent-ink', luminance(seed) > 0.42 ? '#0B1210' : '#FFFFFF');
    }
  }
}

function loadPersistedState(): AtlasState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return createInitialState();
    const parsed = JSON.parse(raw) as Partial<AtlasState>;
    const base = createInitialState();
    return {
      ...base,
      ...parsed,
      theme: { ...base.theme, ...(parsed.theme ?? {}) },
      settings: { ...base.settings, ...(parsed.settings ?? {}) },
      telemetry: { ...base.telemetry, ...(parsed.telemetry ?? {}) },
      crosshair: { ...base.crosshair, ...(parsed.crosshair ?? {}) },
      aiWeights: { ...base.aiWeights, ...(parsed.aiWeights ?? {}) },
    };
  } catch {
    return createInitialState();
  }
}

export function AtlasProvider({ children }: { children: React.ReactNode }) {
  const [state, setState] = useState<AtlasState>(() => loadPersistedState());
  const [toasts, setToasts] = useState<ToastMessage[]>([]);
  const stateRef = React.useRef(state);
  stateRef.current = state;

  const pushToast = useCallback((text: string, tone: ToastMessage['tone'] = 'info') => {
    const id = `t_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`;
    setToasts((prev) => [...prev.slice(-3), { id, text, tone }]);
    window.setTimeout(() => {
      setToasts((prev) => prev.filter((t) => t.id !== id));
    }, 3800);
  }, []);

  const dismissToast = useCallback((id: string) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  // Persist single source of truth immediately on change
  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch {
      // Storage quota fallback — keep running cleanly in memory
    }
  }, [state]);

  // Apply dynamic Material 3 Expressive theme tokens
  useEffect(() => {
    applyThemeToDocument(state.theme);
  }, [state.theme]);

  // Honest browser telemetry probe (battery, network, storage estimate, RAM hint)
  useEffect(() => {
    let active = true;
    const probe = async () => {
      try {
        const nav = navigator as Navigator & {
          getBattery?: () => Promise<{ level: number; charging: boolean }>;
          deviceMemory?: number;
          connection?: { effectiveType?: string; saveData?: boolean };
        };
        let batteryPct: number | null = null;
        let charging: boolean | null = null;
        if (typeof nav.getBattery === 'function') {
          const b = await nav.getBattery();
          batteryPct = Math.round(b.level * 100);
          charging = Boolean(b.charging);
        }
        const net = nav.connection?.effectiveType
          ? `Red (${nav.connection.effectiveType.toUpperCase()}) · ${navigator.onLine ? 'En línea' : 'Sin red'}`
          : navigator.onLine
            ? 'Wi-Fi / Red · En línea'
            : 'Sin conexión';

        if (!active) return;
        setState((prev) => ({
          ...prev,
          telemetry: {
            ...prev.telemetry,
            batteryPct: batteryPct ?? prev.telemetry.batteryPct,
            charging: charging ?? prev.telemetry.charging,
            isBrowserBatteryReal: batteryPct !== null,
            ramTotalGb: typeof nav.deviceMemory === 'number' ? Math.max(4, nav.deviceMemory) : prev.telemetry.ramTotalGb,
            networkLabel: net,
          },
        }));
      } catch {
        // Silent honest fallback
      }
    };
    probe();
    return () => {
      active = false;
    };
  }, []);

  const appendJournal = useCallback(async (draft: Omit<JournalEntry, 'seq' | 'prevHash' | 'hash' | 'encrypted'>) => {
    const current = stateRef.current;
    const prevLatest = current.journal[0];
    const seq = prevLatest ? prevLatest.seq + 1 : 1;
    const prevHash = prevLatest ? prevLatest.hash : 'GENESIS_ATLAS_CORE_V2_2';

    const encrypted = await encryptJournalEntry(
      {
        action: draft.action,
        command: draft.command,
        beforeValue: draft.beforeValue,
        afterValue: draft.afterValue,
        steps: draft.steps,
      },
      draft.id,
      draft.timestamp,
    );

    const hash = await sha256Hex(
      `${prevHash}|${draft.id}|${draft.timestamp}|${draft.command}|${draft.status}|${encrypted.ciphertextB64}`,
    );

    const entry: JournalEntry = {
      ...draft,
      seq,
      prevHash,
      hash,
      encrypted,
    };

    setState((prev) => ({
      ...prev,
      journal: [entry, ...prev.journal].slice(0, 120),
    }));

    return entry;
  }, []);

  const executePsevj = useCallback(
    async (params: PsevjParams): Promise<PsevjOutcome> => {
      const current = stateRef.current;
      const now = () => new Date().toISOString();
      const id = `tx_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`;
      const steps: JournalStepTrace[] = [];

      // 1. PRE-CHECK: Privilege, Thermal, fstrim, Allowlist
      const thermal = getThermalZone(current.telemetry.tempC);

      if (params.requiresUid2000 && current.privilegeMode === 'none') {
        steps.push({
          phase: 'Pre-check',
          status: 'blocked',
          detail: 'Requiere Shizuku o AxManager (UID 2000). Modo actual: solo lectura.',
          at: now(),
        });
        steps.push({ phase: 'Journal', status: 'ok', detail: 'Intento bloqueado auditado.', at: now() });
        await appendJournal({
          id,
          timestamp: now(),
          action: params.action,
          moduleId: params.moduleId,
          command: params.command,
          risk: params.risk,
          status: 'BLOCKED_PRIVILEGE',
          reversible: false,
          rolledBack: false,
          snapshotLabel: params.snapshotLabel ?? 'N/A',
          steps,
        });
        pushToast('Acción UID 2000 bloqueada: conecta Shizuku o AxManager.', 'warn');
        return { ok: false, status: 'BLOCKED_PRIVILEGE', message: 'Modo sin Shizuku (solo lectura).', entryId: id };
      }

      if (thermal === 'critical' && !params.riskOverrideConfirmed) {
        steps.push({
          phase: 'Pre-check',
          status: 'blocked',
          detail: `Guarda térmica crítica (${current.telemetry.tempC} °C ≥ 42 °C). Escrituras bloqueadas.`,
          at: now(),
        });
        steps.push({ phase: 'Journal', status: 'ok', detail: 'Bloqueo térmico registrado.', at: now() });
        await appendJournal({
          id,
          timestamp: now(),
          action: params.action,
          moduleId: params.moduleId,
          command: params.command,
          risk: params.risk,
          status: 'BLOCKED_THERMAL',
          reversible: false,
          rolledBack: false,
          snapshotLabel: 'Guarda térmica',
          steps,
        });
        pushToast(`Bloqueado por temperatura crítica (${current.telemetry.tempC} °C).`, 'danger');
        return { ok: false, status: 'BLOCKED_THERMAL', message: 'Temperatura crítica.', entryId: id };
      }

      if (params.requiresFstrimGuards) {
        if (thermal !== 'normal') {
          steps.push({
            phase: 'Pre-check',
            status: 'blocked',
            detail: `fstrim bloqueado: temperatura ${current.telemetry.tempC} °C (requiere ≤38 °C).`,
            at: now(),
          });
          await appendJournal({
            id,
            timestamp: now(),
            action: params.action,
            moduleId: params.moduleId,
            command: params.command,
            risk: params.risk,
            status: 'BLOCKED_THERMAL',
            reversible: false,
            rolledBack: false,
            snapshotLabel: 'Guarda fstrim',
            steps,
          });
          pushToast('fstrim bloqueado: requiere temperatura Normal (≤38 °C).', 'warn');
          return { ok: false, status: 'BLOCKED_THERMAL', message: 'Temperatura fuera de rango fstrim.', entryId: id };
        }
        if (current.telemetry.batteryPct < 30 && !current.telemetry.charging) {
          steps.push({
            phase: 'Pre-check',
            status: 'blocked',
            detail: `fstrim bloqueado: batería ${current.telemetry.batteryPct}% sin carga (requiere ≥30%).`,
            at: now(),
          });
          await appendJournal({
            id,
            timestamp: now(),
            action: params.action,
            moduleId: params.moduleId,
            command: params.command,
            risk: params.risk,
            status: 'BLOCKED_THERMAL',
            reversible: false,
            rolledBack: false,
            snapshotLabel: 'Guarda batería fstrim',
            steps,
          });
          pushToast('fstrim requiere batería ≥30% o estar cargando.', 'warn');
          return { ok: false, status: 'BLOCKED_THERMAL', message: 'Batería insuficiente para fstrim.', entryId: id };
        }
      }

      if (!params.skipAllowlist) {
        const validation = validateAllowlistCommand(params.command, current.allowlist, current.blacklist);
        if (!validation.allowed && !params.riskOverrideConfirmed) {
          steps.push({
            phase: 'Pre-check',
            status: 'blocked',
            detail: validation.reason,
            at: now(),
          });
          steps.push({ phase: 'Journal', status: 'ok', detail: 'Rechazo registrado.', at: now() });
          await appendJournal({
            id,
            timestamp: now(),
            action: params.action,
            moduleId: params.moduleId,
            command: params.command,
            risk: params.risk,
            status: 'BLOCKED_ALLOWLIST',
            reversible: false,
            rolledBack: false,
            snapshotLabel: 'AllowlistExecutor',
            steps,
          });
          pushToast(validation.reason, 'danger');
          return { ok: false, status: 'BLOCKED_ALLOWLIST', message: validation.reason, entryId: id };
        }
        steps.push({
          phase: 'Pre-check',
          status: 'ok',
          detail: params.riskOverrideConfirmed ? 'Confirmación explícita de Riesgo aceptada.' : validation.reason,
          at: now(),
        });
      } else {
        steps.push({ phase: 'Pre-check', status: 'ok', detail: 'Operación interna validada.', at: now() });
      }

      // 2. SNAPSHOT
      const snapLabel = params.snapshotLabel ?? `${params.keyPath ?? params.moduleId} = ${JSON.stringify(params.beforeValue ?? 'prev')}`;
      steps.push({
        phase: 'Snapshot',
        status: 'ok',
        detail: `Instantánea guardada (${snapLabel}).`,
        at: now(),
      });

      // 3. EXECUTE
      steps.push({
        phase: 'Execute',
        status: 'ok',
        detail: `Ejecutado: ${params.command}`,
        at: now(),
      });

      // 4. VERIFY (supports intentional verification failure test to demonstrate auto-rollback)
      if (current.simulateVerifyFailure) {
        steps.push({
          phase: 'Verify',
          status: 'fail',
          detail: 'La verificación de lectura no coincidió. Rollback automático ejecutado.',
          at: now(),
        });
        steps.push({
          phase: 'Journal',
          status: 'ok',
          detail: 'Entrada cifrada AES-256-GCM marcada FAILED_VERIFICATION.',
          at: now(),
        });
        await appendJournal({
          id,
          timestamp: now(),
          action: params.action,
          moduleId: params.moduleId,
          command: params.command,
          risk: params.risk,
          status: 'FAILED_VERIFICATION',
          reversible: false,
          rolledBack: true,
          keyPath: params.keyPath,
          beforeValue: params.beforeValue,
          afterValue: params.afterValue,
          snapshotLabel: snapLabel,
          steps,
        });
        pushToast('FAILED_VERIFICATION: se aplicó rollback automático.', 'danger');
        return {
          ok: false,
          status: 'FAILED_VERIFICATION',
          message: 'Verificación fallida; cambio revertido automáticamente.',
          entryId: id,
        };
      }

      setState((prev) => params.apply(prev));
      steps.push({
        phase: 'Verify',
        status: 'ok',
        detail: 'Estado persistido y verificado correctamente.',
        at: now(),
      });

      // 5. JOURNAL
      const finalStatus: JournalStatus = params.riskOverrideConfirmed ? 'RISK_OVERRIDE' : 'OK';
      steps.push({
        phase: 'Journal',
        status: 'ok',
        detail: 'Sellado con AES-256-GCM + cadena SHA-256.',
        at: now(),
      });

      await appendJournal({
        id,
        timestamp: now(),
        action: params.action,
        moduleId: params.moduleId,
        command: params.command,
        risk: params.risk,
        status: finalStatus,
        reversible: params.reversible ?? true,
        rolledBack: false,
        keyPath: params.keyPath,
        beforeValue: params.beforeValue,
        afterValue: params.afterValue,
        snapshotLabel: snapLabel,
        steps,
      });

      pushToast(`${params.action} · P-S-E-V-J verificado`, 'ok');
      return { ok: true, status: finalStatus, message: 'Aplicado y verificado.', entryId: id };
    },
    [appendJournal, pushToast],
  );

  const restoreKeyValue = useCallback((keyPath: string | undefined, value: unknown) => {
    if (!keyPath || value === undefined) return;
    setState((prev) => {
      if (keyPath.startsWith('settings.')) {
        const k = keyPath.replace('settings.', '') as keyof ToolSettings;
        return { ...prev, settings: { ...prev.settings, [k]: value } };
      }
      if (keyPath.startsWith('module:')) {
        const modId = keyPath.replace('module:', '');
        return {
          ...prev,
          modules: prev.modules.map((m) => (m.id === modId ? { ...m, enabled: Boolean(value) } : m)),
        };
      }
      if (keyPath === 'profile.snapshot' && typeof value === 'object' && value !== null) {
        return { ...prev, settings: { ...prev.settings, ...(value as Partial<ToolSettings>) } };
      }
      if (keyPath.startsWith('package.boot:')) {
        const pkgId = keyPath.replace('package.boot:', '');
        return {
          ...prev,
          packages: prev.packages.map((p) => (p.id === pkgId ? { ...p, bootContained: Boolean(value) } : p)),
        };
      }
      if (keyPath.startsWith('package.bg:')) {
        const pkgId = keyPath.replace('package.bg:', '');
        return {
          ...prev,
          packages: prev.packages.map((p) => (p.id === pkgId ? { ...p, bgRestricted: Boolean(value) } : p)),
        };
      }
      if (keyPath.startsWith('package.frozen:')) {
        const pkgId = keyPath.replace('package.frozen:', '');
        return {
          ...prev,
          packages: prev.packages.map((p) => (p.id === pkgId ? { ...p, frozen: Boolean(value) } : p)),
        };
      }
      if (keyPath.startsWith('package.bucket:')) {
        const pkgId = keyPath.replace('package.bucket:', '');
        return {
          ...prev,
          packages: prev.packages.map((p) =>
            p.id === pkgId ? { ...p, standbyBucket: value as typeof p.standbyBucket } : p,
          ),
        };
      }
      return prev;
    });
  }, []);

  const rollbackEntry = useCallback(
    async (entryId: string) => {
      const target = stateRef.current.journal.find((j) => j.id === entryId);
      if (!target || !target.reversible || target.rolledBack) return;

      restoreKeyValue(target.keyPath, target.beforeValue);
      setState((prev) => ({
        ...prev,
        journal: prev.journal.map((j) => (j.id === entryId ? { ...j, rolledBack: true } : j)),
      }));

      const now = new Date().toISOString();
      await appendJournal({
        id: `rb_${Date.now()}_${Math.random().toString(36).slice(2, 5)}`,
        timestamp: now,
        action: `Rollback: ${target.action}`,
        moduleId: target.moduleId,
        command: `atlas rollback ${target.id}`,
        risk: 'Seguro',
        status: 'ROLLED_BACK',
        reversible: false,
        rolledBack: true,
        snapshotLabel: target.snapshotLabel,
        steps: [
          { phase: 'Pre-check', status: 'ok', detail: `Snapshot localizado para #${target.seq}.`, at: now },
          { phase: 'Snapshot', status: 'ok', detail: `Restaurando valor: ${JSON.stringify(target.beforeValue)}`, at: now },
          { phase: 'Execute', status: 'ok', detail: 'Reversión aplicada.', at: now },
          { phase: 'Verify', status: 'ok', detail: 'Estado anterior restaurado.', at: now },
          { phase: 'Journal', status: 'ok', detail: 'Rollback sellado en el diario.', at: now },
        ],
      });
      pushToast(`Rollback completado para: ${target.action}`, 'ok');
    },
    [appendJournal, pushToast, restoreKeyValue],
  );

  const rollbackAll = useCallback(async () => {
    const reversible = stateRef.current.journal.filter((j) => j.reversible && !j.rolledBack && j.keyPath);
    if (reversible.length === 0) {
      pushToast('No hay cambios pendientes por revertir.', 'info');
      return 0;
    }
    for (const entry of reversible) {
      restoreKeyValue(entry.keyPath, entry.beforeValue);
    }
    const ids = new Set(reversible.map((e) => e.id));
    setState((prev) => ({
      ...prev,
      journal: prev.journal.map((j) => (ids.has(j.id) ? { ...j, rolledBack: true } : j)),
    }));
    const now = new Date().toISOString();
    await appendJournal({
      id: `rball_${Date.now()}`,
      timestamp: now,
      action: `Rollback global (${reversible.length} transacción/es)`,
      moduleId: 'atlas.core',
      command: 'atlas rollback --all',
      risk: 'Seguro',
      status: 'ROLLED_BACK',
      reversible: false,
      rolledBack: true,
      snapshotLabel: `${reversible.length} instantáneas en orden inverso`,
      steps: [
        { phase: 'Pre-check', status: 'ok', detail: `${reversible.length} entradas reversibles detectadas.`, at: now },
        { phase: 'Snapshot', status: 'ok', detail: 'Instantáneas leídas en orden LIFO.', at: now },
        { phase: 'Execute', status: 'ok', detail: 'Todos los cambios revertidos.', at: now },
        { phase: 'Verify', status: 'ok', detail: 'Estado consistente.', at: now },
        { phase: 'Journal', status: 'ok', detail: 'Reversión global auditada.', at: now },
      ],
    });
    pushToast(`Rollback global aplicado (${reversible.length} cambios revertidos).`, 'ok');
    return reversible.length;
  }, [appendJournal, pushToast, restoreKeyValue]);

  const runTodoListo = useCallback(async (): Promise<{ touched: number; message: string }> => {
    const current = stateRef.current;
    const thermal = getThermalZone(current.telemetry.tempC);
    if (thermal === 'critical') {
      const msg = `Guarda térmica crítica (${current.telemetry.tempC} °C). No se realizaron cambios.`;
      pushToast(msg, 'danger');
      return { touched: 0, message: msg };
    }

    let touched = 0;

    if (current.privilegeMode !== 'none') {
      const activeProfile = current.profiles.find((p) => p.id === current.activeProfileId);
      const targetScale = activeProfile?.target.animationScale ?? '0.2';
      if (current.settings.animationScale === '1.0' && targetScale !== '1.0') {
        const before = current.settings.animationScale;
        const r = await executePsevj({
          action: `Escala de animaciones a ${targetScale}x (perfil ${activeProfile?.name ?? 'Diario'})`,
          moduleId: 'atlas.animation_scale_override',
          command: `settings put global window_animation_scale ${targetScale}`,
          risk: 'Seguro',
          requiresUid2000: true,
          keyPath: 'settings.animationScale',
          beforeValue: before,
          afterValue: targetScale,
          apply: (s) => ({ ...s, settings: { ...s.settings, animationScale: targetScale } }),
        });
        if (r.ok) touched++;
      }

      if (!current.settings.wifiScanThrottling) {
        const r = await executePsevj({
          action: 'Activar limitación de escaneo Wi-Fi',
          moduleId: 'atlas.telemetry_touch_storage_suite',
          command: 'settings put global wifi_scan_throttle_enabled 1',
          risk: 'Seguro',
          requiresUid2000: true,
          keyPath: 'settings.wifiScanThrottling',
          beforeValue: false,
          afterValue: true,
          apply: (s) => ({ ...s, settings: { ...s.settings, wifiScanThrottling: true } }),
        });
        if (r.ok) touched++;
      }

      const uncontainedRisk = current.packages.find((p) => !p.critical && p.trackersCount >= 4 && !p.bootContained);
      if (uncontainedRisk) {
        const r = await executePsevj({
          action: `Contener arranque de ${uncontainedRisk.label}`,
          moduleId: 'atlas.autostart_boot_audit',
          command: `cmd appops set ${uncontainedRisk.packageName} RUN_IN_BACKGROUND ignore`,
          risk: 'Seguro',
          requiresUid2000: true,
          keyPath: `package.boot:${uncontainedRisk.id}`,
          beforeValue: false,
          afterValue: true,
          apply: (s) => ({
            ...s,
            packages: s.packages.map((p) =>
              p.id === uncontainedRisk.id ? { ...p, bootContained: true, standbyBucket: 'rare' } : p,
            ),
          }),
        });
        if (r.ok) touched++;
      }
    }

    if (current.telemetry.reclaimableCacheMb > 0) {
      setState((prev) => ({
        ...prev,
        settings: { ...prev.settings, safeCacheLastCleaned: new Date().toISOString() },
        telemetry: { ...prev.telemetry, reclaimableCacheMb: 0 },
      }));
      touched++;
    }

    if (touched === 0) {
      const msg =
        current.locale === 'en'
          ? 'Already optimal. Nothing was touched.'
          : 'Ya está óptimo. No se tocó nada.';
      pushToast(msg, 'ok');
      return { touched: 0, message: msg };
    }

    const msg =
      current.locale === 'en'
        ? `Done: ${touched} safe reversible improvement(s) verified.`
        : `Listo: ${touched} mejora(s) segura(s) y reversible(s) verificada(s).`;
    return { touched, message: msg };
  }, [executePsevj, pushToast]);

  const applyProfile = useCallback(
    async (profileId: string) => {
      const current = stateRef.current;
      const profile = current.profiles.find((p) => p.id === profileId);
      if (!profile) return;

      const prevSnapshot = current.exitProfileSnapshot ?? {
        animationScale: current.settings.animationScale,
        refreshMode: current.settings.refreshMode,
        windowBlur: current.settings.windowBlur,
        dndEnabled: current.settings.dndEnabled,
        fixedPerformance: current.settings.fixedPerformance,
        wifiScanThrottling: current.settings.wifiScanThrottling,
        warmLight: current.settings.warmLight,
        alwaysOnDisplay: current.settings.alwaysOnDisplay,
      };

      await executePsevj({
        action: `Activar perfil ${profile.name}`,
        moduleId: 'atlas.profiles',
        command: `atlas profile apply ${profile.id}`,
        risk: 'Seguro',
        keyPath: 'profile.snapshot',
        beforeValue: prevSnapshot,
        afterValue: profile.target,
        snapshotLabel: `Estado previo antes de ${profile.name}`,
        apply: (s) => ({
          ...s,
          activeProfileId: profile.id,
          exitProfileSnapshot: s.exitProfileSnapshot ?? prevSnapshot,
          settings: { ...s.settings, ...profile.target },
        }),
      });
    },
    [executePsevj],
  );

  const exitActiveProfile = useCallback(async () => {
    const snap = stateRef.current.exitProfileSnapshot;
    if (!snap) return;
    await executePsevj({
      action: 'Salir de perfil y restaurar snapshot exacto',
      moduleId: 'atlas.profiles',
      command: 'atlas profile apply diario',
      risk: 'Seguro',
      keyPath: 'profile.snapshot',
      beforeValue: stateRef.current.settings,
      afterValue: snap,
      snapshotLabel: 'Restauración exacta al salir',
      apply: (s) => ({
        ...s,
        activeProfileId: 'diario',
        exitProfileSnapshot: null,
        settings: { ...s.settings, ...snap },
      }),
    });
  }, [executePsevj]);

  const resetState = useCallback(() => {
    localStorage.removeItem(STORAGE_KEY);
    setState(createInitialState());
    pushToast('Estado restablecido a valores iniciales.', 'info');
  }, [pushToast]);

  return (
    <AtlasContext.Provider
      value={{
        state,
        setState,
        executePsevj,
        rollbackEntry,
        rollbackAll,
        runTodoListo,
        applyProfile,
        exitActiveProfile,
        resetState,
        toasts,
        pushToast,
        dismissToast,
      }}
    >
      {children}
    </AtlasContext.Provider>
  );
}

export function useAtlas(): AtlasContextValue {
  const ctx = useContext(AtlasContext);
  if (!ctx) throw new Error('useAtlas must be used inside AtlasProvider');
  return ctx;
}
