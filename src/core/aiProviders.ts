/**
 * Atlas Core — Motor de proveedores de Lilith IA (modo local honesto + Gemini/Groq/OpenAI compatibles).
 *
 * v4.2.7:
 * - Modelo predeterminado Gemini: `gemini-3.5-flash-lite` con migración segura de defaults antiguos.
 * - Corrección raíz de HTTP 400 intermitente: sanitización de texto, eliminación de turnos vacíos,
 *   descarte de turnos iniciales `model` (el primero debe ser `user`), fusión de roles consecutivos,
 *   formato exacto `systemInstruction` y `functionResponse`, y cero reintento ciego ante 400.
 * - Soporte para function calling (`functionDeclarations` / `functionCall` / `functionResponse`)
 *   y búsqueda web (`google_search`) con fuentes citadas y fecha/hora/zona horaria.
 * - REGLA ESTRICTA DE PRIVACIDAD WEB: las claves API viven únicamente en RAM de sesión.
 */

import { AiChatMessage, AiProviderKind, OnlineAiConfig } from '../types/atlas';
import { humanizeForBeginners } from './antiJargon';
import {
  buildGeminiFunctionDeclarations,
  evaluateLiveQuery,
  formatCurrentTimestampWithZone,
  LilithCitation,
  LilithSourceKind,
} from './lilithTools';

export const GEMINI_DEFAULT_MODEL = 'gemini-3.5-flash-lite';

const DEPRECATED_INVALID_GEMINI_MODELS = new Set([
  'gemini-1.5-flash',
  'gemini-1.5-pro',
  'gemini-pro',
  'gemini-2.0-flash',
  'gemini-2.0-pro',
  'gemini-2.0-flash-thinking',
]);

const LEGACY_AUTO_MIGRATE_DEFAULTS = new Set(['', 'gemini-2.5-flash']);

export function migrateGeminiModelIfNeeded(
  provider: AiProviderKind,
  currentModel: string,
  customized = false,
): string {
  if (provider !== 'gemini') return currentModel.trim() || AI_PROVIDER_PRESETS[provider].models[0];
  const clean = currentModel.trim().replace(/^models\//, '');
  if (DEPRECATED_INVALID_GEMINI_MODELS.has(clean)) return GEMINI_DEFAULT_MODEL;
  if (!customized && LEGACY_AUTO_MIGRATE_DEFAULTS.has(clean)) return GEMINI_DEFAULT_MODEL;
  return clean || GEMINI_DEFAULT_MODEL;
}

export interface AiProviderPreset {
  id: AiProviderKind;
  label: string;
  shortLabel: string;
  defaultBaseUrl: string;
  models: string[];
  requiresKey: boolean;
  noteBeginner: string;
  noteAdvanced: string;
}

export const AI_PROVIDER_PRESETS: Record<AiProviderKind, AiProviderPreset> = {
  local: {
    id: 'local',
    label: 'Lilith Local (sin internet)',
    shortLabel: 'Local',
    defaultBaseUrl: '',
    models: ['atlas-neural-local'],
    requiresKey: false,
    noteBeginner: 'Funciona dentro de tu dispositivo sin enviar nada afuera. No inventa clima ni datos de internet.',
    noteAdvanced: 'Motor de reglas y diagnóstico local (sin llamadas HTTP externas ni envío de claves).',
  },
  gemini: {
    id: 'gemini',
    label: 'Google Gemini',
    shortLabel: 'Gemini',
    defaultBaseUrl: 'https://generativelanguage.googleapis.com/v1beta',
    models: ['gemini-3.5-flash-lite', 'gemini-2.5-flash', 'gemini-2.5-pro', 'gemini-helium'],
    requiresKey: true,
    noteBeginner: 'Conecta con tu clave personal de Google Gemini (predeterminado: gemini-3.5-flash-lite).',
    noteAdvanced: 'API REST Gemini v1beta con functionDeclarations, google_search grounding y validación anti-400.',
  },
  groq: {
    id: 'groq',
    label: 'Groq (ultrarrápido)',
    shortLabel: 'Groq',
    defaultBaseUrl: 'https://api.groq.com/openai/v1',
    models: ['llama-3.3-70b-versatile', 'llama-3.1-8b-instant', 'qwen/qwen3-32b'],
    requiresKey: true,
    noteBeginner: 'Conecta con tu clave personal de Groq para respuestas rápidas.',
    noteAdvanced: 'Endpoint compatible OpenAI en api.groq.com con streaming SSE.',
  },
  openai_compatible: {
    id: 'openai_compatible',
    label: 'OpenAI / Servidor compatible',
    shortLabel: 'OpenAI / Custom',
    defaultBaseUrl: 'https://api.openai.com/v1',
    models: ['gpt-4.1-mini', 'gpt-4o-mini', 'gpt-4.1'],
    requiresKey: true,
    noteBeginner: 'Usa tu propia cuenta compatible con OpenAI o un servidor privado.',
    noteAdvanced: 'Chat Completions SSE compatible con OpenAI, OpenRouter o Ollama/LM Studio con CORS.',
  },
};

// Session-RAM only key vault (never persisted to localStorage / sessionStorage / cookies)
const sessionKeyVault = new Map<AiProviderKind, string>();

export function setSessionApiKey(provider: AiProviderKind, rawKey: string): void {
  const clean = rawKey.trim();
  if (!clean || provider === 'local') {
    sessionKeyVault.delete(provider);
    return;
  }
  sessionKeyVault.set(provider, clean);
}

export function getSessionApiKey(provider: AiProviderKind): string {
  if (provider === 'local') return '';
  return sessionKeyVault.get(provider) ?? '';
}

export function clearSessionApiKey(provider?: AiProviderKind): void {
  if (provider) {
    sessionKeyVault.delete(provider);
  } else {
    sessionKeyVault.clear();
  }
}

export function hasSessionApiKey(provider: AiProviderKind): boolean {
  return getSessionApiKey(provider).length > 0;
}

export function maskApiKey(key: string): string {
  const clean = key.trim();
  if (!clean) return 'Sin clave';
  if (clean.length <= 8) return '••••••••';
  return `${clean.slice(0, 4)}••••${clean.slice(-4)}`;
}

export function redactSecretsFromText(text: string): string {
  return text
    .replace(/AIza[0-9A-Za-z_-]{20,}/g, '[API_KEY_REDACTADA]')
    .replace(/gsk_[0-9A-Za-z]{16,}/g, '[API_KEY_REDACTADA]')
    .replace(/sk-[0-9A-Za-z_-]{16,}/g, '[API_KEY_REDACTADA]')
    .replace(/Bearer\s+[0-9A-Za-z._-]+/gi, 'Bearer [REDACTADO]');
}

function stripControlChars(s: string): string {
  let out = '';
  for (let i = 0; i < s.length; i++) {
    const c = s.charCodeAt(i);
    if (c === 9 || c === 10 || c >= 32) out += s[i];
  }
  return out;
}

export interface NormalizedGeminiTurn {
  role: 'user' | 'model';
  parts: { text: string }[];
}

/**
 * Sanitizes history to eliminate the classic Gemini HTTP 400 errors:
 * - removes empty/whitespace parts & error messages
 * - strips control characters
 * - drops leading `model` turns (Gemini requires first content role to be `user`)
 * - merges consecutive same-role turns so roles strictly alternate `user` / `model`
 */
export function normalizeGeminiContents(
  history: Pick<AiChatMessage, 'role' | 'text' | 'error'>[],
  latestUserText?: string,
): NormalizedGeminiTurn[] {
  const raw: { role: 'user' | 'model'; text: string }[] = [];
  for (const msg of history.slice(-16)) {
    if (msg.error) continue;
    const cleaned = stripControlChars(msg.text ?? '').trim();
    if (!cleaned) continue;
    raw.push({
      role: msg.role === 'user' ? 'user' : 'model',
      text: cleaned,
    });
  }
  if (latestUserText !== undefined) {
    const latestClean = stripControlChars(latestUserText).trim();
    if (latestClean) {
      raw.push({ role: 'user', text: latestClean });
    }
  }

  const firstUserIdx = raw.findIndex((t) => t.role === 'user');
  if (firstUserIdx < 0) return [];
  const trimmed = raw.slice(firstUserIdx);

  const merged: NormalizedGeminiTurn[] = [];
  for (const turn of trimmed) {
    const prev = merged[merged.length - 1];
    if (prev && prev.role === turn.role) {
      prev.parts[0].text = `${prev.parts[0].text}\n\n${turn.text}`;
    } else {
      merged.push({ role: turn.role, parts: [{ text: turn.text }] });
    }
  }
  return merged;
}

export function validateGeminiContents(turns: NormalizedGeminiTurn[]): { ok: true } | { ok: false; reason: string } {
  if (turns.length === 0) {
    return { ok: false, reason: 'El mensaje está vacío; no se envió petición.' };
  }
  if (turns[0].role !== 'user') {
    return { ok: false, reason: 'El historial para Gemini debe iniciar con el rol user.' };
  }
  for (let i = 0; i < turns.length; i++) {
    const txt = turns[i].parts[0]?.text ?? '';
    if (!txt.trim()) return { ok: false, reason: `Turno vacío en posición ${i}.` };
    if (i > 0 && turns[i].role === turns[i - 1].role) {
      return { ok: false, reason: `Roles consecutivos duplicados en posición ${i}.` };
    }
  }
  return { ok: true };
}

export function buildGeminiRequestBody(params: {
  systemInstruction: string;
  history: Pick<AiChatMessage, 'role' | 'text' | 'error'>[];
  latestUserText?: string;
  enableFunctionTools?: boolean;
  enableGoogleSearch?: boolean;
  maxOutputTokens?: number;
}): Record<string, unknown> {
  const contents = normalizeGeminiContents(params.history, params.latestUserText);
  const check = validateGeminiContents(contents);
  if (!check.ok) {
    throw new Error(check.reason);
  }
  const body: Record<string, unknown> = { contents };
  const cleanSys = stripControlChars(params.systemInstruction).trim();
  if (cleanSys) {
    body.systemInstruction = { parts: [{ text: cleanSys }] };
  }
  const tools: Record<string, unknown>[] = [];
  if (params.enableFunctionTools) {
    tools.push(buildGeminiFunctionDeclarations());
  }
  if (params.enableGoogleSearch) {
    tools.push({ google_search: {} });
  }
  if (tools.length > 0) {
    body.tools = tools;
  }
  if (params.maxOutputTokens && params.maxOutputTokens > 0) {
    body.generationConfig = { maxOutputTokens: params.maxOutputTokens };
  }
  return body;
}

export function buildGeminiFunctionResponseBody(params: {
  systemInstruction: string;
  history: Pick<AiChatMessage, 'role' | 'text' | 'error'>[];
  latestUserText?: string;
  functionName: string;
  functionArgs: Record<string, unknown>;
  functionResult: Record<string, unknown>;
}): Record<string, unknown> {
  const baseContents: Array<unknown> = [
    ...normalizeGeminiContents(params.history, params.latestUserText),
    {
      role: 'model',
      parts: [{ functionCall: { name: params.functionName, args: params.functionArgs ?? {} } }],
    },
    {
      role: 'user',
      parts: [
        {
          functionResponse: {
            name: params.functionName,
            response: params.functionResult ?? { ok: false },
          },
        },
      ],
    },
  ];
  const body: Record<string, unknown> = { contents: baseContents };
  const cleanSys = stripControlChars(params.systemInstruction).trim();
  if (cleanSys) {
    body.systemInstruction = { parts: [{ text: cleanSys }] };
  }
  return body;
}

export function mapGeminiHttpError(status: number, rawBody: string): string {
  const sanitized = redactSecretsFromText(rawBody).replace(/\s+/g, ' ').trim().slice(0, 220);
  if (status === 400) {
    const low = sanitized.toLowerCase();
    const hint = low.includes('alternat')
      ? 'El historial tenía turnos consecutivos del mismo rol.'
      : low.includes('tool') || low.includes('google_search')
        ? 'El modelo no admite combinar herramientas y búsqueda web en la misma llamada.'
        : low.includes('model') && low.includes('not found')
          ? 'El nombre del modelo no existe o no es válido.'
          : low.includes('api key') || low.includes('api_key')
            ? 'La clave API de Gemini no es válida.'
            : 'Revisa el modelo seleccionado o los parámetros.';
    return sanitized
      ? `Gemini HTTP 400: ${hint} Detalle redactado: ${sanitized}`
      : `Gemini HTTP 400: ${hint}`;
  }
  if (status === 401 || status === 403) {
    return `Clave rechazada o sin permisos (HTTP ${status}). Verifica tu clave en Ajustes de Lilith.`;
  }
  if (status === 404) {
    return `Modelo o ruta no encontrada (HTTP 404). Revisa el modelo configurado.`;
  }
  if (status === 429) {
    return 'Límite de consultas alcanzado (HTTP 429). Espera unos segundos o revisa tu cuota.';
  }
  return sanitized
    ? `Error HTTP ${status}: ${sanitized}`
    : `Error HTTP ${status}.`;
}

export function extractGeminiCitations(json: unknown): LilithCitation[] {
  const out = new Map<string, LilithCitation>();
  const data = json as {
    candidates?: {
      groundingMetadata?: {
        groundingChunks?: { web?: { uri?: string; title?: string } }[];
      };
    }[];
  };
  const chunks = data?.candidates?.[0]?.groundingMetadata?.groundingChunks ?? [];
  for (const ch of chunks) {
    const uri = ch?.web?.uri?.trim();
    if (uri && (uri.startsWith('https://') || uri.startsWith('http://'))) {
      out.set(uri, { title: ch?.web?.title?.trim() || uri, url: uri });
    }
  }
  return Array.from(out.values());
}

export interface ParsedGeminiFunctionCall {
  name: string;
  args: Record<string, unknown>;
}

export function extractGeminiFunctionCalls(json: unknown): ParsedGeminiFunctionCall[] {
  const data = json as {
    candidates?: {
      content?: {
        parts?: { functionCall?: { name?: string; args?: Record<string, unknown> } }[];
      };
    }[];
  };
  const parts = data?.candidates?.[0]?.content?.parts ?? [];
  const calls: ParsedGeminiFunctionCall[] = [];
  for (const p of parts) {
    if (p?.functionCall?.name) {
      calls.push({
        name: p.functionCall.name,
        args: (p.functionCall.args && typeof p.functionCall.args === 'object') ? p.functionCall.args : {},
      });
    }
  }
  return calls;
}

export function generateHonestLocalReply(params: {
  question: string;
  isBeginner: boolean;
  redactedSummary: string;
  telemetrySummary: string;
  requestedRemoteProvider?: AiProviderKind;
}): string {
  const q = params.question.trim();
  const lower = q.toLowerCase();

  // Honest weather / live-info gate: never invent weather or live data offline.
  const live = evaluateLiveQuery({
    userPrompt: q,
    hasGeminiSearchGrounding: false,
    hasLocationPermission: false,
  });
  if (live.honestFallbackMessage) {
    return live.honestFallbackMessage;
  }

  if (params.requestedRemoteProvider && params.requestedRemoteProvider !== 'local') {
    const preset = AI_PROVIDER_PRESETS[params.requestedRemoteProvider];
    return params.isBeginner
      ? `Ahora estoy en modo local sin clave guardada para ${preset.shortLabel}, así que no invento respuestas externas. Para conectar con ${preset.shortLabel}, abre «Ajustes de clave» arriba, pega tu clave personal y pulsa Probar conexión.`
      : `Sin clave en sesión para ${preset.label} (en web nunca guardamos API keys en localStorage; en Android se cifran con Keystore AES-256-GCM). Configura tu clave en «Ajustes de clave» o cambia al modo Local.`;
  }

  if (lower.includes('batería') || lower.includes('battery') || lower.includes('ahorr')) {
    return humanizeForBeginners(
      `Modo local honesto (sin internet): ${params.telemetrySummary}. Para ahorrar batería, usa el perfil Ahorro y revisa apps en segundo plano en Comprobaciones.`,
      params.isBeginner,
    );
  }

  if (lower.includes('temp') || lower.includes('calor') || lower.includes('térmic') || lower.includes('calient')) {
    return humanizeForBeginners(
      `Modo local honesto: las guardas térmicas pausan pruebas pesadas automáticamente a partir de 39 °C y bloquean escrituras a 42 °C. En web no leemos el sensor físico del teléfono; en la app Android sí.`,
      params.isBeginner,
    );
  }

  if (lower.includes('congel') || lower.includes('descongel')) {
    return humanizeForBeginners(
      `Si congelaste una aplicación y quieres recuperarla, ve a Comprobaciones y abre «Congeladas ahora» o usa el botón «Deshacer» en el Diario.`,
      params.isBeginner,
    );
  }

  if (lower.includes('limpi') || lower.includes('espacio') || lower.includes('almacenamiento') || lower.includes('cach')) {
    return humanizeForBeginners(
      `En la pestaña Limpiar analizamos archivos y carpetas reales que selecciones (y en Android, cachés y carpetas huérfanas de apps quitadas), sin borrar nunca fotos ni documentos personales.`,
      params.isBeginner,
    );
  }

  return humanizeForBeginners(
    `Respuesta local (sin conexión externa): ${params.telemetrySummary}. Puedo orientarte sobre batería, calor, congelar apps, limpieza segura o ayudarte con «Clima de hoy» si conectas Gemini con búsqueda web en «Ajustes de clave».`,
    params.isBeginner,
  );
}

export async function testAiProviderConnection(
  config: OnlineAiConfig,
  apiKey: string,
): Promise<{ ok: boolean; message: string; latencyMs: number }> {
  const start = Date.now();
  if (config.provider === 'local') {
    return {
      ok: true,
      message: 'Modo local listo dentro de tu equipo (no requiere conexión ni clave).',
      latencyMs: Date.now() - start,
    };
  }
  const cleanKey = apiKey.trim();
  if (!cleanKey) {
    return {
      ok: false,
      message: 'Introduce una clave válida antes de probar la conexión.',
      latencyMs: 0,
    };
  }

  const controller = new AbortController();
  const timer = globalThis.setTimeout(() => controller.abort(), 10000);
  const base = (config.baseUrl || AI_PROVIDER_PRESETS[config.provider].defaultBaseUrl).replace(/\/+$/, '');

  try {
    if (config.provider === 'gemini') {
      const modelName = migrateGeminiModelIfNeeded('gemini', config.model, Boolean(config.modelCustomized));
      const model = encodeURIComponent(modelName);
      const resp = await fetch(`${base}/models/${model}:generateContent`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-goog-api-key': cleanKey,
        },
        body: JSON.stringify(
          buildGeminiRequestBody({
            systemInstruction: '',
            history: [],
            latestUserText: 'Responde solo: OK',
            maxOutputTokens: 8,
          }),
        ),
        signal: controller.signal,
      });
      if (!resp.ok) {
        const errBody = await resp.text().catch(() => '');
        return {
          ok: false,
          message: mapGeminiHttpError(resp.status, errBody),
          latencyMs: Date.now() - start,
        };
      }
      return {
        ok: true,
        message: `Conexión verificada con Gemini (${modelName}) en ${Date.now() - start} ms.`,
        latencyMs: Date.now() - start,
      };
    }

    const resp = await fetch(`${base}/chat/completions`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${cleanKey}`,
      },
      body: JSON.stringify({
        model: config.model,
        messages: [{ role: 'user', content: 'Responde solo OK.' }],
        max_tokens: 8,
      }),
      signal: controller.signal,
    });
    if (!resp.ok) {
      const errBody = redactSecretsFromText(await resp.text().catch(() => ''));
      return {
        ok: false,
        message: `Error HTTP ${resp.status}: ${errBody.slice(0, 140) || 'verifica la clave, URL y modelo.'}`,
        latencyMs: Date.now() - start,
      };
    }
    return {
      ok: true,
      message: `Conexión verificada con ${AI_PROVIDER_PRESETS[config.provider].shortLabel} (${config.model}) en ${Date.now() - start} ms.`,
      latencyMs: Date.now() - start,
    };
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') {
      return { ok: false, message: 'Tiempo de espera agotado al probar el proveedor (10 s).', latencyMs: Date.now() - start };
    }
    return {
      ok: false,
      message: redactSecretsFromText(err instanceof Error ? err.message : 'Error de red o CORS.'),
      latencyMs: Date.now() - start,
    };
  } finally {
    globalThis.clearTimeout(timer);
  }
}

export interface RemoteChatResult {
  text: string;
  model: string;
  sourceKind: LilithSourceKind;
  citations: LilithCitation[];
  dataTimestampLabel?: string;
  functionCalls: ParsedGeminiFunctionCall[];
}

export async function sendRemoteAiChat(params: {
  config: OnlineAiConfig;
  apiKey: string;
  history: Pick<AiChatMessage, 'role' | 'text' | 'error'>[];
  userText: string;
  redactedSummary: string;
  includeTelemetrySummary: boolean;
  isBeginner: boolean;
  enableFunctionTools?: boolean;
  enableGoogleSearch?: boolean;
  signal: AbortSignal;
  onDelta: (partialText: string) => void;
}): Promise<RemoteChatResult> {
  const {
    config,
    apiKey,
    history,
    userText,
    redactedSummary,
    includeTelemetrySummary,
    isBeginner,
    enableFunctionTools = true,
    enableGoogleSearch = config.enableWebSearchGrounding !== false,
    signal,
    onDelta,
  } = params;
  const cleanKey = apiKey.trim();
  if (!cleanKey) {
    throw new Error('Falta tu clave en esta sesión. Agrégala en Ajustes de clave.');
  }

  const systemInstruction = [
    'Eres Lilith IA, la asistente técnica honesta y segura de Atlas Core.',
    isBeginner
      ? 'Responde en español claro y amigable, SIN tecnicismos crudos.'
      : 'Responde en español técnico preciso y honesto.',
    'Nunca inventes lecturas de hardware, clima en vivo ni finjas haber aplicado cambios sin recibir confirmación mediante functionResponse.',
    `Fecha y hora local actual: ${formatCurrentTimestampWithZone()}.`,
    includeTelemetrySummary ? `Contexto redactado actual del equipo:\n${redactedSummary}` : '',
  ]
    .filter(Boolean)
    .join('\n\n');

  const base = (config.baseUrl || AI_PROVIDER_PRESETS[config.provider].defaultBaseUrl).replace(/\/+$/, '');

  if (config.provider === 'gemini') {
    const modelName = migrateGeminiModelIfNeeded('gemini', config.model, Boolean(config.modelCustomized));
    const model = encodeURIComponent(modelName);
    const liveEval = evaluateLiveQuery({
      userPrompt: userText,
      hasGeminiSearchGrounding: enableGoogleSearch,
      hasLocationPermission: false,
    });
    if (liveEval.isWeatherQuery && !liveEval.extractedCity && enableGoogleSearch && liveEval.honestFallbackMessage) {
      return {
        text: liveEval.honestFallbackMessage,
        model: modelName,
        sourceKind: 'LOCAL_HONEST',
        citations: [],
        functionCalls: [],
      };
    }

    const doGeminiPost = async (useFn: boolean, useSearch: boolean) => {
      const bodyObj = buildGeminiRequestBody({
        systemInstruction,
        history,
        latestUserText: userText,
        enableFunctionTools: useFn,
        enableGoogleSearch: useSearch,
      });
      return fetch(`${base}/models/${model}:generateContent`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-goog-api-key': cleanKey,
        },
        body: JSON.stringify(bodyObj),
        signal,
      });
    };

    const wantsSearch = enableGoogleSearch && liveEval.requiresLiveData;
    const wantsFn = enableFunctionTools;
    let resp = await doGeminiPost(wantsFn, wantsSearch);

    // Never blindly retry the exact same HTTP 400 payload: adjust ONLY if mixed tools were rejected.
    if (!resp.ok && resp.status === 400 && wantsFn && wantsSearch) {
      const errPreview = await resp.text().catch(() => '');
      if (/tool|google_search|function/i.test(errPreview)) {
        resp = await doGeminiPost(!liveEval.requiresLiveData, liveEval.requiresLiveData);
      } else {
        throw new Error(mapGeminiHttpError(400, errPreview));
      }
    }

    if (!resp.ok) {
      const errText = await resp.text().catch(() => '');
      throw new Error(mapGeminiHttpError(resp.status, errText));
    }

    const json = (await resp.json()) as {
      candidates?: { content?: { parts?: { text?: string }[] } }[];
    };
    const functionCalls = extractGeminiFunctionCalls(json);
    const citations = extractGeminiCitations(json);
    const finalTxt = json.candidates?.[0]?.content?.parts?.map((p) => p.text ?? '').join('').trim() ?? '';

    if (!finalTxt && functionCalls.length === 0) {
      throw new Error('Gemini devolvió una respuesta vacía.');
    }
    if (finalTxt) onDelta(finalTxt);

    const sourceKind: LilithSourceKind =
      functionCalls.length > 0
        ? 'INTERNAL_TOOL'
        : citations.length > 0
          ? 'WEB_SEARCH'
          : 'MODEL_KNOWLEDGE';

    return {
      text: finalTxt,
      model: modelName,
      sourceKind,
      citations,
      dataTimestampLabel: citations.length > 0 ? formatCurrentTimestampWithZone() : undefined,
      functionCalls,
    };
  }

  // Groq & OpenAI compatible
  const liveEval = evaluateLiveQuery({
    userPrompt: userText,
    hasGeminiSearchGrounding: false,
    hasLocationPermission: false,
  });
  if (liveEval.isWeatherQuery && liveEval.honestFallbackMessage) {
    return {
      text: liveEval.honestFallbackMessage,
      model: config.model,
      sourceKind: 'LOCAL_HONEST',
      citations: [],
      functionCalls: [],
    };
  }

  const recentTurns = history
    .filter((m) => !m.error && m.text.trim().length > 0)
    .slice(-10)
    .map((m) => ({
      role: m.role === 'user' ? ('user' as const) : ('assistant' as const),
      content: m.text,
    }));

  const resp = await fetch(`${base}/chat/completions`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${cleanKey}`,
    },
    body: JSON.stringify({
      model: config.model,
      stream: true,
      messages: [
        { role: 'system', content: systemInstruction },
        ...recentTurns,
        { role: 'user', content: userText },
      ],
    }),
    signal,
  });

  if (!resp.ok) {
    const errText = redactSecretsFromText(await resp.text().catch(() => ''));
    throw new Error(`El proveedor respondió HTTP ${resp.status}: ${errText.slice(0, 180) || 'revisa clave o modelo.'}`);
  }

  if (resp.body && typeof resp.body.getReader === 'function') {
    const reader = resp.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    let fullText = '';
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const lines = buffer.split('\n');
      buffer = lines.pop() ?? '';
      for (const rawLine of lines) {
        const line = rawLine.trim();
        if (!line.startsWith('data:')) continue;
        const payload = line.slice(5).trim();
        if (!payload || payload === '[DONE]') continue;
        try {
          const parsed = JSON.parse(payload) as {
            choices?: { delta?: { content?: string }; message?: { content?: string } }[];
          };
          const chunk = parsed.choices?.[0]?.delta?.content ?? parsed.choices?.[0]?.message?.content ?? '';
          if (chunk) {
            fullText += chunk;
            onDelta(fullText);
          }
        } catch {
          // ignore partial JSON line
        }
      }
    }
    if (fullText.trim()) {
      return {
        text: fullText.trim(),
        model: config.model,
        sourceKind: 'MODEL_KNOWLEDGE',
        citations: [],
        functionCalls: [],
      };
    }
  }

  throw new Error('No se recibió texto del proveedor.');
}

export async function sendGeminiFunctionResponseTurn(params: {
  config: OnlineAiConfig;
  apiKey: string;
  history: Pick<AiChatMessage, 'role' | 'text' | 'error'>[];
  latestUserText?: string;
  systemInstruction: string;
  functionName: string;
  functionArgs: Record<string, unknown>;
  functionResult: Record<string, unknown>;
}): Promise<string> {
  const { config, apiKey, history, latestUserText, systemInstruction, functionName, functionArgs, functionResult } = params;
  const base = (config.baseUrl || AI_PROVIDER_PRESETS.gemini.defaultBaseUrl).replace(/\/+$/, '');
  const modelName = migrateGeminiModelIfNeeded('gemini', config.model, Boolean(config.modelCustomized));
  const model = encodeURIComponent(modelName);
  const resp = await fetch(`${base}/models/${model}:generateContent`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-goog-api-key': apiKey.trim(),
    },
    body: JSON.stringify(
      buildGeminiFunctionResponseBody({
        systemInstruction,
        history,
        latestUserText,
        functionName,
        functionArgs,
        functionResult,
      }),
    ),
  });
  if (!resp.ok) {
    const errText = await resp.text().catch(() => '');
    throw new Error(mapGeminiHttpError(resp.status, errText));
  }
  const json = (await resp.json()) as {
    candidates?: { content?: { parts?: { text?: string }[] } }[];
  };
  return json.candidates?.[0]?.content?.parts?.map((p) => p.text ?? '').join('').trim() || 'Acción procesada.';
}
