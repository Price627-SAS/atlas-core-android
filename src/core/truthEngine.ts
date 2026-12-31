/**
 * Atlas Core v4.4.0 — Fase 2 "Verdad del motor" (Espejo web 1:1 con TruthEngineContracts.kt)
 * Fuente única de verdad para semáforo honesto, Shizuku, batería, térmica, pantalla,
 * contratos de redirección OEM y matriz de compatibilidad (Honor / Samsung / Xiaomi / Pixel / Motorola).
 */

export type TrafficLightStatus =
  | 'VERIFIED_GREEN'
  | 'UNVERIFIED_YELLOW'
  | 'UNAVAILABLE_GRAY'
  | 'FAILED_RED';

export const TRAFFIC_LIGHT_META: Record<
  TrafficLightStatus,
  {
    beginnerLabel: string;
    advancedLabel: string;
    countsAsVerified: boolean;
    colorVar: string;
    softBgVar: string;
  }
> = {
  VERIFIED_GREEN: {
    beginnerLabel: 'Comprobado',
    advancedLabel: 'VERIFIED_GREEN (read-back OK)',
    countsAsVerified: true,
    colorVar: 'var(--ac-ok)',
    softBgVar: 'var(--ac-ok-soft)',
  },
  UNVERIFIED_YELLOW: {
    beginnerLabel: 'Sin comprobar',
    advancedLabel: 'UNVERIFIED_YELLOW (sin sonda)',
    countsAsVerified: false,
    colorVar: 'var(--ac-warn)',
    softBgVar: 'var(--ac-warn-soft)',
  },
  UNAVAILABLE_GRAY: {
    beginnerLabel: 'No disponible',
    advancedLabel: 'UNAVAILABLE_GRAY (no expuesto)',
    countsAsVerified: false,
    colorVar: 'var(--ac-ink-muted)',
    softBgVar: 'var(--ac-surface-2)',
  },
  FAILED_RED: {
    beginnerLabel: 'Falló',
    advancedLabel: 'FAILED_RED (con causa)',
    countsAsVerified: false,
    colorVar: 'var(--ac-danger)',
    softBgVar: 'var(--ac-danger-soft)',
  },
};

export function resolveTrafficLight(params: {
  applied: boolean;
  readBackConfirmed: boolean;
  available?: boolean;
  failed?: boolean;
}): TrafficLightStatus {
  if (params.available === false) return 'UNAVAILABLE_GRAY';
  if (params.failed) return 'FAILED_RED';
  if (params.applied && params.readBackConfirmed) return 'VERIFIED_GREEN';
  if (params.applied) return 'UNVERIFIED_YELLOW';
  return 'UNAVAILABLE_GRAY';
}

export interface FunctionContract {
  id: string;
  title: string;
  whatChanges: string;
  previousValue: string;
  nextValue: string;
  howToRevert: string;
  requiredPermission: string;
  readBackVerified: boolean;
  status: TrafficLightStatus;
  causeDetail?: string;
}

export type BatteryFlowState = 'CHARGING' | 'DISCHARGING' | 'FULL' | 'NOT_CHARGING' | 'UNKNOWN';

export interface UnifiedBatteryTruth {
  percent: number | null;
  state: BatteryFlowState;
  statusLabel: string;
  detailLabel: string;
}

/**
 * Derivación única de batería: nunca muestra simultáneamente "En uso" y "En descarga".
 */
export function deriveBatteryTruth(params: {
  percent: number | null;
  charging: boolean | null;
  isFull?: boolean;
  pluggedButNotCharging?: boolean;
}): UnifiedBatteryTruth {
  const { percent, charging, isFull = false, pluggedButNotCharging = false } = params;
  if (percent === null || !Number.isFinite(percent) || percent < 0 || percent > 100) {
    return {
      percent: null,
      state: 'UNKNOWN',
      statusLabel: 'No disponible',
      detailLabel: 'El navegador no expone la batería real; la app Android sí.',
    };
  }
  const rounded = Math.round(percent);
  const state: BatteryFlowState =
    isFull || (charging === true && rounded >= 100)
      ? 'FULL'
      : charging === true
        ? 'CHARGING'
        : pluggedButNotCharging
          ? 'NOT_CHARGING'
          : 'DISCHARGING';

  const labels: Record<BatteryFlowState, string> = {
    FULL: 'Carga completa',
    CHARGING: 'Cargando',
    NOT_CHARGING: 'Conectado sin cargar',
    DISCHARGING: 'En descarga',
    UNKNOWN: 'No disponible',
  };
  const details: Record<BatteryFlowState, string> = {
    FULL: `Batería llena (${rounded}%).`,
    CHARGING: `Recibiendo carga (${rounded}%).`,
    NOT_CHARGING: `Conectado sin carga activa (${rounded}%).`,
    DISCHARGING: `Alimentando el dispositivo (${rounded}%).`,
    UNKNOWN: 'No disponible en este navegador.',
  };

  return {
    percent: rounded,
    state,
    statusLabel: labels[state],
    detailLabel: details[state],
  };
}

export type ShizukuHealthState =
  | 'ACTIVE_UID2000'
  | 'PERMISSION_DENIED'
  | 'NOT_RUNNING'
  | 'NOT_INSTALLED'
  | 'UNKNOWN';

export interface UnifiedShizukuTruth {
  state: ShizukuHealthState;
  ready: boolean;
  shortBadge: string;
  plainLabel: string;
  techDetail: string;
  trafficLight: TrafficLightStatus;
}

/**
 * Fuente única para el estado del asistente de permisos.
 * En la vista web nunca finge un permiso real activo del teléfono.
 */
export function deriveShizukuTruth(params: {
  installed: boolean;
  binderAlive: boolean;
  permissionGranted: boolean;
  permissionDeniedByUser?: boolean;
  isWebPreview?: boolean;
}): UnifiedShizukuTruth {
  if (params.isWebPreview) {
    return {
      state: 'UNKNOWN',
      ready: false,
      shortBadge: 'Solo en la app',
      plainLabel: 'La conexión real del asistente se comprueba en la app Android.',
      techDetail: 'Vista previa web: no disponible en web, sí en la app Android.',
      trafficLight: 'UNAVAILABLE_GRAY',
    };
  }
  if (params.binderAlive && params.permissionGranted) {
    return {
      state: 'ACTIVE_UID2000',
      ready: true,
      shortBadge: 'Asistente activo',
      plainLabel: 'Listo para aplicar ajustes verificados.',
      techDetail: 'Shizuku Binder activo · UID 2000 · permiso concedido',
      trafficLight: 'VERIFIED_GREEN',
    };
  }
  if (params.binderAlive && params.permissionDeniedByUser) {
    return {
      state: 'PERMISSION_DENIED',
      ready: false,
      shortBadge: 'Permiso denegado',
      plainLabel: 'Rechazaste el permiso; toca para volver a pedirlo manualmente.',
      techDetail: 'Shizuku Binder activo · DENIED (sin fallback silencioso)',
      trafficLight: 'FAILED_RED',
    };
  }
  if (params.binderAlive) {
    return {
      state: 'NOT_RUNNING',
      ready: false,
      shortBadge: 'Falta autorizar',
      plainLabel: 'El asistente está encendido; falta autorizarlo.',
      techDetail: 'Shizuku Binder activo · permiso pendiente',
      trafficLight: 'UNVERIFIED_YELLOW',
    };
  }
  if (params.installed) {
    return {
      state: 'NOT_RUNNING',
      ready: false,
      shortBadge: 'Asistente pausado',
      plainLabel: 'Instalado pero aún no iniciado.',
      techDetail: 'Shizuku instalado · Binder inactivo',
      trafficLight: 'UNAVAILABLE_GRAY',
    };
  }
  return {
    state: 'NOT_INSTALLED',
    ready: false,
    shortBadge: 'Solo lectura',
    plainLabel: 'Puedes usar funciones seguras sin asistente.',
    techDetail: 'Shizuku no instalado · modo solo lectura',
    trafficLight: 'UNAVAILABLE_GRAY',
  };
}

export const THERMAL_NORMAL_MAX_C = 38.0;
export const THERMAL_CRITICAL_MIN_C = 42.0;

export interface UnifiedThermalTruth {
  tempCelsius: number | null;
  level: 'normal' | 'caution' | 'critical' | 'unavailable';
  label: string;
  shouldPauseHeavyTasks: boolean;
  plainAdvice: string;
  trafficLight: TrafficLightStatus;
}

/**
 * Fuente única de umbrales térmicos (idéntica a ThermalGuard.kt).
 * Garantiza que 29 °C nunca figure en pausa por calor cuando Normal ≤ 38 °C.
 */
export function deriveThermalTruth(tempCelsius: number | null): UnifiedThermalTruth {
  if (tempCelsius === null || !Number.isFinite(tempCelsius) || tempCelsius <= 0) {
    return {
      tempCelsius: null,
      level: 'unavailable',
      label: 'No disponible',
      shouldPauseHeavyTasks: false,
      plainAdvice: 'No disponible en web, sí en la app Android.',
      trafficLight: 'UNAVAILABLE_GRAY',
    };
  }
  if (tempCelsius >= THERMAL_CRITICAL_MIN_C) {
    return {
      tempCelsius,
      level: 'critical',
      label: 'Crítico (≥42 °C)',
      shouldPauseHeavyTasks: true,
      plainAdvice: 'El equipo está muy caliente. Pausamos tareas pesadas para proteger tu batería y pantalla.',
      trafficLight: 'FAILED_RED',
    };
  }
  if (tempCelsius > THERMAL_NORMAL_MAX_C) {
    return {
      tempCelsius,
      level: 'caution',
      label: 'Precaución (38.1–41.9 °C)',
      shouldPauseHeavyTasks: true,
      plainAdvice: 'La temperatura está subiendo. Conviene pausar pruebas y tareas exigentes unos minutos.',
      trafficLight: 'UNVERIFIED_YELLOW',
    };
  }
  return {
    tempCelsius,
    level: 'normal',
    label: 'Normal (≤38 °C)',
    shouldPauseHeavyTasks: false,
    plainAdvice: 'Temperatura fresca y segura para usar tu equipo con normalidad.',
    trafficLight: 'VERIFIED_GREEN',
  };
}

export function resolveEffectiveThermalPause(
  tempCelsius: number | null,
  persistedPausedByThermal: boolean,
  manualUserPause = false,
): boolean {
  if (manualUserPause) return true;
  const truth = deriveThermalTruth(tempCelsius);
  if (truth.shouldPauseHeavyTasks) return true;
  if (truth.level === 'normal') return false;
  return persistedPausedByThermal;
}

export interface UnifiedDisplayTruth {
  widthPx: number;
  heightPx: number;
  resolutionLabel: string;
  dpi: number;
  smallestWidthDp: number;
  coherenceExplanation: string;
}

export function deriveDisplayTruth(params: {
  widthPx: number;
  heightPx: number;
  dpi: number;
  overridden?: boolean;
}): UnifiedDisplayTruth {
  const safeW = Math.max(480, Math.round(params.widthPx));
  const safeH = Math.max(800, Math.round(params.heightPx));
  const safeDpi = Math.max(120, Math.min(960, Math.round(params.dpi)));
  const minSide = Math.min(safeW, safeH);
  const smallestWidthDp = Math.round((minSide * 160) / safeDpi);
  return {
    widthPx: safeW,
    heightPx: safeH,
    resolutionLabel: `${safeW}×${safeH}`,
    dpi: safeDpi,
    smallestWidthDp,
    coherenceExplanation: `Con ancho de ${minSide} px y densidad ${safeDpi} dpi, el ancho útil resulta ${smallestWidthDp} dp.${
      params.overridden ? ' Ajuste manual activo; reversible en cualquier momento.' : ' Valores nativos del panel.'
    }`,
  };
}

export type RedirectDestinationId =
  | 'running_services'
  | 'battery_optimization'
  | 'app_permissions'
  | 'accessibility'
  | 'private_dns'
  | 'display'
  | 'apps_list'
  | 'data_usage'
  | 'notifications'
  | 'developer_options';

export interface RedirectContract {
  id: RedirectDestinationId;
  label: string;
  primaryRoute: string;
  honorNote: string;
  isDirectOnHonor: boolean;
  webAvailabilityNote: string;
}

export const REDIRECT_CONTRACTS: RedirectContract[] = [
  {
    id: 'running_services',
    label: 'Servicios en ejecución',
    primaryRoute: 'com.android.settings.Settings$RunningServicesActivity',
    honorNote: 'En MagicOS puede bloquear el salto directo; abre Opciones de desarrollador con aviso honesto.',
    isDirectOnHonor: false,
    webAvailabilityNote: 'No disponible en web, sí en la app Android.',
  },
  {
    id: 'battery_optimization',
    label: 'Batería sin restricciones',
    primaryRoute: 'android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS',
    honorNote: 'Si el fabricante oculta el acceso directo, abre la ficha de la app para ajustarlo en Batería.',
    isDirectOnHonor: true,
    webAvailabilityNote: 'No disponible en web, sí en la app Android.',
  },
  {
    id: 'app_permissions',
    label: 'Permisos de Atlas Core',
    primaryRoute: 'android.settings.APPLICATION_DETAILS_SETTINGS',
    honorNote: 'Abre la ficha directa de Atlas Core en MagicOS y AOSP.',
    isDirectOnHonor: true,
    webAvailabilityNote: 'No disponible en web, sí en la app Android.',
  },
  {
    id: 'accessibility',
    label: 'Accesibilidad',
    primaryRoute: 'android.settings.ACCESSIBILITY_SETTINGS',
    honorNote: 'Opcional para detectar cuándo abres un juego.',
    isDirectOnHonor: true,
    webAvailabilityNote: 'No disponible en web, sí en la app Android.',
  },
  {
    id: 'private_dns',
    label: 'Filtro seguro de internet',
    primaryRoute: 'com.android.settings.Settings$NetworkDashboardActivity',
    honorNote: 'MagicOS ubica esta opción en Más conexiones → DNS privado.',
    isDirectOnHonor: false,
    webAvailabilityNote: 'No disponible en web, sí en la app Android.',
  },
  {
    id: 'display',
    label: 'Pantalla',
    primaryRoute: 'android.settings.DISPLAY_SETTINGS',
    honorNote: 'Abre el panel nativo de brillo, texto y fluidez.',
    isDirectOnHonor: true,
    webAvailabilityNote: 'No disponible en web, sí en la app Android.',
  },
  {
    id: 'apps_list',
    label: 'Aplicaciones',
    primaryRoute: 'android.settings.APPLICATION_SETTINGS',
    honorNote: 'Lista general de aplicaciones instaladas.',
    isDirectOnHonor: true,
    webAvailabilityNote: 'No disponible en web, sí en la app Android.',
  },
  {
    id: 'data_usage',
    label: 'Uso de datos',
    primaryRoute: 'android.settings.DATA_USAGE_SETTINGS',
    honorNote: 'Alternativa: Redes inalámbricas si el fabricante lo oculta.',
    isDirectOnHonor: true,
    webAvailabilityNote: 'No disponible en web, sí en la app Android.',
  },
  {
    id: 'notifications',
    label: 'Notificaciones',
    primaryRoute: 'android.settings.APP_NOTIFICATION_SETTINGS',
    honorNote: 'Configura los avisos discretos de Atlas Core.',
    isDirectOnHonor: true,
    webAvailabilityNote: 'No disponible en web, sí en la app Android.',
  },
  {
    id: 'developer_options',
    label: 'Opciones de desarrollador',
    primaryRoute: 'android.settings.APPLICATION_DEVELOPMENT_SETTINGS',
    honorNote: 'Si aún está oculto, abre Acerca del teléfono con guía de 7 toques.',
    isDirectOnHonor: true,
    webAvailabilityNote: 'No disponible en web, sí en la app Android.',
  },
];

export interface OemCompatRowV44 {
  id: string;
  vendor: string;
  skin: string;
  features: {
    feature: string;
    status: TrafficLightStatus;
    note: string;
    alternative: string;
  }[];
}

export const OEM_COMPAT_MATRIX_V44: OemCompatRowV44[] = [
  {
    id: 'honor',
    vendor: 'Honor',
    skin: 'MagicOS',
    features: [
      { feature: 'Animaciones y escala', status: 'VERIFIED_GREEN', note: 'Compatible con asistente de permisos.', alternative: 'Ajuste manual en Opciones de desarrollador.' },
      { feature: 'Servicios en ejecución', status: 'UNVERIFIED_YELLOW', note: 'MagicOS puede bloquear el salto directo.', alternative: 'Abrir Opciones de desarrollador manualmente.' },
      { feature: 'Carpetas Android/data', status: 'UNVERIFIED_YELLOW', note: 'Requiere permiso de carpeta autorizada.', alternative: 'Usar selector de carpeta o limpieza del sistema.' },
      { feature: 'Reinicio barra superior', status: 'FAILED_RED', note: 'Bloqueado sin permisos profundos.', alternative: 'Contraer cortina o bloquear pantalla.' },
    ],
  },
  {
    id: 'samsung',
    vendor: 'Samsung',
    skin: 'One UI',
    features: [
      { feature: 'Animaciones y red', status: 'VERIFIED_GREEN', note: 'Compatible con asistente de permisos.', alternative: 'Ajustes de pantalla y conexiones.' },
      { feature: 'Fluidez de pantalla', status: 'UNVERIFIED_YELLOW', note: 'El modo adaptativo puede restaurarse.', alternative: 'Elegir fluidez en Pantalla.' },
      { feature: 'Apps sin suspensión', status: 'UNAVAILABLE_GRAY', note: 'No verificable por lectura automática.', alternative: 'Añadir en Cuidado del dispositivo.' },
    ],
  },
  {
    id: 'xiaomi',
    vendor: 'Xiaomi / Redmi / POCO',
    skin: 'HyperOS / MIUI',
    features: [
      { feature: 'Escritura de ajustes', status: 'UNVERIFIED_YELLOW', note: 'Exige ajustes de seguridad USB activos.', alternative: 'Activar casilla en Opciones de desarrollador.' },
      { feature: 'Inicio automático', status: 'UNAVAILABLE_GRAY', note: 'No verificable automáticamente.', alternative: 'Activar en Seguridad → Inicio automático.' },
      { feature: 'Reinicio barra superior', status: 'FAILED_RED', note: 'Restringido por el fabricante.', alternative: 'Usar atajo de pantalla segura.' },
    ],
  },
  {
    id: 'pixel',
    vendor: 'Google Pixel',
    skin: 'Pixel UI (AOSP)',
    features: [
      { feature: 'Ajustes y filtro de red', status: 'VERIFIED_GREEN', note: 'Referencia principal compatible.', alternative: 'Reversión inmediata desde el Diario.' },
      { feature: 'Servicios en ejecución', status: 'VERIFIED_GREEN', note: 'Acceso directo estándar.', alternative: 'Opciones de desarrollador.' },
      { feature: 'Kernel / procesador', status: 'UNAVAILABLE_GRAY', note: 'Solo lectura sin root.', alternative: 'Usar perfiles de energía.' },
    ],
  },
  {
    id: 'motorola',
    vendor: 'Motorola',
    skin: 'MyUX / Hello UI',
    features: [
      { feature: 'Ajustes y pantalla', status: 'VERIFIED_GREEN', note: 'Muy cercano a Android estándar.', alternative: 'Ajustes → Pantalla.' },
      { feature: 'Fluidez máxima', status: 'UNVERIFIED_YELLOW', note: 'Depende del selector del panel.', alternative: 'Pantalla → Frecuencia de actualización.' },
    ],
  },
];

export function getGreetingByHour(hour: number): string {
  if (hour >= 5 && hour < 12) return 'Buenos días';
  if (hour >= 12 && hour < 19) return 'Buenas tardes';
  return 'Buenas noches';
}
