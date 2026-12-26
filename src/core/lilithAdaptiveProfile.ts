import { AnimationScale } from '../types/atlas';

export const LILITH_AI_PROFILE_ID = 'modo_ia_lilith';

export interface LilithProfileBounds {
  allowedAnimationScales: AnimationScale[];
  allowedRefreshRatesHz: number[];
  coolingTempThresholdC: number;
  criticalTempThresholdC: number;
  highRamPressurePct: number;
  lowBatteryPct: number;
  highDrainPctPerHour: number;
  cooldownMs: number;
  hysteresisTempC: number;
  hysteresisRamPct: number;
  hysteresisBatteryPct: number;
}

export interface LilithProfileSignals {
  tempC: number | null;
  ramUsedPct: number | null;
  cpuLoadPct: number | null;
  batteryPct: number | null;
  charging: boolean | null;
  batteryDrainPerHourPct: number | null;
  networkLabel: string | null;
  usagePattern: string | null;
}

export interface LilithAdaptiveChangeRecord {
  id: string;
  timestampIso: string;
  ruleKey: string;
  previousScale: AnimationScale;
  appliedScale: AnimationScale;
  previousHz: '60' | '90' | '120';
  appliedHz: '60' | '90' | '120';
  reason: string;
  baseline: LilithProfileSignals;
  afterMetrics?: LilithProfileSignals;
  outcome: 'pending' | 'improved' | 'reverted_worse' | 'reverted_manual';
  outcomeDetail: string;
}

export interface LilithAdaptiveProfileState {
  enabled: boolean;
  authorizedByUser: boolean;
  previousProfileId: string;
  currentScale: AnimationScale;
  currentHz: '60' | '90' | '120';
  currentWarmLight: boolean;
  lastAdjustmentMs: number;
  bounds: LilithProfileBounds;
  localRuleWeights: Record<string, number>;
  history: LilithAdaptiveChangeRecord[];
  lastReason: string;
  unavailableSensors: string[];
}

export interface LilithProfileDecision {
  shouldAdjust: boolean;
  ruleKey: string;
  targetScale: AnimationScale;
  targetHz: '60' | '90' | '120';
  targetWarmLight: boolean;
  reason: string;
  withinSafeBounds: boolean;
  availableSignals: string[];
  unavailableSignals: string[];
}

export function createInitialLilithAdaptiveState(): LilithAdaptiveProfileState {
  return {
    enabled: false,
    authorizedByUser: false,
    previousProfileId: 'equilibrado',
    currentScale: '0.2',
    currentHz: '90',
    currentWarmLight: false,
    lastAdjustmentMs: 0,
    bounds: {
      allowedAnimationScales: ['0.1', '0.2', '0.5', '1.0'],
      allowedRefreshRatesHz: [60, 90, 120],
      coolingTempThresholdC: 39,
      criticalTempThresholdC: 42,
      highRamPressurePct: 80,
      lowBatteryPct: 20,
      highDrainPctPerHour: 14,
      cooldownMs: 120_000,
      hysteresisTempC: 1,
      hysteresisRamPct: 5,
      hysteresisBatteryPct: 3,
    },
    localRuleWeights: {},
    history: [],
    lastReason: 'Inactivo: activa «Ajuste automático» para adaptar transiciones y Hz dentro de límites seguros.',
    unavailableSensors: [],
  };
}

export function evaluateLilithAdaptiveProfile(
  state: LilithAdaptiveProfileState,
  signals: LilithProfileSignals,
  nowMs = Date.now(),
): LilithProfileDecision {
  const available: string[] = [];
  const unavailable: string[] = [];

  if (signals.tempC !== null) available.push(`temperatura (${signals.tempC.toFixed(1)} °C)`);
  else unavailable.push('temperatura');
  if (signals.ramUsedPct !== null) available.push(`RAM (${signals.ramUsedPct}%)`);
  else unavailable.push('RAM');
  if (signals.cpuLoadPct !== null) available.push(`CPU (${signals.cpuLoadPct}%)`);
  else unavailable.push('carga CPU');
  if (signals.batteryPct !== null) available.push(`batería (${signals.batteryPct}%${signals.charging ? ', cargando' : ''})`);
  else unavailable.push('batería');
  if (signals.batteryDrainPerHourPct !== null) available.push(`drenaje (${signals.batteryDrainPerHourPct.toFixed(1)}%/h)`);
  else unavailable.push('drenaje por hora');
  if (signals.networkLabel) available.push(`red (${signals.networkLabel})`);
  else unavailable.push('red');
  if (signals.usagePattern) available.push(`uso (${signals.usagePattern})`);
  else unavailable.push('patrón de uso');

  if (!state.enabled || !state.authorizedByUser) {
    return {
      shouldAdjust: false,
      ruleKey: 'inactive',
      targetScale: state.currentScale,
      targetHz: state.currentHz,
      targetWarmLight: state.currentWarmLight,
      reason: '«Ajuste automático» está apagado o sin autorización expresa.',
      withinSafeBounds: true,
      availableSignals: available,
      unavailableSignals: unavailable,
    };
  }

  const elapsed = nowMs - state.lastAdjustmentMs;
  if (state.lastAdjustmentMs > 0 && elapsed < state.bounds.cooldownMs) {
    const remSec = Math.max(1, Math.ceil((state.bounds.cooldownMs - elapsed) / 1000));
    return {
      shouldAdjust: false,
      ruleKey: 'cooldown',
      targetScale: state.currentScale,
      targetHz: state.currentHz,
      targetWarmLight: state.currentWarmLight,
      reason: `Enfriamiento activo (${remSec} s) para evitar oscilaciones.`,
      withinSafeBounds: true,
      availableSignals: available,
      unavailableSignals: unavailable,
    };
  }

  const b = state.bounds;
  const weightOf = (k: string) => state.localRuleWeights[k] ?? 1.0;

  let ruleKey = 'balanced';
  let targetScale: AnimationScale = '0.2';
  let targetHz: '60' | '90' | '120' = '90';
  let targetWarmLight = false;
  let reason =
    available.length > 0
      ? `Señales disponibles (${available.join(', ')}): ajuste equilibrado (90 Hz / 0.2x).`
      : 'Sin sensores reales disponibles en navegador: mantengo valores seguros sin inventar lecturas.';

  if (signals.tempC !== null && signals.tempC >= b.criticalTempThresholdC) {
    ruleKey = 'thermal_critical';
    targetScale = '0.5';
    targetHz = '60';
    reason = `Temperatura crítica (${signals.tempC.toFixed(1)} °C): bajo a 60 Hz y transiciones suaves para proteger el equipo.`;
  } else if (
    signals.tempC !== null &&
    signals.tempC >= b.coolingTempThresholdC + (state.currentHz === '60' ? -b.hysteresisTempC : 0) &&
    weightOf('thermal_warm') >= 0.4
  ) {
    ruleKey = 'thermal_warm';
    targetScale = '0.2';
    targetHz = '60';
    reason = `Equipo tibio (${signals.tempC.toFixed(1)} °C): ajusto a 60 Hz para contener el calor.`;
  } else if (
    signals.batteryPct !== null &&
    signals.charging !== true &&
    signals.batteryPct <= b.lowBatteryPct + (state.currentHz === '60' ? b.hysteresisBatteryPct : 0) &&
    weightOf('low_battery') >= 0.4
  ) {
    ruleKey = 'low_battery';
    targetScale = '0.1';
    targetHz = '60';
    reason = `Batería baja (${signals.batteryPct}% sin cargar): ahorro suave a 60 Hz.`;
  } else if (
    signals.batteryDrainPerHourPct !== null &&
    signals.charging !== true &&
    signals.batteryDrainPerHourPct >= b.highDrainPctPerHour &&
    weightOf('high_drain') >= 0.4
  ) {
    ruleKey = 'high_drain';
    targetScale = '0.1';
    targetHz = '60';
    reason = `Drenaje alto (${signals.batteryDrainPerHourPct.toFixed(1)}%/h): bajando a 60 Hz para reducir consumo.`;
  } else if (
    signals.ramUsedPct !== null &&
    signals.ramUsedPct >= b.highRamPressurePct + (state.currentScale === '0.5' ? -b.hysteresisRamPct : 0) &&
    weightOf('ram_pressure') >= 0.4
  ) {
    ruleKey = 'ram_pressure';
    targetScale = '0.5';
    targetHz = '60';
    reason = `Presión de RAM alta (${signals.ramUsedPct}%): suavizando animaciones.`;
  } else if (
    (signals.charging === true || (signals.batteryPct !== null && signals.batteryPct >= 55)) &&
    (signals.tempC === null || signals.tempC < 36.5) &&
    (signals.cpuLoadPct === null || signals.cpuLoadPct < 70) &&
    weightOf('smooth_headroom') >= 0.4
  ) {
    ruleKey = 'smooth_headroom';
    targetScale = '0.2';
    targetHz = '120';
    reason = 'Buena batería y sin calor elevado: fluidez segura a 120 Hz.';
  }

  const hzNum = Number(targetHz);
  const withinSafeBounds =
    b.allowedAnimationScales.includes(targetScale) && b.allowedRefreshRatesHz.includes(hzNum);
  const changed =
    targetScale !== state.currentScale ||
    targetHz !== state.currentHz ||
    targetWarmLight !== state.currentWarmLight;

  return {
    shouldAdjust: changed && withinSafeBounds,
    ruleKey,
    targetScale,
    targetHz,
    targetWarmLight,
    reason: withinSafeBounds ? reason : 'Ajuste bloqueado: fuera de los límites seguros autorizados.',
    withinSafeBounds,
    availableSignals: available,
    unavailableSignals: unavailable,
  };
}

export function applyLilithAdaptiveDecision(
  state: LilithAdaptiveProfileState,
  decision: LilithProfileDecision,
  baseline: LilithProfileSignals,
  nowMs = Date.now(),
): LilithAdaptiveProfileState {
  const rec: LilithAdaptiveChangeRecord = {
    id: `lai_${nowMs}_${Math.random().toString(36).slice(2, 6)}`,
    timestampIso: new Date(nowMs).toISOString(),
    ruleKey: decision.ruleKey,
    previousScale: state.currentScale,
    appliedScale: decision.targetScale,
    previousHz: state.currentHz,
    appliedHz: decision.targetHz,
    reason: decision.reason,
    baseline,
    outcome: 'pending',
    outcomeDetail: 'Línea base registrada; se comprobará si mejora en la siguiente evaluación.',
  };
  return {
    ...state,
    currentScale: decision.targetScale,
    currentHz: decision.targetHz,
    currentWarmLight: decision.targetWarmLight,
    lastAdjustmentMs: nowMs,
    lastReason: decision.reason,
    unavailableSensors: decision.unavailableSignals,
    history: [rec, ...state.history].slice(0, 40),
  };
}

export function evaluateLastLilithOutcome(
  state: LilithAdaptiveProfileState,
  afterMetrics: LilithProfileSignals,
  nowMs = Date.now(),
): { improved: boolean; shouldRollback: boolean; summary: string; updatedState: LilithAdaptiveProfileState } {
  const pending = state.history.find((h) => h.outcome === 'pending');
  if (!pending) {
    return {
      improved: false,
      shouldRollback: false,
      summary: 'No hay ningún ajuste pendiente de evaluar.',
      updatedState: state,
    };
  }

  const before = pending.baseline;
  const notes: string[] = [];
  let score = 0;

  if (before.tempC !== null && afterMetrics.tempC !== null) {
    const dTemp = afterMetrics.tempC - before.tempC;
    if (dTemp <= -0.5) {
      score += 2;
      notes.push(`temperatura bajó ${(-dTemp).toFixed(1)} °C`);
    } else if (dTemp > 0.5) {
      score -= 3;
      notes.push(`temperatura subió ${dTemp.toFixed(1)} °C`);
    }
  }
  if (before.ramUsedPct !== null && afterMetrics.ramUsedPct !== null) {
    const dRam = afterMetrics.ramUsedPct - before.ramUsedPct;
    if (dRam <= -3) {
      score += 1;
      notes.push(`RAM bajó ${-dRam}%`);
    } else if (dRam >= 5) {
      score -= 2;
      notes.push(`RAM subió ${dRam}%`);
    }
  }
  if (before.batteryDrainPerHourPct !== null && afterMetrics.batteryDrainPerHourPct !== null) {
    const dDrain = afterMetrics.batteryDrainPerHourPct - before.batteryDrainPerHourPct;
    if (dDrain <= -1) {
      score += 2;
      notes.push(`drenaje bajó ${(-dDrain).toFixed(1)}%/h`);
    } else if (dDrain > 1.5) {
      score -= 3;
      notes.push(`drenaje subió ${dDrain.toFixed(1)}%/h`);
    }
  }

  const improved = score > 0;
  const shouldRollback = score <= 0;
  const curW = state.localRuleWeights[pending.ruleKey] ?? 1.0;
  const nextW = improved ? Math.min(2.0, curW + 0.15) : Math.max(0.2, curW - 0.35);
  const summary =
    notes.length === 0
      ? improved
        ? 'Mejora confirmada localmente.'
        : 'Sin mejora comprobable respecto a la línea base: revirtiendo al ajuste anterior.'
      : improved
        ? `Mejora confirmada (${notes.join(', ')}).`
        : `No mejoró o empeoró (${notes.join(', ')}): revertido automáticamente al estado anterior.`;

  const updatedHistory = state.history.map((h) =>
    h.id === pending.id
      ? {
          ...h,
          afterMetrics,
          outcome: improved ? ('improved' as const) : ('reverted_worse' as const),
          outcomeDetail: summary,
        }
      : h,
  );
  const nextWeights = { ...state.localRuleWeights, [pending.ruleKey]: nextW };

  const updatedState: LilithAdaptiveProfileState = shouldRollback
    ? {
        ...state,
        currentScale: pending.previousScale,
        currentHz: pending.previousHz,
        lastAdjustmentMs: nowMs,
        lastReason: summary,
        localRuleWeights: nextWeights,
        history: updatedHistory,
      }
    : {
        ...state,
        lastReason: summary,
        localRuleWeights: nextWeights,
        history: updatedHistory,
      };

  return { improved, shouldRollback, summary, updatedState };
}

export function disableLilithAdaptiveProfile(state: LilithAdaptiveProfileState): LilithAdaptiveProfileState {
  return {
    ...state,
    enabled: false,
    authorizedByUser: false,
    lastReason: `Apagado inmediato por el usuario. Se restauró el perfil «${state.previousProfileId}».`,
  };
}

export function clearLilithAdaptiveLearning(state: LilithAdaptiveProfileState): LilithAdaptiveProfileState {
  return {
    ...state,
    localRuleWeights: {},
    history: [],
    lastReason: 'Historial local reiniciado. Tus claves, diario y respaldos siguen intactos.',
  };
}
