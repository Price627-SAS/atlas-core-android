/**
 * Atlas Core — Módulo B: Filtro anti-jerga para el modo Principiante.
 * Traduce términos técnicos, códigos de permisos y siglas de bajo nivel a lenguaje claro,
 * directo y guiado para el usuario final.
 * En modo Avanzado / Experto, el texto técnico permanece intacto.
 */

import { JournalStatus, ProbeStatus } from '../types/atlas';

export const JARGON_DICTIONARY: { term: string; beginnerText: string; explanation: string }[] = [
  { term: 'P-S-E-V-J', beginnerText: 'Comprobación segura de 5 pasos', explanation: 'Prepara, guarda copia, ejecuta, comprueba y registra en diario' },
  { term: 'UID 2000', beginnerText: 'Permiso del sistema', explanation: 'Nivel de acceso autorizado para ajustes avanzados' },
  { term: 'WRITE_SECURE_SETTINGS', beginnerText: 'Permiso de ajustes protegidos', explanation: 'Permiso para optimizar animaciones y red sin root' },
  { term: 'Shizuku', beginnerText: 'Asistente de permisos', explanation: 'Herramienta que otorga permisos seguros sin modificar el sistema' },
  { term: 'EffectVerifier', beginnerText: 'Verificación de efecto real', explanation: 'Comprueba que el cambio realmente funcionó en la pantalla' },
  { term: 'FAILED_VERIFICATION', beginnerText: 'Comprobación no superada', explanation: 'El cambio no tuvo el efecto esperado y se restauró' },
  { term: 'fstrim', beginnerText: 'Mantenimiento de memoria interna', explanation: 'Limpia bloques de almacenamiento sin borrar tus datos' },
  { term: 'HMAC', beginnerText: 'Firma de autenticidad', explanation: 'Garantiza que nadie alteró las reglas del sistema' },
  { term: 'AES-256-GCM', beginnerText: 'Cifrado de alta seguridad', explanation: 'Protección con clave que impide accesos no autorizados' },
  { term: 'SHA-256', beginnerText: 'Huella de seguridad', explanation: 'Sirve para comprobar que el historial no fue alterado' },
  { term: 'DNS privado', beginnerText: 'Filtro seguro de internet', explanation: 'Protege tu navegación y bloquea rastreadores de publicidad' },
  { term: 'rollback', beginnerText: 'Restauración automática', explanation: 'Regresa al estado previo si algo no funciona' },
  { term: 'snapshot', beginnerText: 'Copia de respaldo instantánea', explanation: 'Foto del estado actual antes de hacer cambios' },
  { term: 'wakelocks', beginnerText: 'Procesos en segundo plano', explanation: 'Aplicaciones que evitan que el teléfono descanse' },
  { term: 'schema', beginnerText: 'Estructura de configuración', explanation: 'Formato interno de guardado' },
  { term: 'blur', beginnerText: 'Efectos visuales', explanation: 'Transparencias y desenfoque de pantalla' },
];

export function humanizeForBeginners(text: string, isBeginner: boolean): string {
  if (!isBeginner || !text) return text;

  let out = text;
  const replacements: [RegExp, string][] = [
    [/P-S-E-V-J|PSEVJ/gi, 'comprobación segura'],
    [/\bUID\s*2000\b/gi, 'permiso del sistema'],
    [/\bUID\b/g, 'permiso'],
    [/WRITE_SECURE_SETTINGS/gi, 'permiso de ajustes protegidos'],
    [/\bShizuku\b/gi, 'asistente de permisos'],
    [/\bDhizuku\b/gi, 'asistente secundario'],
    [/\bEffectVerifier\b/gi, 'comprobación de efecto real'],
    [/FAILED_VERIFICATION/gi, 'no se pudo comprobar el cambio'],
    [/\bGameManager\b/gi, 'modo de juegos'],
    [/\bPackageManager\b/gi, 'lista de aplicaciones'],
    [/\bsettings\s+put\s+(?:global|secure|system)\b/gi, 'ajuste del sistema'],
    [/\bsettings\s+put\b/gi, 'ajuste del sistema'],
    [/\bcmd\s+game(?:\s+mode)?\b/gi, 'modo de juegos'],
    [/\bcmd\s+package\b/gi, 'gestión de aplicaciones'],
    [/\bcmd\s+\w+/gi, 'orden del sistema'],
    [/\bcmd\b/gi, 'orden'],
    [/\bdumpsys(?:\s+\w+)+/gi, 'lectura del sistema'],
    [/\bdumpsys\b/gi, 'lectura del sistema'],
    [/\bam\s+force-stop\b/gi, 'cerrar aplicación'],
    [/\bkill-all\b/gi, 'cerrar apps en espera'],
    [/\bFLAG_NOT_TOUCHABLE\b/gi, 'modo sin estorbar toques'],
    [/\bFLAG_\w+/g, 'opción visual'],
    [/\bTYPE_WINDOW(?:_\w+)?\b/g, 'ventana flotante'],
    [/\bVPN\s+IP\s+spoofing\b/gi, 'ocultar dirección (no disponible)'],
    [/\bWifiLock\b/gi, 'mantener conexión estable'],
    [/\bLMKd\b/gi, 'gestor de memoria'],
    [/\bzRAM\b/gi, 'memoria comprimida'],
    [/\bART\b/g, 'optimización de aplicaciones'],
    [/\bsm\s+fstrim\b/gi, 'mantenimiento de almacenamiento'],
    [/\bfstrim(?:\s+\/data)?\b/gi, 'mantenimiento de almacenamiento'],
    [/\bAPI\s+key\b/gi, 'clave personal'],
    [/\bruntime\b/gi, 'motor local'],
    [/\bHMAC(?:-SHA256)?\b/gi, 'firma de seguridad'],
    [/\bECDSA(?:\s+P-256)?\b/gi, 'comprobante de seguridad'],
    [/\bAES-256-GCM\b/gi, 'cifrado seguro'],
    [/\bAES-256\b/gi, 'cifrado seguro'],
    [/\bAES\b/g, 'cifrado'],
    [/\bSHA-256\b/gi, 'huella de seguridad'],
    [/\bSHA\b/g, 'huella'],
    [/\bhash\b/gi, 'huella'],
    [/\bJSON\b/gi, 'archivo de copia'],
    [/\bOLED\/AMOLED\b/gi, 'pantalla de alto contraste'],
    [/\bOLED\b/gi, 'pantalla de alto contraste'],
    [/\bexit\s*=\s*\d+\b/gi, 'terminó'],
    [/\bprivate_dns_specifier\b/gi, 'dirección del filtro de internet'],
    [/\bDNS privado\b/gi, 'filtro seguro de internet'],
    [/\bDNS\b/gi, 'filtro de internet'],
    [/\bblur\s+ON\b/gi, 'efectos visuales activos'],
    [/\bblur\s+OFF\b/gi, 'efectos visuales desactivados'],
    [/\bblur\/Hz\b/gi, 'efectos visuales y fluidez'],
    [/\bBlur\b/gi, 'efectos visuales'],
    [/\b\d+\s*Hz\b/gi, 'fluidez'],
    [/\bHz\b/g, 'fluidez'],
    [/\brollback\b/gi, 'restauración automática'],
    [/\bsnapshot\b/gi, 'copia previa'],
    [/\bwakelocks?\b/gi, 'procesos en segundo plano'],
    [/\bgovernor\b/gi, 'modo del procesador'],
    [/\bschemaVersion\b/gi, 'versión de datos'],
    [/\bschema\s*\d*\b/gi, 'formato guardado'],
    [/\bAllowlistExecutor\b/gi, 'lista de acciones permitidas'],
    [/\bAAD\b/g, 'sello interno'],
    [/\bquantization|cuantizado\b/gi, 'optimizado'],
    [/\binferencia local\b/gi, 'ajuste local en tu teléfono'],
    [/\bMANAGE_EXTERNAL_STORAGE\b/g, 'permiso de archivos'],
    [/\bMediaStore\b/gi, 'galería y descargas'],
    [/\bStorageStatsManager\b/gi, 'lectura de espacio usado'],
    [/\bStorageManager\b/gi, 'gestor de espacio'],
    [/\bSAF\b/g, 'selector de carpetas'],
    [/\bDeviceOwner\s+IPC\b/gi, 'permiso avanzado de administrador'],
    [/\bpm\s+(?:enable|disable-user(?:\s+--user\s+0)?)\b/gi, 'congelar o reactivar app'],
    [/\bcmd\s+package\s+(?:unsuspend|suspend)\b/gi, 'pausar o reactivar app'],
    [/\bBinder\b/gi, 'conexión interna'],
    [/\bAPI_V23\b/gi, 'servicio compatible'],
    [/\bAIDL\b/gi, 'puente de permisos'],
    [/\bactivity-alias\b/gi, 'ícono de inicio'],
    [/#000000/gi, 'negro puro'],
    [/\bw-t-a\b/gi, 'ajuste rápido'],
    [/\bSubSettings\b/gi, 'ajustes del sistema'],
    [/\/storage\/emulated\/\d+\//gi, 'Almacenamiento interno/'],
    [/\/data\/(?:data|user\/\d+)\//gi, 'Carpeta privada de app/'],
  ];

  for (const [regex, rep] of replacements) {
    out = out.replace(regex, rep);
  }
  return out;
}

export const BEGINNER_FORBIDDEN_JARGON_REGEX =
  /\b(cmd|dumpsys|UID|Hz|ART|DNS|kill-all|WifiLock|runtime|fstrim|LMKd|zRAM|rollback|snapshot|schema|JSON|blur|OLED|SHA|ECDSA|hash|P-S-E-V-J|AES|MediaStore|StorageManager|StorageStatsManager|MANAGE_EXTERNAL_STORAGE|SAF|Binder|API_V23|AIDL|SubSettings|w-t-a)\b|activity-alias|#000000|settings put|FLAG_|am force-stop|API key|\/storage\/emulated\/|\/data\/user\//gi;

export function findBeginnerJargonLeaks(text: string): string[] {
  const matches = text.match(BEGINNER_FORBIDDEN_JARGON_REGEX);
  return matches ? Array.from(new Set(matches)) : [];
}

export function formatStorageTrimStatus(probeStatus: ProbeStatus | undefined, isBeginner: boolean): {
  label: string;
  summary: string;
  verified: boolean;
} {
  switch (probeStatus) {
    case 'VERIFIED_WITH_PROBE':
      return {
        label: isBeginner ? 'Verificado' : 'Verificado con sonda',
        summary: isBeginner
          ? 'Se optimizó el almacenamiento y se comprobó el resultado.'
          : 'Mantenimiento aplicado y confirmado mediante lectura posterior.',
        verified: true,
      };
    case 'PROBE_FAILED':
      return {
        label: isBeginner ? 'Falló la comprobación' : 'Falló la sonda',
        summary: isBeginner
          ? 'Se intentó optimizar el almacenamiento, pero la comprobación posterior falló.'
          : 'El comando terminó, pero la sonda posterior no confirmó efecto válido.',
        verified: false,
      };
    case 'APPLIED_NO_PROBE':
    default:
      return {
        label: isBeginner ? 'Aplicado sin comprobar' : 'Aplicado sin sonda',
        summary: isBeginner
          ? 'Se optimizó el almacenamiento. No se hizo una comprobación posterior, así que no está verificado.'
          : 'Aplicado, sin comprobación posterior; no verificado (requiere sonda real de almacenamiento).',
        verified: false,
      };
  }
}

export function beginnerJournalStatusLabel(status: JournalStatus, probeStatus?: ProbeStatus): string {
  if (probeStatus === 'APPLIED_NO_PROBE') return 'Aplicado sin comprobar';
  if (probeStatus === 'PROBE_FAILED') return 'Falló la comprobación';
  if (probeStatus === 'VERIFIED_WITH_PROBE') return 'Verificado';
  switch (status) {
    case 'OK':
      return 'Completado';
    case 'ROLLED_BACK':
      return 'Deshecho';
    case 'FAILED_VERIFICATION':
      return 'No se pudo comprobar';
    case 'BLOCKED_THERMAL':
      return 'Pausado por calor';
    case 'BLOCKED_PRIVILEGE':
      return 'Requiere permiso';
    case 'BLOCKED_ALLOWLIST':
      return 'Acción no permitida';
    case 'RISK_OVERRIDE':
      return 'Aplicado con tu permiso';
    default:
      return 'Registrado';
  }
}

export function humanizeProfile(
  profile: { id: string; name: string; description: string; target: { refreshMode: string; animationScale: string } },
  isBeginner: boolean,
): { badge: string; description: string } {
  if (!isBeginner) {
    return {
      badge: `${profile.target.refreshMode} Hz · ${profile.target.animationScale}x`,
      description: profile.description,
    };
  }
  switch (profile.id) {
    case 'diario':
      return { badge: 'Fluidez alta', description: 'Equilibrio ágil para tu día a día.' };
    case 'jugar':
      return { badge: 'Máxima fluidez', description: 'Respuesta rápida y pantalla muy fluida para jugar.' };
    case 'ahorro':
      return { badge: 'Ahorro de batería', description: 'Prioriza la duración de la batería con menor consumo.' };
    case 'equilibrado':
      return { badge: 'Equilibrado', description: 'Ajuste estándar recomendado de fábrica.' };
    case 'trabajo':
      return { badge: 'Concentración', description: 'Uso fluido con menos distracciones en segundo plano.' };
    case 'estudio':
      return { badge: 'Lectura cómoda', description: 'Luz cálida suave para estudiar y leer.' };
    case 'viaje':
      return { badge: 'Larga duración', description: 'Pensado para que la batería te dure todo el trayecto.' };
    case 'noche':
      return { badge: 'Descanso nocturno', description: 'Pantalla cálida y bajo consumo para la noche.' };
    case 'privacidad':
      return { badge: 'Más privacidad', description: 'Filtro seguro de internet y menos rastreo de red.' };
    case 'rendimiento':
      return { badge: 'Alta respuesta', description: 'Prioriza la velocidad cuidando la temperatura.' };
    case 'personalizado':
      return { badge: 'A tu gusto', description: 'Conserva los ajustes que elegiste personalmente.' };
    default:
      return {
        badge: profile.target.refreshMode === '60' ? 'Ahorro de batería' : 'Fluidez alta',
        description: humanizeForBeginners(
          profile.description.replace(/\b\d+(?:\.\d+)?x\b/gi, '').replace(/\b\d+\s*Hz\b/gi, '').replace(/\s{2,}/g, ' ').trim(),
          true,
        ) || 'Perfil personalizado con tus preferencias.',
      };
  }
}

