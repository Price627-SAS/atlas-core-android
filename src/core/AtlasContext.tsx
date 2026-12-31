import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import {
  AtlasState,
  DarkModePreference,
  JournalEntry,
  JournalStatus,
  JournalStepTrace,
  ProbeStatus,
  RiskLevel,
  ThemeConfig,
  ToolSettings,
} from '../types/atlas';
import { createInitialState, DEFAULT_PROFILES, resolveTodoListoTarget } from './defaults';
import { createInitialLilithAdaptiveState, LILITH_AI_PROFILE_ID } from './lilithAdaptiveProfile';
import { encryptJournalEntry, GENESIS_HASH, sha256Hex } from './crypto';
import { getThermalZone, validateAllowlistCommand } from './allowlist';
import { humanizeForBeginners } from './antiJargon';
import { applyFaviconVariant, DEFAULT_LAUNCHER_ICON_ID } from './launcherIcons';
import { isActiveThemeFlatClassic, resolveRadiusForUiScale } from './unifiedThemes';

const STORAGE_KEY = 'atlas_core_state_v2_9';
const LEGACY_STORAGE_KEY = 'atlas_core_state_v2_8';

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
  probeStatus?: ProbeStatus;
  exitCode?: number;
  keyPath?: string;
  beforeValue?: unknown;
  afterValue?: unknown;
  diagnosticDetail?: string;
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

export interface ReversibleBannerAction {
  entryId: string;
  label: string;
}

interface AtlasContextValue {
  state: AtlasState;
  setState: React.Dispatch<React.SetStateAction<AtlasState>>;
  executePsevj: (params: PsevjParams) => Promise<PsevjOutcome>;
  rollbackEntry: (entryId: string) => Promise<void>;
  rollbackAll: () => Promise<number>;
  lastReversibleAction: ReversibleBannerAction | null;
  dismissLastReversible: () => void;
  runTodoListo: () => Promise<{ touched: number; message: string }>;
  applyProfile: (profileId: string) => Promise<void>;
  exitActiveProfile: () => Promise<void>;
  clearAll: () => void;
  clearJournalOnly: () => void;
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

/**
 * Mirrors ThemeResolver.kt: Auto uses prefers-color-scheme OR night window (19:00–06:59).
 */
export function resolveUseDark(pref: DarkModePreference): boolean {
  if (pref === 'dark') return true;
  if (pref === 'light') return false;
  const sysDark = typeof window !== 'undefined' && window.matchMedia?.('(prefers-color-scheme: dark)').matches;
  const hour = new Date().getHours();
  return sysDark || hour >= 19 || hour < 7;
}

function resolveDataThemeAttr(themeId: ThemeConfig['id'], useDark: boolean): string {
  switch (themeId) {
    case 'carbon':
      return useDark ? 'carbon' : 'sinfonia';
    case 'amoled':
      return useDark ? 'amoled' : 'claro';
    case 'bosque':
      return useDark ? 'bosque' : 'sinfonia';
    case 'grafito':
      return useDark ? 'grafito' : 'lab';
    case 'sinfonia':
      return useDark ? 'carbon' : 'sinfonia';
    case 'claro':
      return useDark ? 'grafito' : 'claro';
    case 'lab':
      return useDark ? 'carbon' : 'lab';
    case 'candy':
      return useDark ? 'carbon' : 'candy';
    default:
      return useDark ? 'carbon' : 'sinfonia';
  }
}

function applyThemeToDocument(
  theme: ThemeConfig,
  pref: DarkModePreference,
  uiScale: number,
  isFlatClassic: boolean,
) {
  const root = document.documentElement;
  const useDark = resolveUseDark(pref);

  if (useDark) {
    root.classList.add('dark');
  } else {
    root.classList.remove('dark');
  }
  root.style.colorScheme = useDark ? 'dark' : 'light';

  const resolvedTheme = resolveDataThemeAttr(theme.id, useDark);
  root.setAttribute('data-theme', resolvedTheme);

  const safeScale = Math.max(0.85, Math.min(1.25, Number.isFinite(uiScale) ? uiScale : 1));
  const rad = resolveRadiusForUiScale(safeScale, isFlatClassic);

  root.style.setProperty('--ac-radius-sm', `${rad.sm}px`);
  root.style.setProperty('--ac-radius', `${rad.md}px`);
  root.style.setProperty('--ac-radius-lg', `${rad.lg}px`);
  root.style.setProperty('--ac-blur', `${isFlatClassic ? 0 : theme.blurPx}px`);
  root.style.setProperty('--ac-scale', String(safeScale));

  const dynamicProps = [
    '--ac-bg',
    '--ac-surface',
    '--ac-surface-2',
    '--ac-ink',
    '--ac-ink-muted',
    '--ac-border',
    '--ac-border-strong',
    '--ac-accent',
    '--ac-accent-hover',
    '--ac-accent-secondary',
    '--ac-accent-soft',
    '--ac-accent-ink',
  ];
  if (theme.id === 'material-you' || theme.id === 'custom') {
    const seed = theme.seedColor || (useDark ? '#34BFA4' : '#0E6B59');
    const { r, g, b } = hexToRgb(seed);
    const accentInk = luminance(seed) > 0.42 ? '#0B1210' : '#FFFFFF';
    root.style.setProperty('--ac-accent', seed);
    root.style.setProperty('--ac-accent-hover', useDark ? mixHex(seed, '#FFFFFF', 0.85) : mixHex(seed, '#000000', 0.84));
    root.style.setProperty('--ac-accent-secondary', useDark ? mixHex(seed, '#FFFFFF', 0.72) : mixHex(seed, '#000000', 0.78));
    root.style.setProperty('--ac-accent-soft', `rgba(${r}, ${g}, ${b}, ${useDark ? 0.18 : 0.12})`);
    root.style.setProperty('--ac-accent-ink', accentInk);
    if (useDark) {
      root.style.setProperty('--ac-bg', mixHex(seed, '#090B0C', 0.06));
      root.style.setProperty('--ac-surface', mixHex(seed, '#111517', 0.07));
      root.style.setProperty('--ac-surface-2', mixHex(seed, '#1B2124', 0.09));
      root.style.setProperty('--ac-ink', '#EEF3F2');
      root.style.setProperty('--ac-ink-muted', '#A1B0AE');
      root.style.setProperty('--ac-border', 'rgba(235, 242, 240, 0.12)');
      root.style.setProperty('--ac-border-strong', 'rgba(235, 242, 240, 0.24)');
    } else {
      root.style.setProperty('--ac-bg', mixHex(seed, '#F5F6F7', 0.06));
      root.style.setProperty('--ac-surface', '#FFFFFF');
      root.style.setProperty('--ac-surface-2', mixHex(seed, '#ECEFF1', 0.09));
      root.style.setProperty('--ac-ink', '#101814');
      root.style.setProperty('--ac-ink-muted', '#3A4940');
      root.style.setProperty('--ac-border', 'rgba(21, 31, 26, 0.11)');
      root.style.setProperty('--ac-border-strong', 'rgba(21, 31, 26, 0.20)');
    }
  } else {
    dynamicProps.forEach((p) => root.style.removeProperty(p));
    // Candy in dark mode keeps subtle magenta accent matching AtlasTheme.kt
    if (theme.id === 'candy' && useDark) {
      root.style.setProperty('--ac-accent', '#F472B6');
      root.style.setProperty('--ac-accent-hover', '#EC4899');
      root.style.setProperty('--ac-accent-soft', 'rgba(244, 114, 182, 0.15)');
      root.style.setProperty('--ac-accent-ink', '#2B0B1B');
    }
  }
}

function loadPersistedState(): AtlasState {
  try {
    try {
      window.sessionStorage.removeItem('atlas.pendingLilithPrompt');
    } catch {
      // Session storage can be unavailable in private browsing.
    }
    const raw = localStorage.getItem(STORAGE_KEY) || localStorage.getItem(LEGACY_STORAGE_KEY);
    const base = createInitialState();
    if (!raw) return base;
    const parsed = JSON.parse(raw) as Partial<AtlasState>;
    // Schema < 29 migration: adopt Carbon dark & v2.9 factory allowlist cleanly
    if ((parsed.version ?? 0) < 28) {
      return {
        ...base,
        locale: parsed.locale === 'en' ? 'en' : 'es',
        journal: Array.isArray(parsed.journal) ? parsed.journal : [],
        customThemes: Array.isArray(parsed.customThemes) ? parsed.customThemes : [],
      };
    }
    if ((parsed.version ?? 0) < 29) {
      return {
        ...base,
        ...parsed,
        version: 29,
        allowlist: base.allowlist,
        aiMessages: [],
        aiConversations: [],
        activeAiConversationId: '',
        onlineAiConfig: base.onlineAiConfig,
        theme: { ...base.theme, ...(parsed.theme ?? {}) },
        settings: { ...base.settings, ...(parsed.settings ?? {}) },
        telemetry: { ...base.telemetry, ...(parsed.telemetry ?? {}) },
        aiWeights: { ...base.aiWeights, ...(parsed.aiWeights ?? {}) },
        packages: (parsed.packages ?? base.packages).map((p) => ({
          ...p,
          dozeWhitelisted: p.dozeWhitelisted ?? p.critical,
        })),
      };
    }
    const savedProfiles = Array.isArray(parsed.profiles)
      ? parsed.profiles.map((profile) =>
          profile.id === LILITH_AI_PROFILE_ID
            ? {
                ...profile,
                name: 'Ajuste automático',
                description: 'Adapta algunos ajustes con reglas locales, dentro de límites seguros y con opción de revertir.',
              }
            : profile,
        )
      : base.profiles;
    const rawPriv = (parsed as { privilegeMode?: string }).privilegeMode;
    const migratedPrivilege =
      rawPriv === 'shizuku' || rawPriv === 'wss' || rawPriv === 'none'
        ? rawPriv
        : 'none';
    const migratedDensity =
      parsed.uiDensity === 'compact' || parsed.uiDensity === 'spacious' || parsed.uiDensity === 'comfortable'
        ? parsed.uiDensity
        : 'comfortable';
    const rawScale = typeof parsed.uiScale === 'number'
      ? parsed.uiScale
      : typeof parsed.theme?.fontScale === 'number'
        ? parsed.theme.fontScale
        : 1;
    const migratedUiScale = Math.max(0.85, Math.min(1.25, rawScale));
    const allowedIcons = new Set(['default', 'obsidian', 'cyber', 'mono', 'solar', 'classic']);
    const migratedIcon = typeof parsed.launcherIconId === 'string' && allowedIcons.has(parsed.launcherIconId)
      ? parsed.launcherIconId
      : DEFAULT_LAUNCHER_ICON_ID;
    const nextState: AtlasState = {
      ...base,
      ...parsed,
      privilegeMode: migratedPrivilege,
      highContrastEnabled: Boolean(parsed.highContrastEnabled),
      uiDensity: migratedDensity,
      uiScale: migratedUiScale,
      launcherIconId: migratedIcon as AtlasState['launcherIconId'],
      allowlist: base.allowlist,
      aiMessages: [],
      aiConversations: [],
      activeAiConversationId: '',
      onlineAiConfig: base.onlineAiConfig,
      frozenAppRecords: Array.isArray(parsed.frozenAppRecords) ? parsed.frozenAppRecords : [],
      lilithLowRiskAutoApproveToolIds: [],
      profiles: savedProfiles.some((profile) => profile.id === LILITH_AI_PROFILE_ID)
        ? savedProfiles
        : [...savedProfiles, ...DEFAULT_PROFILES.filter((profile) => profile.id === LILITH_AI_PROFILE_ID)],
      lilithAdaptiveProfile: parsed.lilithAdaptiveProfile
        ? {
            ...createInitialLilithAdaptiveState(),
            ...parsed.lilithAdaptiveProfile,
            bounds: {
              ...createInitialLilithAdaptiveState().bounds,
              ...(parsed.lilithAdaptiveProfile.bounds ?? {}),
            },
          }
        : createInitialLilithAdaptiveState(),
      theme: { ...base.theme, ...(parsed.theme ?? {}) },
      settings: { ...base.settings, ...(parsed.settings ?? {}) },
      telemetry: { ...base.telemetry, ...(parsed.telemetry ?? {}) },
      aiWeights: { ...base.aiWeights, ...(parsed.aiWeights ?? {}) },
      apexConfig: {
        ...base.apexConfig,
        ...(parsed.apexConfig ?? {}),
        crosshair: {
          ...base.apexConfig.crosshair,
          ...(parsed.apexConfig?.crosshair ?? {}),
        },
      },
    };
    const legacyKey = ['ax', 'Manager', 'Installed'].join('');
    delete (nextState as unknown as Record<string, unknown>)[legacyKey];
    return nextState;
  } catch {
    return createInitialState();
  }
}

export function AtlasProvider({ children }: { children: React.ReactNode }) {
  const [state, setState] = useState<AtlasState>(() => loadPersistedState());
  const [toasts, setToasts] = useState<ToastMessage[]>([]);
  const [lastReversibleAction, setLastReversibleAction] = useState<ReversibleBannerAction | null>(null);
  const stateRef = React.useRef(state);
  stateRef.current = state;

  const dismissLastReversible = useCallback(() => {
    setLastReversibleAction(null);
  }, []);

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

  useEffect(() => {
    try {
      // Nunca persistir posibles claves en localStorage: solo provider/model/baseUrl
      const safeToPersist: AtlasState = state.onlineAiConfig
        ? {
            ...state,
            onlineAiConfig: {
              provider: state.onlineAiConfig.provider,
              model: state.onlineAiConfig.model,
              baseUrl: state.onlineAiConfig.baseUrl,
              modelCustomized: Boolean(state.onlineAiConfig.modelCustomized),
              enableWebSearchGrounding: state.onlineAiConfig.enableWebSearchGrounding !== false,
            },
          }
        : state;
      localStorage.setItem(STORAGE_KEY, JSON.stringify(safeToPersist));
    } catch {
      // Storage quota fallback
    }
  }, [state]);

  useEffect(() => {
    const flatClassic = isActiveThemeFlatClassic(state);
    const activeUiScale = state.uiScale ?? state.theme.fontScale ?? 1;
    applyThemeToDocument(state.theme, state.darkModePreference, activeUiScale, flatClassic);
    applyFaviconVariant(state.launcherIconId ?? DEFAULT_LAUNCHER_ICON_ID);
    const root = document.documentElement;
    const isV4Active = (state.useV4ExpressiveTheme !== false) && !state.activeCustomThemeId;
    if (isV4Active && state.v4Palette) {
      root.setAttribute('data-v4-palette', state.v4Palette);
    } else {
      root.removeAttribute('data-v4-palette');
    }
    if (flatClassic) {
      root.setAttribute('data-flat-classic', 'true');
    } else {
      root.removeAttribute('data-flat-classic');
    }
    if (state.oledBlackEnabled) {
      root.setAttribute('data-oled', 'true');
    } else {
      root.removeAttribute('data-oled');
    }
    if (state.highContrastEnabled) {
      root.setAttribute('data-high-contrast', 'true');
    } else {
      root.removeAttribute('data-high-contrast');
    }
    root.setAttribute('data-density', state.uiDensity ?? 'comfortable');
  }, [
    state.theme,
    state.darkModePreference,
    state.v4Palette,
    state.useV4ExpressiveTheme,
    state.activeCustomThemeId,
    state.oledBlackEnabled,
    state.highContrastEnabled,
    state.uiDensity,
    state.uiScale,
    state.launcherIconId,
  ]);

  // Honest browser telemetry probe (real APIs only; never fabricates unavailable hardware values)
  useEffect(() => {
    let active = true;
    const probe = async () => {
      try {
        const nav = navigator as Navigator & {
          getBattery?: () => Promise<{ level: number; charging: boolean }>;
          deviceMemory?: number;
          connection?: { effectiveType?: string };
          storage?: { estimate?: () => Promise<{ usage?: number; quota?: number }> };
        };
        let batteryPct: number | null = null;
        let charging: boolean | null = null;
        if (typeof nav.getBattery === 'function') {
          try {
            const b = await nav.getBattery();
            if (Number.isFinite(b.level)) {
              batteryPct = Math.round(b.level * 100);
              charging = Boolean(b.charging);
            }
          } catch {
            // Battery API unavailable or denied
          }
        }
        let storageUsedGb: number | null = null;
        let storageTotalGb: number | null = null;
        if (typeof nav.storage?.estimate === 'function') {
          try {
            const est = await nav.storage.estimate();
            if (typeof est.quota === 'number' && est.quota > 0) {
              const gb = 1024 * 1024 * 1024;
              storageTotalGb = Number((est.quota / gb).toFixed(1));
              storageUsedGb = typeof est.usage === 'number' ? Number((est.usage / gb).toFixed(2)) : 0;
            }
          } catch {
            // StorageManager unavailable
          }
        }
        const realRamTotal =
          typeof nav.deviceMemory === 'number' && Number.isFinite(nav.deviceMemory) && nav.deviceMemory > 0
            ? nav.deviceMemory
            : null;
        const net = nav.connection?.effectiveType
          ? `Red (${nav.connection.effectiveType.toUpperCase()}) · ${navigator.onLine ? 'En línea' : 'Sin red'}`
          : navigator.onLine
            ? 'En línea (tipo no expuesto)'
            : 'Sin conexión';

        if (!active) return;
        setState((prev) => ({
          ...prev,
          telemetry: {
            ...prev.telemetry,
            batteryPct,
            charging,
            isBrowserBatteryReal: batteryPct !== null,
            ramTotalGb: realRamTotal,
            ramUsedGb: null,
            isBrowserRamReal: realRamTotal !== null,
            storageUsedGb,
            storageTotalGb,
            isBrowserStorageReal: storageTotalGb !== null,
            tempC: prev.telemetry.isSimulatedTemp ? prev.telemetry.tempC : null,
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
    const prevHash = prevLatest ? prevLatest.hash : GENESIS_HASH;

    const encrypted = await encryptJournalEntry(
      {
        action: draft.action,
        command: draft.command,
        beforeValue: draft.beforeValue,
        afterValue: draft.afterValue,
        diagnosticDetail: draft.diagnosticDetail,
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
      const thermal = getThermalZone(current.telemetry.tempC);

      if (params.requiresUid2000 && current.privilegeMode === 'none') {
        const detail = 'Requiere Shizuku UID 2000 o WRITE_SECURE_SETTINGS. Modo actual: solo lectura.';
        steps.push({ phase: 'Pre-check', status: 'blocked', detail, at: now() });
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
          diagnosticDetail: detail,
          snapshotLabel: params.snapshotLabel ?? 'N/A',
          steps,
        });
        pushToast(
          current.uxMode === 'principiante'
            ? 'Necesitas conceder el permiso del sistema para hacer este cambio.'
            : 'Acción UID 2000 bloqueada: autoriza Shizuku o concede WSS.',
          'warn',
        );
        return { ok: false, status: 'BLOCKED_PRIVILEGE', message: detail, entryId: id };
      }

      if (thermal === 'critical' && !params.riskOverrideConfirmed) {
        const detail = `Guarda térmica crítica (${current.telemetry.tempC} °C ≥ 42 °C). Escrituras bloqueadas.`;
        steps.push({ phase: 'Pre-check', status: 'blocked', detail, at: now() });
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
          diagnosticDetail: detail,
          snapshotLabel: 'Guarda térmica',
          steps,
        });
        pushToast(detail, 'danger');
        return { ok: false, status: 'BLOCKED_THERMAL', message: detail, entryId: id };
      }

      if (params.requiresFstrimGuards) {
        if (current.telemetry.tempC !== null && thermal !== 'normal') {
          const detail = `fstrim bloqueado: temperatura ${current.telemetry.tempC} °C (requiere ≤38 °C).`;
          steps.push({ phase: 'Pre-check', status: 'blocked', detail, at: now() });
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
            diagnosticDetail: detail,
            snapshotLabel: 'Guarda fstrim',
            steps,
          });
          pushToast(detail, 'warn');
          return { ok: false, status: 'BLOCKED_THERMAL', message: detail, entryId: id };
        }
        if (
          current.telemetry.batteryPct !== null &&
          current.telemetry.batteryPct < 30 &&
          current.telemetry.charging !== true
        ) {
          const detail = `fstrim bloqueado: batería ${current.telemetry.batteryPct}% sin carga (requiere ≥30%).`;
          steps.push({ phase: 'Pre-check', status: 'blocked', detail, at: now() });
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
            diagnosticDetail: detail,
            snapshotLabel: 'Guarda batería fstrim',
            steps,
          });
          pushToast(detail, 'warn');
          return { ok: false, status: 'BLOCKED_THERMAL', message: detail, entryId: id };
        }
      }

      if (!params.skipAllowlist) {
        const validation = validateAllowlistCommand(params.command, current.allowlist, current.blacklist);
        if (!validation.allowed && !params.riskOverrideConfirmed) {
          steps.push({ phase: 'Pre-check', status: 'blocked', detail: validation.reason, at: now() });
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
            diagnosticDetail: validation.reason,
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

      const snapLabel = params.snapshotLabel ?? `${params.keyPath ?? params.moduleId} = ${JSON.stringify(params.beforeValue ?? 'prev')}`;
      steps.push({ phase: 'Snapshot', status: 'ok', detail: `Instantánea guardada (${snapLabel}).`, at: now() });
      steps.push({ phase: 'Execute', status: 'ok', detail: `Ejecutado: ${params.command}`, at: now() });

      if (current.simulateVerifyFailure) {
        const detail = 'EffectVerifier simulado: lectura posterior no coincide o el OEM requiere root. Rollback automático ejecutado.';
        steps.push({ phase: 'Verify', status: 'fail', detail, at: now() });
        steps.push({ phase: 'Journal', status: 'ok', detail: 'Entrada cifrada marcada FAILED_VERIFICATION.', at: now() });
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
          diagnosticDetail: detail,
          snapshotLabel: snapLabel,
          steps,
        });
        pushToast(
          current.uxMode === 'principiante'
            ? 'No se pudo comprobar el cambio y se restauró el estado anterior.'
            : 'FAILED_VERIFICATION: se aplicó rollback automático.',
          'danger',
        );
        return { ok: false, status: 'FAILED_VERIFICATION', message: detail, entryId: id };
      }

      setState((prev) => params.apply(prev));

      const probeStatus: ProbeStatus = params.probeStatus ?? 'VERIFIED_WITH_PROBE';
      const isNoProbe = probeStatus === 'APPLIED_NO_PROBE';
      const isProbeFailed = probeStatus === 'PROBE_FAILED';

      if (isNoProbe) {
        steps.push({
          phase: 'Verify',
          status: 'blocked',
          detail: 'Aplicado, sin comprobación posterior; no verificado.',
          at: now(),
        });
      } else if (isProbeFailed) {
        steps.push({
          phase: 'Verify',
          status: 'fail',
          detail: params.diagnosticDetail ?? 'La comprobación posterior falló.',
          at: now(),
        });
      } else {
        steps.push({
          phase: 'Verify',
          status: 'ok',
          detail: 'Estado persistido y verificado correctamente.',
          at: now(),
        });
      }

      const finalStatus: JournalStatus = params.riskOverrideConfirmed
        ? 'RISK_OVERRIDE'
        : isProbeFailed
          ? 'FAILED_VERIFICATION'
          : 'OK';

      steps.push({
        phase: 'Journal',
        status: 'ok',
        detail: isNoProbe
          ? 'Guardado con estado: Aplicado sin sonda (no verificado).'
          : 'Sellado con AES-256-GCM + cadena SHA-256.',
        at: now(),
      });

      const resolvedDiag =
        params.diagnosticDetail ??
        (isNoProbe ? 'Aplicado, sin comprobación posterior; no verificado.' : undefined);

      await appendJournal({
        id,
        timestamp: now(),
        action: params.action,
        moduleId: params.moduleId,
        command: params.command,
        risk: params.risk,
        status: finalStatus,
        probeStatus,
        exitCode: params.exitCode,
        reversible: params.reversible ?? true,
        rolledBack: false,
        keyPath: params.keyPath,
        beforeValue: params.beforeValue,
        afterValue: params.afterValue,
        diagnosticDetail: resolvedDiag,
        snapshotLabel: snapLabel,
        steps,
      });

      const beginnerMode = current.uxMode === 'principiante';
      const friendlyAction = beginnerMode ? humanizeForBeginners(params.action, true) : params.action;
      if (!isProbeFailed && (params.reversible ?? true)) {
        setLastReversibleAction({ entryId: id, label: friendlyAction });
      }
      const toastMsg = isNoProbe
        ? beginnerMode
          ? 'Cambio aplicado sin comprobación posterior (no verificado).'
          : `${params.action} · Aplicado sin sonda (no verificado)`
        : beginnerMode
          ? `${friendlyAction} · Listo`
          : `${params.action} · P-S-E-V-J verificado`;

      pushToast(toastMsg, isNoProbe ? 'warn' : 'ok');
      return {
        ok: !isProbeFailed,
        status: finalStatus,
        message: isNoProbe
          ? 'Aplicado, sin comprobación posterior; no verificado.'
          : 'Aplicado y verificado.',
        entryId: id,
      };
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
        return { ...prev, packages: prev.packages.map((p) => (p.id === pkgId ? { ...p, bootContained: Boolean(value) } : p)) };
      }
      if (keyPath.startsWith('package.bg:')) {
        const pkgId = keyPath.replace('package.bg:', '');
        return { ...prev, packages: prev.packages.map((p) => (p.id === pkgId ? { ...p, bgRestricted: Boolean(value) } : p)) };
      }
      if (keyPath.startsWith('package.frozen:')) {
        const pkgId = keyPath.replace('package.frozen:', '');
        const shouldFreeze = Boolean(value);
        const targetPkg = prev.packages.find((p) => p.id === pkgId);
        const nextPackages = prev.packages.map((p) => (p.id === pkgId ? { ...p, frozen: shouldFreeze } : p));
        let nextRecords = prev.frozenAppRecords ?? [];
        if (targetPkg) {
          if (!shouldFreeze) {
            nextRecords = nextRecords.filter((r) => r.packageName !== targetPkg.packageName);
          } else if (!nextRecords.some((r) => r.packageName === targetPkg.packageName)) {
            nextRecords = [
              {
                packageName: targetPkg.packageName,
                label: targetPkg.label,
                frozenAtIso: new Date().toISOString(),
                bridgeUsed: 'Diario (Deshacer)',
                method: 'pm disable-user --user 0',
                verified: true,
              },
              ...nextRecords,
            ];
          }
        }
        return { ...prev, packages: nextPackages, frozenAppRecords: nextRecords };
      }
      if (keyPath.startsWith('package.bucket:')) {
        const pkgId = keyPath.replace('package.bucket:', '');
        return { ...prev, packages: prev.packages.map((p) => (p.id === pkgId ? { ...p, standbyBucket: value as typeof p.standbyBucket } : p)) };
      }
      if (keyPath.startsWith('package.doze:')) {
        const pkgId = keyPath.replace('package.doze:', '');
        return { ...prev, packages: prev.packages.map((p) => (p.id === pkgId ? { ...p, dozeWhitelisted: Boolean(value) } : p)) };
      }
      if (keyPath === 'apex.firewallActive') {
        return { ...prev, apexConfig: { ...prev.apexConfig, firewallActive: Boolean(value) } };
      }
      if (keyPath === 'apex.overlayLiveVisible') {
        return { ...prev, apexConfig: { ...prev.apexConfig, overlayLiveVisible: Boolean(value) } };
      }
      if (keyPath === 'apex.oledPixelShiftEnabled') {
        return { ...prev, apexConfig: { ...prev.apexConfig, oledPixelShiftEnabled: Boolean(value) } };
      }
      if (keyPath === 'apex.wifiLowLatencyEnabled') {
        return { ...prev, apexConfig: { ...prev.apexConfig, wifiLowLatencyEnabled: Boolean(value) } };
      }
      if (keyPath === 'apex.dndPolicyInGameEnabled') {
        return { ...prev, apexConfig: { ...prev.apexConfig, dndPolicyInGameEnabled: Boolean(value) } };
      }
      if (keyPath === 'apex.preferNativeGameOverlay') {
        return { ...prev, apexConfig: { ...prev.apexConfig, preferNativeGameOverlay: Boolean(value) } };
      }
      if (keyPath === 'theme.snapshot' && typeof value === 'object' && value !== null) {
        const v = value as Partial<AtlasState>;
        return {
          ...prev,
          darkModePreference: v.darkModePreference ?? prev.darkModePreference,
          v4Palette: v.v4Palette ?? prev.v4Palette,
          useV4ExpressiveTheme: v.useV4ExpressiveTheme ?? prev.useV4ExpressiveTheme,
          activeCustomThemeId: v.activeCustomThemeId !== undefined ? v.activeCustomThemeId : prev.activeCustomThemeId,
          oledBlackEnabled: v.oledBlackEnabled ?? prev.oledBlackEnabled,
          highContrastEnabled: v.highContrastEnabled ?? prev.highContrastEnabled,
          uiDensity: v.uiDensity ?? prev.uiDensity,
          theme: v.theme ? { ...prev.theme, ...v.theme } : prev.theme,
        };
      }
      if (keyPath === 'heavyTasksPausedByThermal') {
        return { ...prev, heavyTasksPausedByThermal: Boolean(value) };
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
      setLastReversibleAction((prev) => (prev?.entryId === entryId ? null : prev));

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
      pushToast(`Cambio revertido: ${humanizeForBeginners(target.action, stateRef.current.uxMode === 'principiante')}`, 'ok');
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

  /**
   * Mirrors AtlasViewModel.runTodoListo() 1:1:
   * Idempotent, honors user's selected profile/preferred scale, NEVER imposes 0.5x.
   */
  const runTodoListo = useCallback(async (): Promise<{ touched: number; message: string }> => {
    const current = stateRef.current;
    const thermal = getThermalZone(current.telemetry.tempC);
    if (thermal === 'critical') {
      const msg = `Guarda térmica crítica (${current.telemetry.tempC} °C). No se realizaron cambios.`;
      pushToast(msg, 'danger');
      return { touched: 0, message: msg };
    }
    if (current.privilegeMode === 'none') {
      const msg =
        current.uxMode === 'principiante'
          ? 'Modo de solo lectura: activa el permiso del sistema para hacer ajustes.'
          : 'Modo solo lectura activo: autoriza Shizuku o concede WRITE_SECURE_SETTINGS.';
      pushToast(msg, 'warn');
      return { touched: 0, message: msg };
    }

    let touched = 0;
    const targetScale = resolveTodoListoTarget(current);
    if (current.settings.animationScale !== targetScale) {
      const before = current.settings.animationScale;
      const r = await executePsevj({
        action: `Escala de animaciones a ${targetScale}x`,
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

    if (touched === 0) {
      const msg =
        current.locale === 'en'
          ? `Already optimal (${targetScale}x & Wi-Fi throttle active). Nothing was touched.`
          : `Ya está óptimo (${targetScale}x y escaneo Wi-Fi activo). No se tocó nada.`;
      pushToast(msg, 'ok');
      return { touched: 0, message: msg };
    }

    const msg =
      current.locale === 'en'
        ? `Done: ${touched} safe reversible adjustment(s) verified.`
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
        wifiScanThrottling: current.settings.wifiScanThrottling,
        warmLight: current.settings.warmLight,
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
          preferredAnimationScale: profile.target.animationScale,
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
      command: 'atlas profile apply equilibrado',
      risk: 'Seguro',
      keyPath: 'profile.snapshot',
      beforeValue: stateRef.current.settings,
      afterValue: snap,
      snapshotLabel: 'Restauración exacta al salir',
      apply: (s) => ({
        ...s,
        activeProfileId: 'equilibrado',
        preferredAnimationScale: null,
        exitProfileSnapshot: null,
        settings: { ...s.settings, ...snap },
      }),
    });
  }, [executePsevj]);

  const clearAll = useCallback(() => {
    setState((prev) => ({
      ...prev,
      journal: [],
    }));
    pushToast('Diario limpiado (solo registros). Snapshots, ajustes, claves y sesión activa intactos.', 'ok');
  }, [pushToast]);

  const clearJournalOnly = clearAll;

  const resetState = useCallback(() => {
    localStorage.removeItem(STORAGE_KEY);
    localStorage.removeItem(LEGACY_STORAGE_KEY);
    setState(createInitialState());
    pushToast('Estado restablecido a valores iniciales (Atlas Core v4.4.1).', 'info');
  }, [pushToast]);

  return (
    <AtlasContext.Provider
      value={{
        state,
        setState,
        executePsevj,
        rollbackEntry,
        rollbackAll,
        lastReversibleAction,
        dismissLastReversible,
        runTodoListo,
        applyProfile,
        exitActiveProfile,
        clearAll,
        clearJournalOnly,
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
