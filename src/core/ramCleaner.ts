/**
 * Atlas Core — Boost Agresivo de RAM y cachés (Suave / Fuerte / Máxima).
 * En la vista previa web solo simula el flujo de interfaz y marca honestamente
 * que el cierre real de apps y la lectura real de RAM ocurren en el APK Android.
 */

export type RamCleanerLevel = 'suave' | 'fuerte' | 'maxima';

export interface ProtectedRamApp {
  id: string;
  name: string;
  category: 'banco' | 'mensajeria' | 'sistema';
}

export const PROTECTED_RAM_APPS: ProtectedRamApp[] = [
  { id: 'app.bank.main', name: 'Aplicaciones de banca / finanzas', category: 'banco' },
  { id: 'app.chat.whatsapp', name: 'WhatsApp y mensajería principal', category: 'mensajeria' },
  { id: 'app.chat.telegram', name: 'Telegram', category: 'mensajeria' },
  { id: 'com.atlascore.android', name: 'Atlas Core', category: 'sistema' },
  { id: 'android.system.ui', name: 'Barra del sistema y servicios vitales', category: 'sistema' },
];

export interface RamBoostAppPreview {
  packageName: string;
  label: string;
  isSystem: boolean;
  reason: string;
}

export interface RamCleanResult {
  level: RamCleanerLevel;
  freedGb: number;
  closedCount: number;
  protectedSkippedCount: number;
  thermalBlocked: boolean;
  batteryBlocked: boolean;
  isWebPreviewOnly: boolean;
  closedPreview: RamBoostAppPreview[];
  nonClosablePreview: RamBoostAppPreview[];
  message: string;
}

export function evaluateRamCleanGuards(
  tempC: number | null,
  batteryPct: number | null,
  charging: boolean | null,
  level: RamCleanerLevel,
): { blocked: boolean; reason: string | null } {
  // En Máxima el usuario decide tras doble confirmación (sin bloqueo automático).
  if (level === 'maxima') {
    return { blocked: false, reason: null };
  }
  if (tempC !== null && tempC >= 42) {
    return { blocked: true, reason: `Temperatura crítica (${tempC} °C). Niveles Suave/Fuerte pausados por seguridad térmica.` };
  }
  if (batteryPct !== null && batteryPct <= 15 && charging !== true) {
    return { blocked: true, reason: `Batería muy baja (${batteryPct}%) sin carga. Conecta el cargador antes de ejecutar ${level}.` };
  }
  return { blocked: false, reason: null };
}

export function executeRamCleanup(
  level: RamCleanerLevel,
  _currentRamUsedGb: number | null,
  _ramTotalGb: number | null,
  tempC: number | null,
  batteryPct: number | null,
  charging: boolean | null,
  confirmedRisk: boolean,
  includeGamesInMaxima: boolean = false,
): RamCleanResult {
  const guard = evaluateRamCleanGuards(tempC, batteryPct, charging, level);
  if (guard.blocked) {
    return {
      level,
      freedGb: 0,
      closedCount: 0,
      protectedSkippedCount: PROTECTED_RAM_APPS.length,
      thermalBlocked: true,
      batteryBlocked: false,
      isWebPreviewOnly: true,
      closedPreview: [],
      nonClosablePreview: [],
      message: guard.reason ?? 'Bloqueado por guardas de seguridad.',
    };
  }

  if (!confirmedRisk) {
    return {
      level,
      freedGb: 0,
      closedCount: 0,
      protectedSkippedCount: 0,
      thermalBlocked: false,
      batteryBlocked: false,
      isWebPreviewOnly: true,
      closedPreview: [],
      nonClosablePreview: [],
      message:
        level === 'maxima'
          ? 'El nivel Máxima intenta cerrar todas las apps de usuario y sistema cerrables: requiere doble confirmación explícita.'
          : 'Confirmación explícita requerida: no se cerró ninguna app.',
    };
  }

  const closedPreview: RamBoostAppPreview[] =
    level === 'suave'
      ? [
          { packageName: 'usuario.segundo_plano', label: 'Apps inactivas de usuario (en APK)', isSystem: false, reason: 'Cierre en segundo plano (sin afectar esenciales)' },
        ]
      : level === 'fuerte'
        ? [
            { packageName: 'usuario.no_esencial', label: 'Apps de usuario abiertas (en APK)', isSystem: false, reason: 'force-stop vía Shizuku o API estándar' },
            { packageName: 'sistema.cache', label: 'Caché interna del sistema (en APK)', isSystem: true, reason: 'pm trim-caches 256M internal' },
          ]
        : [
            { packageName: 'usuario.todas', label: 'Todas las apps de usuario cerrables (en APK)', isSystem: false, reason: 'force-stop vía Shizuku (el usuario asume el riesgo)' },
            { packageName: 'sistema.cerrables', label: 'Apps de sistema no persistentes (en APK)', isSystem: true, reason: 'force-stop vía Shizuku + am kill-all + trim-caches 512M' },
            ...(includeGamesInMaxima
              ? [{ packageName: 'juegos.abiertos', label: 'Juegos abiertos (en APK, sin inyección)', isSystem: false, reason: 'Solo cierre de proceso normal; cero inyección' }]
              : []),
          ];

  const nonClosablePreview: RamBoostAppPreview[] = [
    { packageName: 'com.atlascore.android', label: 'Atlas Core', isSystem: false, reason: 'Es la propia aplicación Atlas Core' },
    { packageName: 'android', label: 'Núcleo Android', isSystem: true, reason: 'Proceso raíz del sistema operativo (no cerrable)' },
    ...(level !== 'maxima'
      ? [{ packageName: 'sistema.base', label: 'Apps de sistema', isSystem: true, reason: 'Solo se intentan en nivel Máxima' }]
      : [{ packageName: 'sistema.persistentes', label: 'Servicios FLAG_PERSISTENT', isSystem: true, reason: 'Android/OEM los reinicia automáticamente' }]),
    ...(!(level === 'maxima' && includeGamesInMaxima)
      ? [{ packageName: 'juegos.detectados', label: 'Juegos detectados', isSystem: false, reason: 'Excluidos por defecto (nunca se inyecta en juegos)' }]
      : []),
  ];

  const levelLabel = level === 'suave' ? 'Suave' : level === 'fuerte' ? 'Fuerte' : 'Máxima';

  return {
    level,
    freedGb: 0,
    closedCount: 0,
    protectedSkippedCount: nonClosablePreview.length,
    thermalBlocked: false,
    batteryBlocked: false,
    isWebPreviewOnly: true,
    closedPreview,
    nonClosablePreview,
    message: `Vista previa [${levelLabel}]: el navegador no puede cerrar apps Android ni medir RAM real. En el APK Android mide MemoryInfo antes/después, intenta cerrar las apps según este nivel y registra la lista real en el Diario.`,
  };
}
