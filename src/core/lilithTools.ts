/**
 * Atlas Core — Registro cerrado (allowlist) de herramientas internas de Lilith IA,
 * política de riesgo y confirmación 100% del usuario, diario auditable con reversión,
 * esquemas Gemini functionDeclarations/functionResponse y enrutamiento honesto de clima/búsqueda.
 *
 * Seguridad:
 * - Cero ejecución de shell arbitrario, reflexión ni URLs/intents no validados.
 * - La IA propone; ninguna acción con cambios se ejecuta sin confirmación del usuario
 *   (salvo preferencia individual revocable SOLO para una herramienta de riesgo Bajo, desactivada por defecto).
 * - Cancelar, cerrar o expirar tiempo = denegación por defecto.
 */

import { AtlasRoute, AtlasState, UxMode } from '../types/atlas';
import { isCriticalProtectedPackage } from './allowlist';

export type LilithToolRisk = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export type LilithSourceKind =
  | 'INTERNAL_TOOL'
  | 'WEB_SEARCH'
  | 'MODEL_KNOWLEDGE'
  | 'LOCAL_HONEST';

export type LilithUserDecision =
  | 'APPROVED'
  | 'REJECTED'
  | 'TIMED_OUT'
  | 'AUTO_LOW_OPT_IN'
  | 'READ_ONLY'
  | 'BLOCKED';

export type LilithExecutionOutcome = 'OK' | 'ERROR' | 'CANCELLED' | 'REVERTED';

export type LilithToolId =
  | 'navigate_section'
  | 'get_device_status'
  | 'get_permissions_status'
  | 'open_permission_settings'
  | 'run_full_check'
  | 'set_theme_preset'
  | 'set_ux_mode'
  | 'apply_profile'
  | 'unfreeze_app'
  | 'freeze_app'
  | 'reset_lilith_preferences';

export interface LilithCitation {
  title: string;
  url: string;
}

export interface LilithToolAuditEntry {
  id: string;
  timestampIso: string;
  toolId: string;
  toolLabel: string;
  risk: LilithToolRisk;
  argumentsRedactedJson: string;
  userDecision: LilithUserDecision;
  outcome: LilithExecutionOutcome;
  resultSummary: string;
  errorMessage?: string;
  reversible: boolean;
  reverted: boolean;
  revertExplanation: string;
  beforeStateJson?: string;
  afterStateJson?: string;
  revertedFromEntryId?: string;
}

export interface LilithToolDefinition {
  id: LilithToolId;
  displayTitle: string;
  risk: LilithToolRisk;
  reversible: boolean;
  readOnly: boolean;
  plainDescription: string;
  revertDescription: string;
  allowedArgs: string[];
}

export interface PendingLilithToolCall {
  callId: string;
  tool: LilithToolDefinition;
  validatedArgs: Record<string, string>;
  redactedArgsJson: string;
  humanPlanSummary: string;
  consequences: string;
  requiresDoubleConfirm: boolean;
  createdAtMs: number;
  timeoutMs: number;
  originalUserPrompt: string;
}

export const LILITH_RISK_META: Record<
  LilithToolRisk,
  { label: string; criterion: string; confirmationRule: string; tone: 'ok' | 'warn' | 'danger' }
> = {
  LOW: {
    label: 'Bajo',
    criterion: 'Solo lectura o cambio visual/navegación reversible dentro de Atlas Core.',
    confirmationRule: 'Confirmación explícita simple (preferencia revocable individual desactivada por defecto).',
    tone: 'ok',
  },
  MEDIUM: {
    label: 'Medio',
    criterion: 'Cambia el perfil activo o reactiva una app previamente congelada.',
    confirmationRule: 'Diálogo detallado con qué cambiará y cómo revertirlo.',
    tone: 'warn',
  },
  HIGH: {
    label: 'Alto',
    criterion: 'Congela una app no crítica (apps críticas, bancos, mensajería y sistema bloqueadas).',
    confirmationRule: 'Confirmación reforzada con consecuencias claras.',
    tone: 'danger',
  },
  CRITICAL: {
    label: 'Crítico',
    criterion: 'Restablecimiento irreversible de preferencias de Lilith o bloqueo de acciones no seguras.',
    confirmationRule: 'Doble confirmación obligatoria (o bloqueo si no es seguro).',
    tone: 'danger',
  },
};

export const LILITH_SOURCE_LABELS: Record<LilithSourceKind, string> = {
  INTERNAL_TOOL: 'Herramienta interna',
  WEB_SEARCH: 'Búsqueda web',
  MODEL_KNOWLEDGE: 'Conocimiento del modelo',
  LOCAL_HONEST: 'Modo local honesto',
};

export const LILITH_MAX_TOOL_LOOP_STEPS = 4;
export const LILITH_CONFIRMATION_TIMEOUT_MS = 60_000;

export const LILITH_TOOL_REGISTRY: Record<LilithToolId, LilithToolDefinition> = {
  navigate_section: {
    id: 'navigate_section',
    displayTitle: 'Abrir pantalla interna',
    risk: 'LOW',
    reversible: true,
    readOnly: false,
    plainDescription: 'Navega a una sección real de Atlas Core sin cambiar datos.',
    revertDescription: 'Puedes regresar a la pestaña anterior con un toque.',
    allowedArgs: ['section'],
  },
  get_device_status: {
    id: 'get_device_status',
    displayTitle: 'Consultar estado del equipo',
    risk: 'LOW',
    reversible: true,
    readOnly: true,
    plainDescription: 'Lee batería, temperatura, memoria, almacenamiento y red disponibles (solo lectura).',
    revertDescription: 'Consulta de solo lectura: no modifica nada.',
    allowedArgs: [],
  },
  get_permissions_status: {
    id: 'get_permissions_status',
    displayTitle: 'Consultar estado de permisos',
    risk: 'LOW',
    reversible: true,
    readOnly: true,
    plainDescription: 'Informa permisos verificables y distingue «inicio automático» como no verificable en lugar de denegado.',
    revertDescription: 'Consulta de solo lectura: no modifica nada.',
    allowedArgs: [],
  },
  open_permission_settings: {
    id: 'open_permission_settings',
    displayTitle: 'Abrir guía de permiso',
    risk: 'LOW',
    reversible: true,
    readOnly: false,
    plainDescription: 'Abre la sección de permisos/OEM dentro de Sistema.',
    revertDescription: 'Puedes volver a Lilith en cualquier momento.',
    allowedArgs: ['permission'],
  },
  run_full_check: {
    id: 'run_full_check',
    displayTitle: 'Comprobación de 12 puntos',
    risk: 'LOW',
    reversible: true,
    readOnly: true,
    plainDescription: 'Ejecuta el análisis completo de 12 puntos de solo lectura.',
    revertDescription: 'No aplica cambios en el dispositivo.',
    allowedArgs: [],
  },
  set_theme_preset: {
    id: 'set_theme_preset',
    displayTitle: 'Cambiar tema visual',
    risk: 'LOW',
    reversible: true,
    readOnly: false,
    plainDescription: 'Cambia la paleta de color o el modo claro/oscuro de Atlas Core.',
    revertDescription: 'Revertible al tema anterior desde el Diario de Lilith.',
    allowedArgs: ['palette', 'darkMode'],
  },
  set_ux_mode: {
    id: 'set_ux_mode',
    displayTitle: 'Cambiar modo de experiencia',
    risk: 'LOW',
    reversible: true,
    readOnly: false,
    plainDescription: 'Alterna entre modo Principiante (sin jerga) y Avanzado (técnico).',
    revertDescription: 'Revertible al modo anterior desde el Diario de Lilith.',
    allowedArgs: ['uxMode'],
  },
  apply_profile: {
    id: 'apply_profile',
    displayTitle: 'Aplicar perfil del equipo',
    risk: 'MEDIUM',
    reversible: true,
    readOnly: false,
    plainDescription: 'Activa uno de los perfiles integrados (ahorro, equilibrado, rendimiento, gamer o noche).',
    revertDescription: 'Revertible al perfil anterior desde el Diario de Lilith.',
    allowedArgs: ['profileId'],
  },
  unfreeze_app: {
    id: 'unfreeze_app',
    displayTitle: 'Descongelar aplicación',
    risk: 'MEDIUM',
    reversible: true,
    readOnly: false,
    plainDescription: 'Reactiva una aplicación que había sido congelada.',
    revertDescription: 'Revertible solo volviendo a congelarla manualmente si no es crítica.',
    allowedArgs: ['packageName'],
  },
  freeze_app: {
    id: 'freeze_app',
    displayTitle: 'Congelar aplicación',
    risk: 'HIGH',
    reversible: true,
    readOnly: false,
    plainDescription: 'Pausa una app no crítica (nunca apps del sistema, bancos, mensajería ni Atlas Core).',
    revertDescription: 'Revertible desde el Diario de Lilith o la tarjeta «Congeladas ahora».',
    allowedArgs: ['packageName'],
  },
  reset_lilith_preferences: {
    id: 'reset_lilith_preferences',
    displayTitle: 'Restablecer preferencias de Lilith',
    risk: 'CRITICAL',
    reversible: false,
    readOnly: false,
    plainDescription: 'Borra aprobaciones individuales de riesgo bajo de Lilith (no borra claves, diario ni respaldos).',
    revertDescription: 'Irreversible: deberás reactivarlas manualmente si las deseas.',
    allowedArgs: ['scope'],
  },
};

const VALID_SECTIONS = new Set([
  'inicio', 'panel', 'limpiar', 'herramientas', 'red', 'juegos',
  'tienda', 'lilith', 'auditoria', 'diario', 'sistema',
]);
const VALID_PERMISSIONS = new Set(['battery', 'autostart', 'overlay', 'accessibility']);
const VALID_PALETTES = new Set(['apex_cyber', 'emerald_pulse', 'solar_flare', 'monochrome_pro']);
const VALID_DARK_MODES = new Set(['dark', 'light', 'system']);
const VALID_UX_MODES = new Set(['principiante', 'avanzado']);
const VALID_PROFILES = new Set(['ahorro', 'equilibrado', 'rendimiento', 'gamer', 'noche']);
const VALID_RESET_SCOPES = new Set(['low_risk_approvals']);
const PACKAGE_REGEX = /^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$/;

function sanitizePlainValue(v: string): string {
  return v
    .replace(/AIza[0-9A-Za-z_-]{20,}/g, '[API_KEY_REDACTADA]')
    .replace(/gsk_[0-9A-Za-z]{16,}/g, '[API_KEY_REDACTADA]')
    .replace(/sk-[0-9A-Za-z_-]{16,}/g, '[API_KEY_REDACTADA]')
    .replace(/Bearer\s+[0-9A-Za-z._-]+/gi, 'Bearer [REDACTADO]');
}

export function validateLilithToolCall(
  wireName: string,
  rawArgs: Record<string, unknown>,
):
  | { valid: true; tool: LilithToolDefinition; args: Record<string, string>; redactedArgsJson: string }
  | { valid: false; reason: string; blockedForSafety: boolean } {
  const def = LILITH_TOOL_REGISTRY[wireName.trim() as LilithToolId];
  if (!def) {
    return {
      valid: false,
      reason: `Herramienta no permitida fuera de la lista segura: "${wireName}".`,
      blockedForSafety: true,
    };
  }
  const unknownKeys = Object.keys(rawArgs ?? {}).filter((k) => !def.allowedArgs.includes(k));
  if (unknownKeys.length > 0) {
    return {
      valid: false,
      reason: `Argumento(s) no permitido(s) para ${def.id}: ${unknownKeys.join(', ')}.`,
      blockedForSafety: true,
    };
  }

  const cleanArgs: Record<string, string> = {};
  switch (def.id) {
    case 'navigate_section': {
      const section = typeof rawArgs.section === 'string' ? rawArgs.section.trim().toLowerCase() : '';
      if (!VALID_SECTIONS.has(section)) {
        return { valid: false, reason: `Sección inválida "${section}".`, blockedForSafety: false };
      }
      cleanArgs.section = section;
      break;
    }
    case 'get_device_status':
    case 'get_permissions_status':
    case 'run_full_check':
      break;
    case 'open_permission_settings': {
      const permission = typeof rawArgs.permission === 'string' ? rawArgs.permission.trim().toLowerCase() : '';
      if (!VALID_PERMISSIONS.has(permission)) {
        return { valid: false, reason: `Permiso inválido "${permission}".`, blockedForSafety: false };
      }
      cleanArgs.permission = permission;
      break;
    }
    case 'set_theme_preset': {
      const palette = typeof rawArgs.palette === 'string' ? rawArgs.palette.trim().toLowerCase() : undefined;
      const darkMode = typeof rawArgs.darkMode === 'string' ? rawArgs.darkMode.trim().toLowerCase() : undefined;
      if (!palette && !darkMode) {
        return { valid: false, reason: 'Debes indicar al menos palette o darkMode.', blockedForSafety: false };
      }
      if (palette) {
        if (!VALID_PALETTES.has(palette)) {
          return { valid: false, reason: `Paleta inválida "${palette}".`, blockedForSafety: false };
        }
        cleanArgs.palette = palette;
      }
      if (darkMode) {
        if (!VALID_DARK_MODES.has(darkMode)) {
          return { valid: false, reason: `Modo oscuro inválido "${darkMode}".`, blockedForSafety: false };
        }
        cleanArgs.darkMode = darkMode;
      }
      break;
    }
    case 'set_ux_mode': {
      const uxMode = typeof rawArgs.uxMode === 'string' ? rawArgs.uxMode.trim().toLowerCase() : '';
      if (!VALID_UX_MODES.has(uxMode)) {
        return { valid: false, reason: `Modo inválido "${uxMode}".`, blockedForSafety: false };
      }
      cleanArgs.uxMode = uxMode;
      break;
    }
    case 'apply_profile': {
      const profileId = typeof rawArgs.profileId === 'string' ? rawArgs.profileId.trim().toLowerCase() : '';
      if (!VALID_PROFILES.has(profileId)) {
        return { valid: false, reason: `Perfil inválido "${profileId}".`, blockedForSafety: false };
      }
      cleanArgs.profileId = profileId;
      break;
    }
    case 'unfreeze_app': {
      const pkg = typeof rawArgs.packageName === 'string' ? rawArgs.packageName.trim() : '';
      if (!PACKAGE_REGEX.test(pkg)) {
        return { valid: false, reason: 'Nombre de paquete inválido.', blockedForSafety: false };
      }
      cleanArgs.packageName = pkg;
      break;
    }
    case 'freeze_app': {
      const pkg = typeof rawArgs.packageName === 'string' ? rawArgs.packageName.trim() : '';
      if (!PACKAGE_REGEX.test(pkg)) {
        return { valid: false, reason: 'Nombre de paquete inválido.', blockedForSafety: false };
      }
      if (isCriticalProtectedPackage(pkg)) {
        return {
          valid: false,
          reason: `Bloqueado por seguridad: "${pkg}" es una app crítica protegida.`,
          blockedForSafety: true,
        };
      }
      cleanArgs.packageName = pkg;
      break;
    }
    case 'reset_lilith_preferences': {
      const scope = typeof rawArgs.scope === 'string' ? rawArgs.scope.trim().toLowerCase() : '';
      if (!VALID_RESET_SCOPES.has(scope)) {
        return { valid: false, reason: `Alcance inválido "${scope}".`, blockedForSafety: true };
      }
      cleanArgs.scope = scope;
      break;
    }
  }

  const redactedObj: Record<string, string> = {};
  for (const [k, v] of Object.entries(cleanArgs)) {
    redactedObj[k] = sanitizePlainValue(v);
  }
  return { valid: true, tool: def, args: cleanArgs, redactedArgsJson: JSON.stringify(redactedObj) };
}

export function canSkipLilithConfirmation(
  tool: LilithToolDefinition,
  optedInLowRiskToolIds: string[],
): boolean {
  if (tool.readOnly) return true;
  return tool.risk === 'LOW' && optedInLowRiskToolIds.includes(tool.id);
}

export function buildPendingLilithProposal(
  tool: LilithToolDefinition,
  args: Record<string, string>,
  originalUserPrompt: string,
): PendingLilithToolCall {
  const summaries: Record<LilithToolId, string> = {
    navigate_section: `Abrir la sección «${args.section}» dentro de Atlas Core.`,
    get_device_status: 'Consultar batería, temperatura, memoria, espacio y red (solo lectura).',
    get_permissions_status: 'Revisar el estado real de los permisos verificables e inicio automático.',
    open_permission_settings: `Abrir la guía de ajustes para «${args.permission}».`,
    run_full_check: 'Ejecutar la comprobación completa de 12 puntos (solo lectura).',
    set_theme_preset: `Cambiar el aspecto visual (${Object.entries(args).map(([k, v]) => `${k}=${v}`).join(', ')}).`,
    set_ux_mode: `Cambiar la interfaz al modo «${args.uxMode}».`,
    apply_profile: `Aplicar el perfil «${args.profileId}».`,
    unfreeze_app: `Descongelar la aplicación «${args.packageName}».`,
    freeze_app: `Congelar (pausar) la aplicación «${args.packageName}».`,
    reset_lilith_preferences: 'Restablecer las aprobaciones individuales de riesgo bajo de Lilith (no borra claves, diario ni respaldos).',
  };
  const consequences =
    tool.risk === 'LOW'
      ? `Riesgo bajo y seguro. ${tool.revertDescription}`
      : tool.risk === 'MEDIUM'
        ? `Cambia el perfil o reactiva una aplicación. ${tool.revertDescription}`
        : tool.risk === 'HIGH'
          ? `La app quedará pausada hasta descongelarla. ${tool.revertDescription}`
          : `Acción irreversible: requiere doble confirmación. ${tool.revertDescription}`;

  return {
    callId: `call_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
    tool,
    validatedArgs: args,
    redactedArgsJson: JSON.stringify(args),
    humanPlanSummary: summaries[tool.id],
    consequences,
    requiresDoubleConfirm: tool.risk === 'CRITICAL',
    createdAtMs: Date.now(),
    timeoutMs: LILITH_CONFIRMATION_TIMEOUT_MS,
    originalUserPrompt,
  };
}

export function buildLilithAuditEntry(params: {
  tool: LilithToolDefinition;
  args: Record<string, string>;
  decision: LilithUserDecision;
  outcome: LilithExecutionOutcome;
  resultSummary: string;
  errorMessage?: string;
  beforeStateJson?: string;
  afterStateJson?: string;
  revertedFromEntryId?: string;
}): LilithToolAuditEntry {
  const { tool, args, decision, outcome, resultSummary, errorMessage, beforeStateJson, afterStateJson, revertedFromEntryId } = params;
  return {
    id: `lt_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
    timestampIso: new Date().toISOString(),
    toolId: tool.id,
    toolLabel: tool.displayTitle,
    risk: tool.risk,
    argumentsRedactedJson: sanitizePlainValue(JSON.stringify(args)),
    userDecision: decision,
    outcome,
    resultSummary: sanitizePlainValue(resultSummary),
    errorMessage: errorMessage ? sanitizePlainValue(errorMessage) : undefined,
    reversible: tool.reversible && !tool.readOnly && outcome === 'OK' && Boolean(beforeStateJson),
    reverted: false,
    revertExplanation: tool.revertDescription,
    beforeStateJson: beforeStateJson ? sanitizePlainValue(beforeStateJson) : undefined,
    afterStateJson: afterStateJson ? sanitizePlainValue(afterStateJson) : undefined,
    revertedFromEntryId,
  };
}

export function buildGeminiFunctionDeclarations(): {
  functionDeclarations: Array<Record<string, unknown>>;
} {
  return {
    functionDeclarations: [
      {
        name: 'navigate_section',
        description: 'Abre una sección real dentro de Atlas Core.',
        parameters: {
          type: 'OBJECT',
          properties: {
            section: {
              type: 'STRING',
              enum: Array.from(VALID_SECTIONS),
              description: 'Sección interna a abrir.',
            },
          },
          required: ['section'],
        },
      },
      {
        name: 'get_device_status',
        description: 'Consulta el estado actual disponible del equipo (solo lectura).',
        parameters: { type: 'OBJECT', properties: {} },
      },
      {
        name: 'get_permissions_status',
        description: 'Consulta permisos verificables. Autostart es UNKNOWN/no verificable por API.',
        parameters: { type: 'OBJECT', properties: {} },
      },
      {
        name: 'open_permission_settings',
        description: 'Abre la sección/guía del permiso indicado.',
        parameters: {
          type: 'OBJECT',
          properties: {
            permission: { type: 'STRING', enum: Array.from(VALID_PERMISSIONS) },
          },
          required: ['permission'],
        },
      },
      {
        name: 'run_full_check',
        description: 'Ejecuta la revisión completa de 12 puntos de solo lectura.',
        parameters: { type: 'OBJECT', properties: {} },
      },
      {
        name: 'set_theme_preset',
        description: 'Cambia la paleta de color o el modo claro/oscuro (reversible).',
        parameters: {
          type: 'OBJECT',
          properties: {
            palette: { type: 'STRING', enum: Array.from(VALID_PALETTES) },
            darkMode: { type: 'STRING', enum: Array.from(VALID_DARK_MODES) },
          },
        },
      },
      {
        name: 'set_ux_mode',
        description: 'Alterna entre modo Principiante y Avanzado (reversible).',
        parameters: {
          type: 'OBJECT',
          properties: {
            uxMode: { type: 'STRING', enum: Array.from(VALID_UX_MODES) },
          },
          required: ['uxMode'],
        },
      },
      {
        name: 'apply_profile',
        description: 'Aplica uno de los perfiles integrados (riesgo medio, reversible).',
        parameters: {
          type: 'OBJECT',
          properties: {
            profileId: { type: 'STRING', enum: Array.from(VALID_PROFILES) },
          },
          required: ['profileId'],
        },
      },
      {
        name: 'unfreeze_app',
        description: 'Descongela una aplicación previamente pausada (riesgo medio).',
        parameters: {
          type: 'OBJECT',
          properties: {
            packageName: { type: 'STRING' },
          },
          required: ['packageName'],
        },
      },
      {
        name: 'freeze_app',
        description: 'Congela una app no crítica (riesgo alto, apps críticas bloqueadas).',
        parameters: {
          type: 'OBJECT',
          properties: {
            packageName: { type: 'STRING' },
          },
          required: ['packageName'],
        },
      },
      {
        name: 'reset_lilith_preferences',
        description: 'Restablece aprobaciones individuales de riesgo bajo de Lilith (riesgo crítico, irreversible).',
        parameters: {
          type: 'OBJECT',
          properties: {
            scope: { type: 'STRING', enum: Array.from(VALID_RESET_SCOPES) },
          },
          required: ['scope'],
        },
      },
    ],
  };
}

export interface WeatherRoutingDecision {
  requiresLiveData: boolean;
  isWeatherQuery: boolean;
  extractedCity: string | null;
  canUseWebSearch: boolean;
  hasLocationPermission: boolean;
  honestFallbackMessage: string | null;
}

export function evaluateLiveQuery(params: {
  userPrompt: string;
  hasGeminiSearchGrounding: boolean;
  hasLocationPermission: boolean;
}): WeatherRoutingDecision {
  const { userPrompt, hasGeminiSearchGrounding, hasLocationPermission } = params;
  const lower = userPrompt.toLowerCase();
  const isWeatherQuery = [
    'clima', 'tiempo en', 'temperatura exterior', 'lluvia', 'llover',
    'pronóstico', 'pronostico', 'weather', 'forecast', 'va a llover',
  ].some((k) => lower.includes(k));

  const requiresLiveData =
    isWeatherQuery ||
    [
      'noticia', 'hoy', 'ahora mismo', 'actual', 'última hora', 'ultima hora',
      'precio', 'dólar', 'dolar', 'marcador', 'partido', 'en vivo', 'latest', 'news', 'today',
    ].some((k) => lower.includes(k));

  const cityMatch = userPrompt.match(
    /(?:clima|tiempo|pron[oó]stico|weather|forecast|lluvia|llover)\s+(?:de|en|para|in|for)\s+([a-záéíóúñü\s,]{2,40})/i,
  );
  const rawCity = cityMatch?.[1]?.trim().replace(/[?.!,]+$/, '') ?? '';
  const extractedCity =
    rawCity.length >= 2 && !['hoy', 'ahora', 'mi ciudad', 'aqui', 'aquí'].includes(rawCity.toLowerCase())
      ? rawCity
      : null;

  let honestFallbackMessage: string | null = null;
  if (isWeatherQuery && !hasGeminiSearchGrounding) {
    honestFallbackMessage =
      'No tengo búsqueda web activa ahora mismo para consultar el clima en vivo, así que no voy a inventarlo. Conecta Gemini (con búsqueda web) o indícame una ciudad cuando la actives.';
  } else if (isWeatherQuery && !extractedCity && !hasLocationPermission) {
    honestFallbackMessage =
      'No tengo permiso de ubicación y no indicaste una ciudad. Dime la ciudad exacta (por ejemplo: «clima en Madrid» o «clima en Ciudad de México») para consultarlo sin inventar datos.';
  } else if (requiresLiveData && !hasGeminiSearchGrounding) {
    honestFallbackMessage =
      'Esta pregunta requiere información actual en vivo, pero no tengo búsqueda web activa. Conecta Gemini en Ajustes de Lilith para consultar fuentes recientes.';
  }

  return {
    requiresLiveData,
    isWeatherQuery,
    extractedCity,
    canUseWebSearch: hasGeminiSearchGrounding,
    hasLocationPermission,
    honestFallbackMessage,
  };
}

export function sectionToAtlasRoute(section: string): AtlasRoute {
  switch (section) {
    case 'inicio':
    case 'panel':
      return { section: 'inicio' };
    case 'limpiar':
      return { section: 'limpiar', limpiarTab: 'archivos' };
    case 'herramientas':
      return { section: 'herramientas', category: 'rendimiento' };
    case 'red':
      return { section: 'herramientas', category: 'avanzado' };
    case 'juegos':
      return { section: 'juegos' };
    case 'tienda':
      return { section: 'ia', iaSub: 'modulos' };
    case 'lilith':
      return { section: 'ia', iaSub: 'hub' };
    case 'auditoria':
      return { section: 'ia', iaSub: 'auditoria' };
    case 'diario':
      return { section: 'ia', iaSub: 'diario' };
    case 'sistema':
      return { section: 'ia', iaSub: 'sistema' };
    default:
      return { section: 'inicio' };
  }
}

export function formatCurrentTimestampWithZone(): string {
  const tz =
    typeof Intl !== 'undefined'
      ? Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'
      : 'UTC';
  const now = new Date();
  return `${now.toLocaleString('es-ES', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })} (${tz})`;
}

export function readPermissionsSummaryHonest(): {
  verifiableCount: number;
  grantedCount: number;
  deniedCount: number;
  unknownCount: number;
  headline: string;
} {
  // Honest web report: browser cannot probe Android system permissions directly.
  return {
    verifiableCount: 0,
    grantedCount: 0,
    deniedCount: 0,
    unknownCount: 4,
    headline: '0/0 verificables en navegador · 4 no verificables (solo en Android)',
  };
}

export function canRevertAuditEntry(entry: LilithToolAuditEntry): boolean {
  return entry.reversible && !entry.reverted && Boolean(entry.beforeStateJson);
}

export function computeWebUxModeFromArg(arg: string): UxMode {
  return arg === 'avanzado' ? 'avanzado' : 'principiante';
}

export function summarizeWebStateSnapshot(state: AtlasState): Record<string, unknown> {
  return {
    batteryPct: state.telemetry.batteryPct ?? 'No disponible',
    charging: state.telemetry.charging ?? 'No disponible',
    tempC: state.telemetry.tempC ?? 'No disponible',
    ramUsedGb: state.telemetry.ramUsedGb ?? 'No disponible',
    ramTotalGb: state.telemetry.ramTotalGb ?? 'No disponible',
    storageUsedGb: state.telemetry.storageUsedGb ?? 'No disponible',
    storageTotalGb: state.telemetry.storageTotalGb ?? 'No disponible',
    network: state.telemetry.networkLabel,
    activeProfileId: state.activeProfileId,
    frozenAppsCount: (state.frozenAppRecords ?? []).length,
  };
}
