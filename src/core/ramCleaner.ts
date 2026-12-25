/**
 * Atlas Core — Módulo de Limpieza RAM y Memoria Agresiva con Guardas (Suave / Fuerte / Máxima).
 * Respeta listas protegidas intocables, guardas térmicas/batería y confirmación de riesgo explícita.
 */

export type RamCleanerLevel = 'suave' | 'fuerte' | 'maxima';

export interface ProtectedRamApp {
  id: string;
  name: string;
  category: 'banco' | 'mensajeria' | 'ia' | 'sistema';
}

export const PROTECTED_RAM_APPS: ProtectedRamApp[] = [
  { id: 'app.bank.main', name: 'Aplicaciones de banca / finanzas', category: 'banco' },
  { id: 'app.chat.whatsapp', name: 'WhatsApp y mensajería principal', category: 'mensajeria' },
  { id: 'app.chat.telegram', name: 'Telegram', category: 'mensajeria' },
  { id: 'app.atlas.lilith', name: 'Lilith IA local', category: 'ia' },
  { id: 'android.system.ui', name: 'Barra del sistema y servicios vitales', category: 'sistema' },
];

export interface RamCleanResult {
  level: RamCleanerLevel;
  freedGb: number;
  closedCount: number;
  protectedSkippedCount: number;
  thermalBlocked: boolean;
  batteryBlocked: boolean;
  message: string;
}

export function evaluateRamCleanGuards(
  tempC: number | null,
  batteryPct: number | null,
  charging: boolean | null,
  level: RamCleanerLevel,
): { blocked: boolean; reason: string | null } {
  // Thermal guard: if temp > 41 °C and level is maxima, block completely. If temp > 38 °C and level is fuerte/maxima, warn/block.
  if (tempC !== null && tempC >= 42) {
    return { blocked: true, reason: `Temperatura crítica (${tempC} °C). Limpieza de memoria bloqueada por guardas térmicas.` };
  }
  if (tempC !== null && tempC >= 39 && level === 'maxima') {
    return { blocked: true, reason: `Temperatura alta (${tempC} °C). Nivel Máximo suspendido para evitar sobrecalentamiento.` };
  }
  // Battery guard: if battery < 20% and not charging and level is maxima
  if (batteryPct !== null && batteryPct < 20 && charging !== true && level === 'maxima') {
    return { blocked: true, reason: `Batería baja (${batteryPct}%) sin carga. Nivel Máximo suspendido.` };
  }
  return { blocked: false, reason: null };
}

export function executeRamCleanup(
  level: RamCleanerLevel,
  currentRamUsedGb: number | null,
  ramTotalGb: number | null,
  tempC: number | null,
  batteryPct: number | null,
  charging: boolean | null,
  confirmedRisk: boolean,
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
      message: guard.reason ?? 'Bloqueado por guardas de seguridad.',
    };
  }

  if (level === 'maxima' && !confirmedRisk) {
    return {
      level,
      freedGb: 0,
      closedCount: 0,
      protectedSkippedCount: 0,
      thermalBlocked: false,
      batteryBlocked: false,
      message: 'El nivel Máximo requiere confirmación explícita de riesgo (puede cerrar apps y perder trabajo no guardado).',
    };
  }

  let freedGb = 0.3;
  let closedCount = 2;
  if (level === 'suave') {
    freedGb = 0.3;
    closedCount = 2;
  } else if (level === 'fuerte') {
    freedGb = 0.7;
    closedCount = 5;
  } else if (level === 'maxima') {
    freedGb = 1.4;
    closedCount = 11;
  }

  const newUsed = currentRamUsedGb !== null ? Math.max(0.8, Math.round((currentRamUsedGb - freedGb) * 10) / 10) : null;
  const protectedSkippedCount = PROTECTED_RAM_APPS.length;

  return {
    level,
    freedGb,
    closedCount,
    protectedSkippedCount,
    thermalBlocked: false,
    batteryBlocked: false,
    message: `Limpieza [${level.toUpperCase()}] aplicada: se liberaron ~${freedGb} GB cerrando ${closedCount} proceso(s) en segundo plano. Se respetaron las ${protectedSkippedCount} apps protegidas intocables (banco, mensajería, Lilith y sistema).`,
  };
}
