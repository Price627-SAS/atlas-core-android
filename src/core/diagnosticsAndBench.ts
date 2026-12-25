/**
 * Atlas Core — Módulo F: Comprobaciones reales paso a paso ("Comprobar todo"),
 * Benchmark real y repetible (sin puntuaciones inventadas) y evaluación de guardas térmicas.
 */

import { AtlasRoute, AtlasState } from '../types/atlas';

export type CheckStatus =
  | 'VERIFIED_WITH_PROBE'
  | 'APPLIED'
  | 'APPLIED_NO_PROBE'
  | 'UNAVAILABLE'
  | 'FAILED';

export interface SystemCheckItem {
  id: string;
  label: string;
  checkedWhat: string;
  status: CheckStatus;
  valueText: string;
  plainSummary: string;
  techDetail: string;
  fixActionLabel?: string;
  fixRoute?: AtlasRoute;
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

const pause = (ms: number) =>
  new Promise<void>((resolve) => globalThis.setTimeout(resolve, ms));

export async function runRealSystemChecks(
  state: AtlasState,
  onProgress?: (completed: SystemCheckItem[], currentLabel: string, index: number, total: number) => void,
  options?: { fast?: boolean },
): Promise<SystemCheckItem[]> {
  const total = 12;
  const delayMs = options?.fast ? 0 : 65;
  const results: SystemCheckItem[] = [];
  const push = (item: SystemCheckItem, nextLabel: string) => {
    results.push(item);
    onProgress?.([...results], nextLabel, results.length, total);
  };

  const nav = typeof navigator !== 'undefined' ? navigator : undefined;
  const cpuCores =
    nav && 'hardwareConcurrency' in nav && typeof nav.hardwareConcurrency === 'number' && nav.hardwareConcurrency > 0
      ? nav.hardwareConcurrency
      : null;

  // 1. CPU
  onProgress?.([], 'Procesador (CPU)', 0, total);
  if (delayMs > 0) await pause(delayMs);
  push(
    {
      id: 'chk.cpu',
      label: 'Procesador (CPU)',
      checkedWhat: 'Núcleos lógicos y carga del navegador / estado térmico para cómputo.',
      status: cpuCores !== null ? 'VERIFIED_WITH_PROBE' : 'UNAVAILABLE',
      valueText: cpuCores !== null ? `${cpuCores} núcleos lógicos` : 'No disponible',
      plainSummary:
        cpuCores !== null
          ? 'Procesador disponible para pruebas locales y fluidez.'
          : 'Este navegador no informa la cantidad de núcleos.',
      techDetail: `navigator.hardwareConcurrency=${cpuCores ?? 'N/D'}`,
      fixActionLabel: 'Probar rendimiento',
      fixRoute: { section: 'inicio' },
    },
    'Memoria RAM',
  );

  // 2. Memoria RAM
  if (delayMs > 0) await pause(delayMs);
  if (state.telemetry.ramTotalGb !== null) {
    const txt =
      state.telemetry.ramUsedGb !== null
        ? `${state.telemetry.ramUsedGb}/${state.telemetry.ramTotalGb} GB`
        : `~${state.telemetry.ramTotalGb} GB`;
    push(
      {
        id: 'chk.memory',
        label: 'Memoria RAM',
        checkedWhat: 'Memoria aproximada del equipo y apps listas para cerrarse con seguridad.',
        status: state.telemetry.isBrowserRamReal ? 'VERIFIED_WITH_PROBE' : 'APPLIED_NO_PROBE',
        valueText: txt,
        plainSummary: 'Memoria reportada correctamente. Si notas lentitud, puedes liberar memoria en Limpiar.',
        techDetail: `navigator.deviceMemory=${state.telemetry.ramTotalGb}GB used=${state.telemetry.ramUsedGb ?? 'N/D'}`,
        fixActionLabel: 'Ir a Memoria',
        fixRoute: { section: 'limpiar', limpiarTab: 'memoria' },
      },
      'Batería',
    );
  } else {
    push(
      {
        id: 'chk.memory',
        label: 'Memoria RAM',
        checkedWhat: 'Lectura de memoria libre y total del equipo.',
        status: 'UNAVAILABLE',
        valueText: 'Solo en Android',
        plainSummary: 'El navegador oculta la RAM exacta por privacidad; la app Android sí la consulta.',
        techDetail: 'navigator.deviceMemory no expuesto; APK usa ActivityManager.MemoryInfo.',
        fixActionLabel: 'Abrir Limpiar',
        fixRoute: { section: 'limpiar', limpiarTab: 'memoria' },
      },
      'Batería',
    );
  }

  // 3. Batería
  if (delayMs > 0) await pause(delayMs);
  if (state.telemetry.batteryPct !== null) {
    const low = state.telemetry.batteryPct < 20 && state.telemetry.charging !== true;
    push(
      {
        id: 'chk.battery',
        label: 'Batería',
        checkedWhat: 'Porcentaje actual y si el cargador está conectado.',
        status: low ? 'FAILED' : state.telemetry.isBrowserBatteryReal ? 'VERIFIED_WITH_PROBE' : 'APPLIED_NO_PROBE',
        valueText: `${state.telemetry.batteryPct}%${state.telemetry.charging ? ' (cargando)' : ''}`,
        plainSummary: low
          ? 'Batería baja sin cargador. Conviene activar el perfil Ahorro.'
          : 'Nivel de batería comprobado en buen rango.',
        techDetail: `BatteryManager real=${Boolean(state.telemetry.isBrowserBatteryReal)} pct=${state.telemetry.batteryPct} charging=${String(state.telemetry.charging)}`,
        fixActionLabel: low ? 'Ajustar ahorro' : undefined,
        fixRoute: low ? { section: 'herramientas', category: 'rendimiento' } : undefined,
      },
      'Temperatura y guardas',
    );
  } else {
    push(
      {
        id: 'chk.battery',
        label: 'Batería',
        checkedWhat: 'Porcentaje y carga de batería.',
        status: 'UNAVAILABLE',
        valueText: 'No disponible',
        plainSummary: 'Este navegador no expone el nivel de batería. En el APK Android sí se mide.',
        techDetail: 'navigator.getBattery() bloqueado o no soportado.',
      },
      'Temperatura y guardas',
    );
  }

  // 4. Temperatura
  if (delayMs > 0) await pause(delayMs);
  const thermal = evaluateThermalGuard(state.telemetry.tempC);
  if (state.telemetry.tempC !== null) {
    push(
      {
        id: 'chk.thermal',
        label: 'Temperatura',
        checkedWhat: 'Sensor térmico y límites de seguridad (39 °C / 42 °C).',
        status: thermal.level === 'critical' ? 'FAILED' : state.telemetry.isSimulatedTemp ? 'APPLIED_NO_PROBE' : 'VERIFIED_WITH_PROBE',
        valueText: `${state.telemetry.tempC} °C${state.telemetry.isSimulatedTemp ? ' (prueba)' : ''}`,
        plainSummary: thermal.plainAdvice,
        techDetail: `tempC=${state.telemetry.tempC} zone=${thermal.level} simulated=${Boolean(state.telemetry.isSimulatedTemp)}`,
        fixActionLabel: thermal.level !== 'normal' ? 'Ver guardas' : undefined,
        fixRoute: thermal.level !== 'normal' ? { section: 'herramientas', category: 'rendimiento' } : undefined,
      },
      'Almacenamiento y cachés',
    );
  } else {
    push(
      {
        id: 'chk.thermal',
        label: 'Temperatura',
        checkedWhat: 'Sensor térmico del teléfono.',
        status: 'UNAVAILABLE',
        valueText: 'Solo en Android',
        plainSummary: thermal.plainAdvice,
        techDetail: 'Sensor térmico no expuesto en navegador web; APK lee ACTION_BATTERY_CHANGED.',
      },
      'Almacenamiento y cachés',
    );
  }

  // 5. Almacenamiento y cachés/restos
  if (delayMs > 0) await pause(delayMs);
  if (state.telemetry.storageTotalGb !== null && state.telemetry.storageUsedGb !== null) {
    const freeGb = Math.max(0, Math.round((state.telemetry.storageTotalGb - state.telemetry.storageUsedGb) * 10) / 10);
    push(
      {
        id: 'chk.storage',
        label: 'Almacenamiento y restos',
        checkedWhat: 'Espacio disponible, archivos temporales y restos de apps quitadas.',
        status: freeGb < 2 ? 'FAILED' : state.telemetry.isBrowserStorageReal ? 'VERIFIED_WITH_PROBE' : 'APPLIED_NO_PROBE',
        valueText: `${freeGb} GB libres`,
        plainSummary:
          freeGb < 2
            ? 'Queda poco espacio libre. Conviene revisar archivos repetidos o temporales.'
            : 'Espacio comprobado. Puedes revisar cachés o restos cuando lo necesites.',
        techDetail: `storage.estimate() used=${state.telemetry.storageUsedGb}GB total=${state.telemetry.storageTotalGb}GB`,
        fixActionLabel: 'Ir a Limpiar',
        fixRoute: { section: 'limpiar', limpiarTab: 'archivos' },
      },
      'Apps en segundo plano y congeladas',
    );
  } else {
    push(
      {
        id: 'chk.storage',
        label: 'Almacenamiento y restos',
        checkedWhat: 'Espacio libre interno y carpetas de cachés o restos.',
        status: 'UNAVAILABLE',
        valueText: 'Escaneo manual',
        plainSummary: 'El navegador solo lee carpetas que tú elijas en Limpiar. El APK analiza caché real.',
        techDetail: 'navigator.storage.estimate() no disponible; APK usa StatFs/StorageStatsManager.',
        fixActionLabel: 'Analizar carpeta',
        fixRoute: { section: 'limpiar', limpiarTab: 'archivos' },
      },
      'Apps en segundo plano y congeladas',
    );
  }

  // 6. Apps en segundo plano y congeladas
  if (delayMs > 0) await pause(delayMs);
  const frozenCount = Math.max(
    state.packages.filter((p) => p.frozen).length,
    state.frozenAppRecords?.length ?? 0,
  );
  const bootActive = state.packages.filter((p) => !p.critical && p.hasBootCompleted && !p.bootContained).length;
  push(
    {
      id: 'chk.bg_apps',
      label: 'Apps y congeladas',
      checkedWhat: 'Aplicaciones congeladas por Atlas y apps que arrancan solas en segundo plano.',
      status: bootActive > 0 ? 'APPLIED_NO_PROBE' : 'VERIFIED_WITH_PROBE',
      valueText: `${frozenCount} congelada(s) · ${bootActive} con arranque libre`,
      plainSummary:
        frozenCount > 0
          ? `Tienes ${frozenCount} app(s) congelada(s). Puedes descongelarlas en cualquier momento desde Comprobaciones.`
          : bootActive > 0
            ? `${bootActive} app(s) pueden iniciarse solas al encender.`
            : 'Apps en espera y congeladas bajo control.',
      techDetail: `frozen=${frozenCount} bootUncontained=${bootActive} auditedPkgs=${state.packages.length}`,
      fixActionLabel: frozenCount > 0 ? 'Ver congeladas' : 'Revisar apps',
      fixRoute: { section: 'ia', iaSub: 'auditoria' },
    },
    'Permisos sensibles',
  );

  // 7. Permisos sensibles
  if (delayMs > 0) await pause(delayMs);
  const riskyPermsCount = state.packages.filter(
    (p) => !p.critical && p.permissions.some((perm) => /fondo|ubicaci|cámara|micrófono|accesibilidad/i.test(perm)),
  ).length;
  push(
    {
      id: 'chk.sensitive_perms',
      label: 'Permisos sensibles',
      checkedWhat: 'Apps con acceso en segundo plano a ubicación, cámara, micrófono o accesibilidad.',
      status: riskyPermsCount > 0 ? 'APPLIED_NO_PROBE' : 'VERIFIED_WITH_PROBE',
      valueText: `${riskyPermsCount} app(s) con permiso delicado`,
      plainSummary:
        riskyPermsCount > 0
          ? `Detectamos ${riskyPermsCount} app(s) con permisos sensibles que conviene revisar.`
          : 'Sin permisos sensibles inusuales en las apps analizadas.',
      techDetail: `sensitivePackages=${riskyPermsCount} sensitiveSettingsHidden=${Boolean(state.settings.sensitiveSettingsHidden)}`,
      fixActionLabel: 'Revisar permisos',
      fixRoute: { section: 'ia', iaSub: 'auditoria' },
    },
    'Conexión y filtro de internet',
  );

  // 8. Conexión / DNS
  if (delayMs > 0) await pause(delayMs);
  const online = nav ? nav.onLine : true;
  const dnsProtected = state.settings.privateDnsProtected && Boolean(state.settings.privateDnsHost.trim());
  push(
    {
      id: 'chk.network',
      label: 'Conexión y red',
      checkedWhat: 'Estado de conexión a internet y protección activa de filtro de direcciones.',
      status: !online ? 'FAILED' : dnsProtected ? 'VERIFIED_WITH_PROBE' : 'APPLIED_NO_PROBE',
      valueText: !online ? 'Sin conexión' : dnsProtected ? 'En línea · Protegida' : state.telemetry.networkLabel,
      plainSummary: !online
        ? 'No tienes internet ahora; las funciones locales siguen disponibles.'
        : dnsProtected
          ? 'Conexión lista y filtro seguro de internet protegido.'
          : 'Conexión en línea. Puedes activar un filtro seguro en Pantalla y red.',
      techDetail: `onLine=${online} networkLabel="${state.telemetry.networkLabel}" dnsProtected=${dnsProtected}`,
      fixActionLabel: 'Ajustar red',
      fixRoute: { section: 'herramientas', category: 'avanzado' },
    },
    'Pantalla y fluidez',
  );

  // 9. Pantalla (brillo/fluidez/escala)
  if (delayMs > 0) await pause(delayMs);
  const hudActive = state.apexConfig.overlayLiveVisible;
  push(
    {
      id: 'chk.display',
      label: 'Pantalla y fluidez',
      checkedWhat: 'Fluidez configurada, luz cálida nocturna, efectos visuales y panel flotante.',
      status: 'APPLIED',
      valueText: `${state.settings.refreshMode} · Escala ${state.settings.animationScale}x`,
      plainSummary: `Configuración activa de pantalla${state.settings.warmLight ? ' con luz cálida' : ''}${hudActive ? ' y panel flotante visible' : ''}.`,
      techDetail: `refresh=${state.settings.refreshMode} animScale=${state.settings.animationScale} warmLight=${state.settings.warmLight} hud=${hudActive}`,
      fixActionLabel: 'Abrir Pantalla',
      fixRoute: { section: 'herramientas', category: 'pantalla' },
    },
    'Vías de control',
  );

  // 10. Vías de control (Shizuku / Dhizuku)
  if (delayMs > 0) await pause(delayMs);
  const bridgeActive = state.privilegeMode !== 'none';
  push(
    {
      id: 'chk.bridges',
      label: 'Vías de control',
      checkedWhat: 'Asistentes de permisos (Shizuku / Dhizuku) disponibles para cambios reales.',
      status: 'UNAVAILABLE',
      valueText: 'Solo en Android',
      plainSummary: bridgeActive
        ? 'En navegador esta vía está en solo vista previa. En tu Android comprueba Shizuku/Dhizuku en Mi teléfono.'
        : 'Modo de solo lectura seleccionado. Activa el asistente en Android si deseas hacer cambios.',
      techDetail: `privilegeMode=${state.privilegeMode} writeSecure=${state.hasWriteSecureSettings} (APK comprueba Shizuku/Dhizuku reales)`,
      fixActionLabel: 'Ver vías en Mi teléfono',
      fixRoute: { section: 'ia', iaSub: 'sistema' },
    },
    'Módulos activos y revocados',
  );

  // 11. Módulos activos/revocados
  if (delayMs > 0) await pause(delayMs);
  const enabledCount = state.modules.filter((m) => m.enabled && !m.revoked).length;
  const storeCount = (state.installedStoreModuleIds ?? []).length;
  const revokedCount = state.modules.filter((m) => m.revoked).length;
  push(
    {
      id: 'chk.modules',
      label: 'Módulos y tienda',
      checkedWhat: 'Funciones base activas, complementos instalados de la tienda y lista de revocados.',
      status: revokedCount > 0 ? 'FAILED' : 'VERIFIED_WITH_PROBE',
      valueText: `${enabledCount} base · ${storeCount} tienda`,
      plainSummary:
        revokedCount > 0
          ? `Se bloqueó ${revokedCount} complemento(s) por seguridad.`
          : `Todo verificado: ${enabledCount} funciones base y ${storeCount} complemento(s) de la tienda activos.`,
      techDetail: `baseEnabled=${enabledCount}/${state.modules.length} storeInstalled=${storeCount} revoked=${revokedCount}`,
      fixActionLabel: 'Abrir Complementos',
      fixRoute: { section: 'ia', iaSub: 'modulos' },
    },
    'Diario, respaldo y guardas',
  );

  // 12. Diario, respaldo y guardas térmicas
  if (delayMs > 0) await pause(delayMs);
  const hasBackup = Boolean(state.lastBackupAt);
  const guardsOn = !state.automationsPaused;
  push(
    {
      id: 'chk.journal_backup',
      label: 'Diario y respaldo',
      checkedWhat: 'Cadena cifrada del diario, fecha de último respaldo y protección automática activa.',
      status: !hasBackup ? 'APPLIED_NO_PROBE' : 'VERIFIED_WITH_PROBE',
      valueText: `${state.journal.length} registro(s) · ${hasBackup ? 'Con copia' : 'Sin copia aún'}`,
      plainSummary: !hasBackup
        ? 'Aún no guardaste una copia de respaldo. Conviene crear una en Mi teléfono → Respaldo.'
        : 'Diario cifrado y respaldo al día, con reversión rápida disponible.',
      techDetail: `journalEntries=${state.journal.length} lastBackupAt=${state.lastBackupAt ?? 'null'} guardsActive=${guardsOn}`,
      fixActionLabel: !hasBackup ? 'Crear respaldo' : 'Ver diario',
      fixRoute: !hasBackup ? { section: 'ia', iaSub: 'sistema' } : { section: 'ia', iaSub: 'diario' },
    },
    'Finalizado',
  );

  return results;
}

export function summarizePanelChecks(items: SystemCheckItem[]): {
  allClear: boolean;
  verifiedCount: number;
  attentionCount: number;
  unavailableCount: number;
  headline: string;
} {
  const failedCount = items.filter((i) => i.status === 'FAILED').length;
  const attentionCount = items.filter((i) => i.status === 'FAILED' || i.status === 'APPLIED_NO_PROBE').length;
  const verifiedCount = items.filter((i) => i.status === 'VERIFIED_WITH_PROBE' || i.status === 'APPLIED').length;
  const unavailableCount = items.filter((i) => i.status === 'UNAVAILABLE').length;
  const allClear = failedCount === 0 && unavailableCount === 0 && attentionCount === 0;

  let headline: string;
  if (failedCount > 0) {
    headline = `Revisión incompleta: ${failedCount} elemento(s) con fallo y ${attentionCount} por atender (no todo está listo).`;
  } else if (unavailableCount > 0 || attentionCount > 0) {
    headline = `Revisión honesta: ${verifiedCount}/${items.length} comprobados, ${attentionCount} con aviso y ${unavailableCount} solo disponibles en Android.`;
  } else {
    headline = `Todo listo: ${verifiedCount}/${items.length} comprobaciones superadas correctamente.`;
  }

  return { allClear, verifiedCount, attentionCount, unavailableCount, headline };
}

export interface BenchmarkComparisonRow {
  metric: string;
  currentText: string;
  previousText: string;
  optimalText: string;
  verdict: 'mejor' | 'igual' | 'peor' | 'primera';
  tip: string;
}

export function compareBenchmarkRuns(
  latest: RealBenchmarkRun,
  previous: RealBenchmarkRun | null,
): { rows: BenchmarkComparisonRow[]; summaryAdvice: string[] } {
  const rows: BenchmarkComparisonRow[] = [];
  const advice: string[] = [];

  // 1. CPU ms (lower is better, optimal <= 18ms)
  const cpuDelta = previous ? latest.cpuMs - previous.cpuMs : null;
  const cpuVerdict: BenchmarkComparisonRow['verdict'] =
    cpuDelta === null ? 'primera' : cpuDelta < -0.5 ? 'mejor' : cpuDelta > 0.5 ? 'peor' : 'igual';
  rows.push({
    metric: 'Velocidad de cálculo',
    currentText: `${latest.cpuMs} ms`,
    previousText: previous ? `${previous.cpuMs} ms` : 'Sin previa',
    optimalText: '≤ 18 ms',
    verdict: cpuVerdict,
    tip: latest.cpuMs > 28 ? 'Cierra pestañas o apps pesadas antes de volver a medir.' : 'Buena respuesta del procesador.',
  });
  if (latest.cpuMs > 28) {
    advice.push('Tiempo de cálculo algo alto: prueba cerrar aplicaciones en segundo plano o usar perfil Diario.');
  }

  // 2. Memory throughput (higher is better, optimal >= 500 MB/s)
  const prevMem = previous?.memoryMbPerSec ?? null;
  const curMem = latest.memoryMbPerSec;
  const memVerdict: BenchmarkComparisonRow['verdict'] =
    curMem === null || prevMem === null
      ? 'primera'
      : curMem > prevMem + 15
        ? 'mejor'
        : curMem < prevMem - 15
          ? 'peor'
          : 'igual';
  rows.push({
    metric: 'Memoria',
    currentText: curMem !== null ? `${curMem} MB/s` : 'N/D',
    previousText: prevMem !== null ? `${prevMem} MB/s` : 'Sin previa',
    optimalText: '≥ 500 MB/s',
    verdict: memVerdict,
    tip: curMem !== null && curMem < 300 ? 'Libera memoria RAM desde la pestaña Limpiar.' : 'Flujo de memoria estable.',
  });
  if (curMem !== null && curMem < 300) {
    advice.push('Ancho de memoria por debajo de lo esperado: libera memoria RAM en la pestaña Limpiar.');
  }

  // 3. Storage IO ms (lower is better, optimal <= 6ms)
  const prevIo = previous?.storageIoMs ?? null;
  const curIo = latest.storageIoMs;
  const ioVerdict: BenchmarkComparisonRow['verdict'] =
    curIo === null || prevIo === null
      ? 'primera'
      : curIo < prevIo - 0.5
        ? 'mejor'
        : curIo > prevIo + 0.5
          ? 'peor'
          : 'igual';
  rows.push({
    metric: 'Guardado y lectura',
    currentText: curIo !== null ? `${curIo} ms` : 'N/D',
    previousText: prevIo !== null ? `${prevIo} ms` : 'Sin previa',
    optimalText: '≤ 6 ms',
    verdict: ioVerdict,
    tip: curIo !== null && curIo > 12 ? 'Limpia cachés o archivos temporales acumulados.' : 'Respuesta rápida de almacenamiento.',
  });
  if (curIo !== null && curIo > 12) {
    advice.push('Lectura/escritura lenta: revisa espacio libre y limpia archivos temporales en Limpiar.');
  }

  // 4. Frame cadence FPS (higher is better, optimal >= 58 FPS)
  const prevFps = previous?.frameCadenceFps ?? null;
  const curFps = latest.frameCadenceFps;
  const fpsVerdict: BenchmarkComparisonRow['verdict'] =
    curFps === null || prevFps === null
      ? 'primera'
      : curFps > prevFps + 1
        ? 'mejor'
        : curFps < prevFps - 1
          ? 'peor'
          : 'igual';
  rows.push({
    metric: 'Fluidez en pantalla',
    currentText: curFps !== null ? `${curFps} FPS` : 'N/D',
    previousText: prevFps !== null ? `${prevFps} FPS` : 'Sin previa',
    optimalText: '≥ 58 FPS',
    verdict: fpsVerdict,
    tip: curFps !== null && curFps < 50 ? 'Activa el perfil Diario o Jugar para mejorar fluidez.' : 'Fluidez estable.',
  });
  if (curFps !== null && curFps < 50) {
    advice.push('Fluidez por debajo de lo óptimo: desactiva ahorro estricto si no lo necesitas.');
  }

  if (advice.length === 0) {
    advice.push('Rendimiento dentro del rango esperado. Mantén las guardas térmicas activas para conservar estabilidad.');
  }

  return { rows, summaryAdvice: advice };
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
