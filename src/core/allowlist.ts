import { AllowlistRule, BlacklistEntry, ThermalZone } from '../types/atlas';

const INJECTION_PATTERN = /[;&|`$<>\\!\n\r]/;

export interface ValidationResult {
  allowed: boolean;
  reason: string;
  matchedRule?: AllowlistRule;
}

export function getThermalZone(tempC: number | null): ThermalZone {
  if (tempC === null || Number.isNaN(tempC)) return 'normal';
  if (tempC >= 42) return 'critical';
  if (tempC >= 39) return 'caution';
  return 'normal';
}

const PROTECTED_FORCE_STOP_PACKAGES = new Set([
  'com.atlascore.android',
  'com.atlascore.android.debug',
  'moe.shizuku.privileged.api',
  'com.rosan.dhizuku',
  'com.android.systemui',
  'com.android.server.telecom',
  'com.android.phone',
  'com.android.settings',
  'com.google.android.marvin.talkback',
  'com.whatsapp',
  'com.whatsapp.w4b',
  'org.telegram.messenger',
  'com.google.android.apps.messaging',
  'android',
]);

export function isCriticalProtectedPackage(pkg: string): boolean {
  const clean = pkg.trim().toLowerCase();
  if (!clean) return true;
  if (PROTECTED_FORCE_STOP_PACKAGES.has(clean)) return true;
  if (
    clean.startsWith('com.android.') ||
    clean.startsWith('com.google.android.gms') ||
    clean.startsWith('com.google.android.gsf') ||
    clean.includes('bank') ||
    clean.includes('banco') ||
    clean.includes('bbva') ||
    clean.includes('santander') ||
    clean.includes('banamex') ||
    clean.includes('paypal') ||
    clean.includes('mercadopago') ||
    clean.includes('nu.production') ||
    clean.includes('revolut') ||
    clean.includes('wallet')
  ) {
    return true;
  }
  return false;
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

  if (matched.id === 'wl.am_force_stop') {
    const pkg = clean.replace(/^am\s+force-stop\s+/i, '').trim();
    if (!isValidAndroidPackageName(pkg) || PROTECTED_FORCE_STOP_PACKAGES.has(pkg.toLowerCase())) {
      return {
        allowed: false,
        reason: `Paquete protegido o inválido en am force-stop: ${pkg || '(vacío)'}.`,
      };
    }
  }

  if (matched.id === 'wl.wm_size') {
    const arg = clean.replace(/^wm\s+size\s+/i, '').trim();
    if (arg !== 'reset') {
      const m = arg.match(/^(\d{3,4})x(\d{3,4})$/);
      const w = m ? Number(m[1]) : 0;
      const h = m ? Number(m[2]) : 0;
      if (!m || w < 480 || w > 2560 || h < 800 || h > 4096) {
        return {
          allowed: false,
          reason: `Resolución wm size fuera de rango seguro (480..2560 x 800..4096): ${arg}`,
        };
      }
    }
  }

  if (matched.id === 'wl.wm_density') {
    const arg = clean.replace(/^wm\s+density\s+/i, '').trim();
    if (arg !== 'reset') {
      const d = /^\d{3}$/.test(arg) ? Number(arg) : 0;
      if (d < 160 || d > 640) {
        return {
          allowed: false,
          reason: `Densidad wm density fuera de rango seguro (160..640): ${arg}`,
        };
      }
    }
  }

  if (matched.id === 'wl.surfaceflinger_timestats') {
    const arg = clean.replace(/^dumpsys\s+SurfaceFlinger\s+--timestats\s+/i, '').trim();
    if (!['-clear -enable', '-dump', '-disable'].includes(arg)) {
      return {
        allowed: false,
        reason: `Parámetros SurfaceFlinger --timestats inválidos: ${arg}`,
      };
    }
  }

  if (matched.id === 'wl.device_config_game_overlay') {
    const parts = clean.replace(/^device_config\s+put\s+game_overlay\s+/i, '').trim().split(/\s+/);
    if (parts.length !== 2 || !isValidAndroidPackageName(parts[0]) || !/mode=[123]/.test(parts[1])) {
      return {
        allowed: false,
        reason: `Parámetros device_config game_overlay inválidos: ${clean}`,
      };
    }
  }

  if (matched.id === 'wl.device_config_game_overlay_del') {
    const pkg = clean.replace(/^device_config\s+delete\s+game_overlay\s+/i, '').trim();
    if (!isValidAndroidPackageName(pkg)) {
      return {
        allowed: false,
        reason: `Paquete inválido para delete game_overlay: ${pkg}`,
      };
    }
  }

  if (matched.id === 'wl.art_compile') {
    const parts = clean.replace(/^cmd\s+package\s+compile\s+-m\s+/i, '').trim().split(/\s+/);
    const validTwo = parts.length === 2 && ['speed-profile', 'everything'].includes(parts[0]) && isValidAndroidPackageName(parts[1]);
    const validForce = parts.length === 3 && ['speed-profile', 'everything'].includes(parts[0]) && parts[1] === '-f' && isValidAndroidPackageName(parts[2]);
    if (!validTwo && !validForce) {
      return {
        allowed: false,
        reason: `Compilación ART inválida: ${clean}`,
      };
    }
  }

  if (matched.id === 'wl.hwui_renderer') {
    const renderer = clean.replace(/^setprop\s+debug\.hwui\.renderer\s+/i, '').trim();
    if (!['skiagl', 'skiavk', 'angle'].includes(renderer)) {
      return {
        allowed: false,
        reason: `Modo HWUI inválido (permitidos: skiagl, skiavk, angle): ${renderer}`,
      };
    }
  }

  return {
    allowed: true,
    reason: `Autorizado por regla ${matched.id} (${matched.risk}).`,
    matchedRule: matched,
  };
}

export function calculateProportionalScale(
  physicalWidth: number,
  physicalHeight: number,
  physicalDpi: number,
  percent: 100 | 85 | 75,
): { widthPx: number; heightPx: number; dpi: number; percent: 100 | 85 | 75; wmSizeCommand: string; wmDensityCommand: string } {
  if (percent === 100) {
    return {
      widthPx: physicalWidth,
      heightPx: physicalHeight,
      dpi: physicalDpi,
      percent: 100,
      wmSizeCommand: 'wm size reset',
      wmDensityCommand: 'wm density reset',
    };
  }
  const factor = percent / 100;
  const targetW = Math.max(480, Math.round((physicalWidth * factor) / 2) * 2);
  const targetH = Math.max(800, Math.round((physicalHeight * factor) / 2) * 2);
  const targetDpi = Math.max(160, Math.min(640, Math.round(physicalDpi * factor)));
  return {
    widthPx: targetW,
    heightPx: targetH,
    dpi: targetDpi,
    percent,
    wmSizeCommand: `wm size ${targetW}x${targetH}`,
    wmDensityCommand: `wm density ${targetDpi}`,
  };
}

export function evaluateApexSessionThermal(tempC: number | null): {
  action: 'OPTIMAL' | 'DEGRADE_TO_BALANCED' | 'FORCE_ROLLBACK';
  reason: string;
} {
  if (tempC === null || Number.isNaN(tempC)) {
    return {
      action: 'OPTIMAL',
      reason: 'Sensor térmico no disponible en este navegador; supervisión real activa en APK nativo.',
    };
  }
  if (tempC >= 44) {
    return {
      action: 'FORCE_ROLLBACK',
      reason: `Temperatura crítica Apex (${tempC.toFixed(1)} °C > 44 °C): forzando rollback de seguridad.`,
    };
  }
  if (tempC >= 41) {
    return {
      action: 'DEGRADE_TO_BALANCED',
      reason: `Alerta térmica Apex (${tempC.toFixed(1)} °C > 41 °C): degradando perfil a Equilibrado sin bloquear juego.`,
    };
  }
  return {
    action: 'OPTIMAL',
    reason: `Temperatura óptima (${tempC.toFixed(1)} °C ≤ 41 °C).`,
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
  tempC: number | null;
  batteryPct: number | null;
  charging: boolean | null;
  ramUsedGb: number | null;
  ramTotalGb: number | null;
  storageUsedGb: number | null;
  storageTotalGb: number | null;
  privilegeMode: string;
}): { score: number | null; knownFactors: number; deductions: { label: string; points: number; fixHint: string }[] } {
  let score = 100;
  let knownFactors = 0;
  const deductions: { label: string; points: number; fixHint: string }[] = [];

  if (params.tempC !== null && !Number.isNaN(params.tempC)) {
    knownFactors++;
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
  }

  if (params.batteryPct !== null && !Number.isNaN(params.batteryPct)) {
    knownFactors++;
    if (params.batteryPct >= 1 && params.batteryPct <= 20 && params.charging !== true) {
      score -= 15;
      deductions.push({
        label: `Batería baja (${params.batteryPct}%)`,
        points: -15,
        fixHint: 'Activa perfil Ahorro o conecta el cargador.',
      });
    }
  }

  if (params.ramTotalGb !== null && params.ramTotalGb > 0 && params.ramUsedGb !== null) {
    knownFactors++;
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

  if (params.storageTotalGb !== null && params.storageTotalGb > 0 && params.storageUsedGb !== null) {
    knownFactors++;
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

  if (knownFactors === 0) {
    return { score: null, knownFactors: 0, deductions };
  }

  return { score: Math.max(0, Math.min(100, score)), knownFactors, deductions };
}
