import { AllowlistRule, BlacklistEntry, ThermalZone } from '../types/atlas';

const INJECTION_PATTERN = /[;&|`$<>\\!\n\r]/;

export interface ValidationResult {
  allowed: boolean;
  reason: string;
  matchedRule?: AllowlistRule;
}

export function getThermalZone(tempC: number): ThermalZone {
  if (tempC >= 42) return 'critical';
  if (tempC >= 39) return 'caution';
  return 'normal';
}

export function validateAllowlistCommand(
  command: string,
  rules: AllowlistRule[],
  blacklist: BlacklistEntry[],
): ValidationResult {
  const clean = command.trim();
  if (!clean) {
    return { allowed: false, reason: 'Comando vacío.' };
  }

  if (INJECTION_PATTERN.test(clean)) {
    return {
      allowed: false,
      reason: 'Rechazado por AllowlistExecutor: metacaracteres de inyección detectados.',
    };
  }

  for (const b of blacklist) {
    if (b.protected && clean.toLowerCase().includes(b.target.toLowerCase())) {
      return {
        allowed: false,
        reason: `Protegido por Lista Negra: ${b.target} (${b.reason}). Requiere doble confirmación para desbloquear.`,
      };
    }
  }

  const matched = rules.find((r) => {
    if (!r.enabled) return false;
    const expectedPrefix = `${r.prefix} ${r.subcommand}`.trim();
    return clean === expectedPrefix || clean.startsWith(`${expectedPrefix} `);
  });

  if (!matched) {
    return {
      allowed: false,
      reason: 'Comando fuera de la Lista Blanca activa o regla desactivada.',
    };
  }

  if (/^cmd game set\b/i.test(clean)) {
    const modeMatch = clean.match(/--mode\s+(\S+)/i);
    if (modeMatch && !['1', '2', '3'].includes(modeMatch[1])) {
      return {
        allowed: false,
        reason: `Android exige --mode numérico en cmd game set (1=estándar, 2=rendimiento, 3=batería); evita "${modeMatch[1]}" para prevenir NumberFormatException.`,
      };
    }
  }

  return {
    allowed: true,
    reason: `Autorizado por regla ${matched.id} (${matched.risk}).`,
    matchedRule: matched,
  };
}

export function hasInjectionChars(value: string): boolean {
  return INJECTION_PATTERN.test(value);
}

export function isValidAndroidPackageName(pkg: string): boolean {
  const trimmed = pkg.trim();
  return /^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$/.test(trimmed) && !INJECTION_PATTERN.test(trimmed);
}

/**
 * Mirrors AtlasDefaults.calculateHealthReport in AtlasModels.kt 1:1.
 * Never deducts points for animationScale == 1.0x or suggests 0.5x.
 */
export function computeHealthScore(params: {
  tempC: number;
  batteryPct: number;
  charging: boolean;
  ramUsedGb: number;
  ramTotalGb: number;
  storageUsedGb: number;
  storageTotalGb: number;
  privilegeMode: string;
}): { score: number; deductions: { label: string; points: number; fixHint: string }[] } {
  let score = 100;
  const deductions: { label: string; points: number; fixHint: string }[] = [];

  if (params.tempC >= 42) {
    score -= 28;
    deductions.push({
      label: `Temperatura crítica (≥42 °C)`,
      points: -28,
      fixHint: 'Deja reposar el equipo; escrituras bloqueadas.',
    });
  } else if (params.tempC > 38) {
    score -= 12;
    deductions.push({
      label: `Temperatura elevada (${params.tempC} °C)`,
      points: -12,
      fixHint: 'fstrim e inferencia pesada en pausa.',
    });
  }

  if (params.batteryPct >= 1 && params.batteryPct <= 20 && !params.charging) {
    score -= 15;
    deductions.push({
      label: `Batería baja (${params.batteryPct}%)`,
      points: -15,
      fixHint: 'Activa perfil Ahorro o conecta el cargador.',
    });
  }

  if (params.ramTotalGb > 0) {
    const ramRatio = params.ramUsedGb / params.ramTotalGb;
    if (ramRatio > 0.88) {
      score -= 14;
      deductions.push({
        label: `RAM muy ocupada (${Math.round(ramRatio * 100)}%)`,
        points: -14,
        fixHint: 'Cierra apps pesadas en segundo plano.',
      });
    } else if (ramRatio > 0.78) {
      score -= 6;
      deductions.push({
        label: `RAM moderada (${Math.round(ramRatio * 100)}%)`,
        points: -6,
        fixHint: 'Monitorea apps con autostart.',
      });
    }
  }

  if (params.storageTotalGb > 0) {
    const diskRatio = params.storageUsedGb / params.storageTotalGb;
    if (diskRatio > 0.90) {
      score -= 14;
      deductions.push({
        label: 'Almacenamiento casi lleno',
        points: -14,
        fixHint: 'Libera espacio antes de ejecutar fstrim.',
      });
    } else if (diskRatio > 0.80) {
      score -= 6;
      deductions.push({
        label: 'Almacenamiento >80%',
        points: -6,
        fixHint: 'Revisa descargas o archivos grandes.',
      });
    }
  }

  if (params.privilegeMode === 'none') {
    score -= 5;
    deductions.push({
      label: 'Sin Shizuku autorizado',
      points: -5,
      fixHint: 'Modo solo lectura UID 2000 activo.',
    });
  }

  return { score: Math.max(0, Math.min(100, score)), deductions };
}
