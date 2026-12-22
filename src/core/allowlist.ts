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

  // Check blacklist entries that are still protected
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

  return {
    allowed: true,
    reason: `Autorizado por regla ${matched.id} (${matched.risk}).`,
    matchedRule: matched,
  };
}

export function hasInjectionChars(value: string): boolean {
  return INJECTION_PATTERN.test(value);
}

export function computeHealthScore(params: {
  tempC: number;
  batteryPct: number;
  charging: boolean;
  ramUsedGb: number;
  ramTotalGb: number;
  storageUsedGb: number;
  storageTotalGb: number;
  privateDnsHost: string;
  privateDnsProtected: boolean;
  animationScale: string;
  wifiScanThrottling: boolean;
  privilegeMode: string;
  riskPackagesCount: number;
}): { score: number; deductions: { label: string; points: number; fixHint: string }[] } {
  let score = 100;
  const deductions: { label: string; points: number; fixHint: string }[] = [];

  if (params.tempC >= 42) {
    score -= 22;
    deductions.push({
      label: `Temperatura crítica (${params.tempC} °C)`,
      points: -22,
      fixHint: 'Guardas térmicas activas: esperar enfriamiento antes de escrituras.',
    });
  } else if (params.tempC >= 39) {
    score -= 10;
    deductions.push({
      label: `Temperatura en precaución (${params.tempC} °C)`,
      points: -10,
      fixHint: 'fstrim e inferencia local suspendidos temporalmente.',
    });
  }

  const storageRatio = params.storageTotalGb > 0 ? params.storageUsedGb / params.storageTotalGb : 0;
  if (storageRatio > 0.85) {
    score -= 14;
    deductions.push({
      label: `Almacenamiento elevado (${Math.round(storageRatio * 100)}%)`,
      points: -14,
      fixHint: 'Limpiar caché segura o revisar archivos duplicados.',
    });
  } else if (storageRatio > 0.72) {
    score -= 6;
    deductions.push({
      label: `Almacenamiento moderado (${Math.round(storageRatio * 100)}%)`,
      points: -6,
      fixHint: 'Ejecutar análisis de almacenamiento cuando haya ≥30% de batería.',
    });
  }

  const ramRatio = params.ramTotalGb > 0 ? params.ramUsedGb / params.ramTotalGb : 0;
  if (ramRatio > 0.82) {
    score -= 8;
    deductions.push({
      label: `Presión de memoria RAM (${Math.round(ramRatio * 100)}%)`,
      points: -8,
      fixHint: 'Revisar apps en segundo plano en Auditoría.',
    });
  }

  if (!params.privateDnsProtected || !params.privateDnsHost) {
    score -= 7;
    deductions.push({
      label: 'DNS privado sin protección fijada',
      points: -7,
      fixHint: 'Protege tu DNS personal sin reemplazarlo silenciosamente.',
    });
  }

  if (params.animationScale === '1.0') {
    score -= 4;
    deductions.push({
      label: 'Escalas de animación en 1.0x',
      points: -4,
      fixHint: 'Todo listo ajusta a 0.5x reversible con P-S-E-V-J.',
    });
  }

  if (!params.wifiScanThrottling) {
    score -= 5;
    deductions.push({
      label: 'Limitación de escaneo Wi-Fi desactivada',
      points: -5,
      fixHint: 'Activar ahorro de escaneo Wi-Fi en segundo plano.',
    });
  }

  if (params.riskPackagesCount > 0) {
    const pts = Math.min(12, params.riskPackagesCount * 4);
    score -= pts;
    deductions.push({
      label: `${params.riskPackagesCount} paquete(s) con permisos/autostart sin contener`,
      points: -pts,
      fixHint: 'Revisar y aplicar App Ops / Standby Bucket en Auditoría.',
    });
  }

  if (params.batteryPct < 20 && !params.charging) {
    score -= 6;
    deductions.push({
      label: `Batería baja (${params.batteryPct}%)`,
      points: -6,
      fixHint: 'Activar perfil Ahorro; fstrim requiere ≥30% o carga.',
    });
  }

  if (params.privilegeMode === 'none') {
    score -= 4;
    deductions.push({
      label: 'Modo sin Shizuku (solo lectura UID 2000)',
      points: -4,
      fixHint: 'Diagnóstico, IA local y temas siguen 100% operativos.',
    });
  }

  return { score: Math.max(0, Math.min(100, score)), deductions };
}
