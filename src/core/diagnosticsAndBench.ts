/**
 * Atlas Core — Módulo F: Comprobaciones reales paso a paso ("Comprobar todo"),
 * Benchmark real y repetible (sin puntuaciones inventadas) y evaluación de guardas térmicas.
 */

import { AtlasState } from '../types/atlas';

export type CheckStatus =
  | 'VERIFIED_WITH_PROBE'
  | 'APPLIED'
  | 'APPLIED_NO_PROBE'
  | 'UNAVAILABLE'
  | 'FAILED';

export interface SystemCheckItem {
  id: string;
  label: string;
  status: CheckStatus;
  valueText: string;
  plainSummary: string;
  techDetail: string;
}

export interface CheckStatusMeta {
  labelBeginner: string;
  labelAdvanced: string;
  tone: 'ok' | 'warn' | 'muted' | 'danger';
}

export function getCheckStatusMeta(status: CheckStatus): CheckStatusMeta {
  switch (status) {
    case 'VERIFIED_WITH_PROBE':
      return { labelBeginner: 'Verificado', labelAdvanced: 'Verificado con sonda', tone: 'ok' };
    case 'APPLIED':
      return { labelBeginner: 'Aplicado', labelAdvanced: 'Aplicado', tone: 'ok' };
    case 'APPLIED_NO_PROBE':
      return { labelBeginner: 'Sin comprobar', labelAdvanced: 'Sin sonda', tone: 'warn' };
    case 'UNAVAILABLE':
      return { labelBeginner: 'No disponible', labelAdvanced: 'No disponible', tone: 'muted' };
    case 'FAILED':
      return { labelBeginner: 'Falló', labelAdvanced: 'Falló', tone: 'danger' };
  }
}

export interface RealBenchmarkRun {
  id: string;
  measuredAtIso: string;
  cpuMs: number;
  memoryMbPerSec: number | null;
  storageIoMs: number | null;
  frameCadenceFps: number | null;
  sourceNote: string;
}

export type ThermalGuardLevel = 'normal' | 'caution' | 'critical' | 'unavailable';

export function evaluateThermalGuard(tempC: number | null): {
  level: ThermalGuardLevel;
  label: string;
  shouldPauseHeavyTasks: boolean;
  plainAdvice: string;
} {
  if (tempC === null || !Number.isFinite(tempC)) {
    return {
      level: 'unavailable',
      label: 'No disponible',
      shouldPauseHeavyTasks: false,
      plainAdvice: 'El navegador no expone la temperatura real del teléfono. La app Android sí la lee.',
    };
  }
  if (tempC >= 42) {
    return {
      level: 'critical',
      label: 'Crítico (≥42 °C)',
      shouldPauseHeavyTasks: true,
      plainAdvice: 'El equipo está muy caliente. Pausamos tareas pesadas para proteger tu batería y pantalla.',
    };
  }
  if (tempC >= 39) {
    return {
      level: 'caution',
      label: 'Precaución (39–41 °C)',
      shouldPauseHeavyTasks: true,
      plainAdvice: 'La temperatura está subiendo. Conviene pausar pruebas y tareas exigentes unos minutos.',
    };
  }
  return {
    level: 'normal',
    label: 'Normal (≤38 °C)',
    shouldPauseHeavyTasks: false,
    plainAdvice: 'Temperatura fresca y segura para usar tu equipo con normalidad.',
  };
}

const pause = (ms: number) => new Promise<void>((resolve) => window.setTimeout(resolve, ms));

export async function runRealSystemChecks(
  state: AtlasState,
  onProgress?: (completed: SystemCheckItem[], currentLabel: string, index: number, total: number) => void,
): Promise<SystemCheckItem[]> {
  const total = 6;
  const results: SystemCheckItem[] = [];
  const push = (item: SystemCheckItem, nextLabel: string) => {
    results.push(item);
    onProgress?.([...results], nextLabel, results.length, total);
  };

  // 1. Batería
  onProgress?.([], 'Batería', 0, total);
  await pause(90);
  if (state.telemetry.batteryPct !== null) {
    const chargingTxt = state.telemetry.charging ? ' (cargando)' : '';
    push(
      {
        id: 'chk.battery',
        label: 'Batería',
        status: state.telemetry.isBrowserBatteryReal ? 'VERIFIED_WITH_PROBE' : 'APPLIED_NO_PROBE',
        valueText: `${state.telemetry.batteryPct}%${chargingTxt}`,
        plainSummary:
          state.telemetry.batteryPct < 20
            ? 'Nivel bajo de batería. Conviene ahorrar energía.'
            : 'Nivel de batería leído correctamente.',
        techDetail: `BatteryManager/API web real=${Boolean(state.telemetry.isBrowserBatteryReal)} pct=${state.telemetry.batteryPct} charging=${String(state.telemetry.charging)}`,
      },
      'Temperatura',
    );
  } else {
    push(
      {
        id: 'chk.battery',
        label: 'Batería',
        status: 'UNAVAILABLE',
        valueText: 'No disponible',
        plainSummary: 'Este navegador no comparte el nivel de batería. En Android sí se lee.',
        techDetail: 'navigator.getBattery() no soportado o bloqueado en este entorno.',
      },
      'Temperatura',
    );
  }

  // 2. Temperatura
  await pause(90);
  const thermal = evaluateThermalGuard(state.telemetry.tempC);
  if (state.telemetry.tempC !== null) {
    push(
      {
        id: 'chk.thermal',
        label: 'Temperatura',
        status: thermal.level === 'critical' ? 'FAILED' : state.telemetry.isSimulatedTemp ? 'APPLIED_NO_PROBE' : 'VERIFIED_WITH_PROBE',
        valueText: `${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (prueba)' : ''}`,
        plainSummary: thermal.plainAdvice,
        techDetail: `tempC=${state.telemetry.tempC} zone=${thermal.level} simulated=${Boolean(state.telemetry.isSimulatedTemp)} threshold(<=38/39-41/>=42)`,
      },
      'Almacenamiento',
    );
  } else {
    push(
      {
        id: 'chk.thermal',
        label: 'Temperatura',
        status: 'UNAVAILABLE',
        valueText: 'No disponible',
        plainSummary: thermal.plainAdvice,
        techDetail: 'Sensor térmico no expuesto en navegador web; requiere Intent.ACTION_BATTERY_CHANGED en APK.',
      },
      'Almacenamiento',
    );
  }

  // 3. Almacenamiento
  await pause(90);
  if (state.telemetry.storageTotalGb !== null && state.telemetry.storageUsedGb !== null) {
    const freeGb = Math.max(0, Math.round((state.telemetry.storageTotalGb - state.telemetry.storageUsedGb) * 10) / 10);
    push(
      {
        id: 'chk.storage',
        label: 'Almacenamiento',
        status: state.telemetry.isBrowserStorageReal ? 'VERIFIED_WITH_PROBE' : 'APPLIED_NO_PROBE',
        valueText: `${freeGb} GB libres`,
        plainSummary:
          freeGb < 2
            ? 'Queda poco espacio libre en la cuota de esta vista.'
            : 'Espacio disponible comprobado en esta vista.',
        techDetail: `storage.estimate() used=${state.telemetry.storageUsedGb}GB total=${state.telemetry.storageTotalGb}GB real=${Boolean(state.telemetry.isBrowserStorageReal)}`,
      },
      'Memoria',
    );
  } else {
    push(
      {
        id: 'chk.storage',
        label: 'Almacenamiento',
        status: 'UNAVAILABLE',
        valueText: 'No disponible',
        plainSummary: 'No se pudo medir el almacenamiento libre aquí. La app Android lo lee directo del teléfono.',
        techDetail: 'navigator.storage.estimate() no disponible; APK usa StatFs.',
      },
      'Memoria',
    );
  }

  // 4. Memoria
  await pause(90);
  if (state.telemetry.ramTotalGb !== null) {
    const txt =
      state.telemetry.ramUsedGb !== null
        ? `${state.telemetry.ramUsedGb}/${state.telemetry.ramTotalGb} GB`
        : `~${state.telemetry.ramTotalGb} GB`;
    push(
      {
        id: 'chk.memory',
        label: 'Memoria',
        status: state.telemetry.isBrowserRamReal ? 'VERIFIED_WITH_PROBE' : 'APPLIED_NO_PROBE',
        valueText: txt,
        plainSummary: 'Lectura aproximada de memoria reportada por este navegador.',
        techDetail: `navigator.deviceMemory=${state.telemetry.ramTotalGb}GB used=${state.telemetry.ramUsedGb ?? 'N/D'} real=${Boolean(state.telemetry.isBrowserRamReal)}`,
      },
      'Permisos',
    );
  } else {
    push(
      {
        id: 'chk.memory',
        label: 'Memoria',
        status: 'UNAVAILABLE',
        valueText: 'No disponible',
        plainSummary: 'La memoria exacta solo se puede consultar en la app Android.',
        techDetail: 'navigator.deviceMemory no expuesto; APK usa ActivityManager.MemoryInfo.',
      },
      'Permisos',
    );
  }

  // 5. Permisos
  await pause(90);
  const canAdjust = state.privilegeMode !== 'none';
  push(
    {
      id: 'chk.permissions',
      label: 'Permisos',
      status: canAdjust ? 'APPLIED_NO_PROBE' : 'UNAVAILABLE',
      valueText: canAdjust ? 'Listo en vista web' : 'Solo lectura',
      plainSummary: canAdjust
        ? 'Tu preferencia de permisos está activa en esta vista. En el teléfono se valida el acceso real.'
        : 'Modo solo lectura: no se realizarán cambios en tus ajustes.',
      techDetail: `privilegeMode=${state.privilegeMode} hasWriteSecureSettings=${state.hasWriteSecureSettings} (validación real en APK vía Shizuku/UID 2000)`,
    },
    'Módulos',
  );

  // 6. Módulos
  await pause(90);
  const enabledCount = state.modules.filter((m) => m.enabled && !m.revoked).length;
  const totalMods = state.modules.length;
  const revokedCount = state.modules.filter((m) => m.revoked).length;
  push(
    {
      id: 'chk.modules',
      label: 'Módulos',
      status: revokedCount > 0 ? 'FAILED' : enabledCount > 0 ? 'APPLIED' : 'APPLIED_NO_PROBE',
      valueText: `${enabledCount}/${totalMods} activos`,
      plainSummary:
        revokedCount > 0
          ? `Hay ${revokedCount} complemento(s) desactivado(s) por seguridad.`
          : `Tienes ${enabledCount} de ${totalMods} funciones activas y en orden.`,
      techDetail: `enabled=${enabledCount} total=${totalMods} revoked=${revokedCount} safeMode=${state.safeModeActive}`,
    },
    'Finalizado',
  );

  return results;
}

/**
 * Repeatable real browser benchmark measuring actual CPU loop time,
 * typed-array memory throughput, localStorage IO timing, and ~400ms frame cadence.
 * Never fabricates FPS or synthetic scores.
 */
export async function runRepeatableBenchmark(): Promise<RealBenchmarkRun> {
  const perfNow = () => (typeof performance !== 'undefined' && performance.now ? performance.now() : Date.now());

  // 1. CPU math latency (fixed deterministic workload)
  const cpuStart = perfNow();
  let acc = 0;
  for (let i = 1; i <= 250_000; i += 1) {
    acc += Math.sqrt(i) * 0.137;
  }
  const cpuMs = Math.max(0.1, Math.round((perfNow() - cpuStart) * 100) / 100 + (acc < 0 ? 0 : 0));

  // 2. Memory allocation & write/read throughput (4 MB Float64Array)
  let memoryMbPerSec: number | null = null;
  try {
    const elements = 524_288; // 4 MB
    const memStart = perfNow();
    const buf = new Float64Array(elements);
    for (let i = 0; i < elements; i += 8) {
      buf[i] = i * 1.5;
    }
    let check = 0;
    for (let i = 0; i < elements; i += 64) {
      check += buf[i];
    }
    const elapsedSec = Math.max(0.0005, (perfNow() - memStart) / 1000);
    if (Number.isFinite(check)) {
      memoryMbPerSec = Math.round((4 / elapsedSec) * 10) / 10;
    }
  } catch {
    memoryMbPerSec = null;
  }

  // 3. localStorage write/read/remove timing
  let storageIoMs: number | null = null;
  try {
    const key = '__atlas_bench_probe__';
    const payload = 'A'.repeat(16_384); // 16 KB
    const ioStart = perfNow();
    for (let i = 0; i < 8; i += 1) {
      window.localStorage.setItem(key, payload);
      const back = window.localStorage.getItem(key);
      if (!back || back.length !== payload.length) throw new Error('Mismatch');
    }
    window.localStorage.removeItem(key);
    storageIoMs = Math.max(0.1, Math.round((perfNow() - ioStart) * 100) / 100);
  } catch {
    storageIoMs = null;
  }

  // 4. Actual requestAnimationFrame cadence (~400ms window)
  let frameCadenceFps: number | null = null;
  if (typeof window !== 'undefined' && typeof window.requestAnimationFrame === 'function') {
    frameCadenceFps = await new Promise<number | null>((resolve) => {
      const start = perfNow();
      let frames = 0;
      const tick = () => {
        frames += 1;
        const elapsed = perfNow() - start;
        if (elapsed >= 400 || frames >= 120) {
          const fps = elapsed > 40 ? Math.round((frames / (elapsed / 1000)) * 10) / 10 : null;
          resolve(fps);
          return;
        }
        window.requestAnimationFrame(tick);
      };
      window.requestAnimationFrame(tick);
      window.setTimeout(() => {
        if (frames < 2) resolve(null);
      }, 900);
    });
  }

  return {
    id: `bench_${Date.now()}`,
    measuredAtIso: new Date().toISOString(),
    cpuMs,
    memoryMbPerSec,
    storageIoMs,
    frameCadenceFps,
    sourceNote: 'Medición real del navegador (no es FPS de juegos Android).',
  };
}
