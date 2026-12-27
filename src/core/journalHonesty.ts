/**
 * Asesor honesto del Diario (Fase 9) — espejo exacto de JournalHonestyAdvisor.kt.
 * Traduce entradas técnicas a explicaciones simples sin comandos ni SHA en Principiante.
 */

import { ProbeStatus } from '../types/atlas';

export type JournalGuidanceAction = 'none' | 'open_display_settings' | 'collapse_shade_safe';

export interface JournalEntryGuidance {
  honestStatusLabel: string;
  plainExplanation?: string;
  recommendedAction: JournalGuidanceAction;
  actionLabel?: string;
  isUnverified: boolean;
}

const RAW_NOISE_RE =
  /(settings\s+put\s+\w+\s+[\w.]+|wm\s+(size|density)\s+\S+|cmd\s+statusbar\s+collapse|pkill\s+-TERM\s+[\w.]+|device_config\s+\S+|pm\s+\w+\s+\S+|am\s+\w+\s+\S+|sha-?256:\s*[0-9a-f]{8,})/gi;

export function evaluateJournalGuidance(
  action: string,
  command: string,
  diagnosticDetail: string | undefined,
  probeStatus: ProbeStatus | undefined,
  isFailed: boolean,
): JournalEntryGuidance {
  const hay = `${action} ${command} ${diagnosticDetail ?? ''}`.toLowerCase();

  if (hay.includes('pkill') || (hay.includes('systemui') && (isFailed || hay.includes('bloqueado') || hay.includes('root')))) {
    return {
      honestStatusLabel: 'Bloqueado por fabricante',
      plainExplanation:
        'El fabricante impide reiniciar la barra del sistema sin root. Usa la alternativa segura «Contraer cortina».',
      recommendedAction: 'collapse_shade_safe',
      actionLabel: 'Contraer cortina (seguro)',
      isUnverified: false,
    };
  }

  const mentionsHighHz = hay.includes('90') || hay.includes('120');
  const mentions60 = hay.includes('60');
  const mentionsHzContext =
    hay.includes('refresh_rate') || hay.includes('hz') || hay.includes('refresco') || hay.includes('ltpo');

  if (mentionsHzContext && mentionsHighHz && (mentions60 || isFailed || hay.includes('ltpo') || hay.includes('ignora'))) {
    return {
      honestStatusLabel: isFailed ? 'Limitado por pantalla' : 'Revisar pantalla',
      plainExplanation:
        'Se pidió 90/120 Hz, pero el sistema o el ahorro automático (LTPO) mantiene 60 Hz reales. Revisa Ajustes de pantalla.',
      recommendedAction: 'open_display_settings',
      actionLabel: 'Abrir pantalla del sistema',
      isUnverified: probeStatus === 'APPLIED_NO_PROBE',
    };
  }

  if (probeStatus === 'APPLIED_NO_PROBE') {
    return {
      honestStatusLabel: 'No verificado',
      plainExplanation: 'El cambio se envió, pero Android no ofrece una lectura para comprobar el efecto real.',
      recommendedAction: 'none',
      isUnverified: true,
    };
  }

  if (hay.includes('rollback') && hay.includes('apex')) {
    return {
      honestStatusLabel: 'Deshecho',
      plainExplanation: 'Se restauró la sesión anterior respetando tus ajustes permanentes elegidos.',
      recommendedAction: 'none',
      isUnverified: false,
    };
  }

  return {
    honestStatusLabel: '',
    recommendedAction: 'none',
    isUnverified: false,
  };
}

export function stripTechnicalNoise(text: string): string {
  if (!text) return '';
  return text
    .replace(RAW_NOISE_RE, '')
    .replace(/\s*\(\s*\)\s*/g, ' ')
    .replace(/\s{2,}/g, ' ')
    .trim();
}
