/**
 * Atlas Core — Motor de proveedores de Lilith IA (modo local honesto + Gemini/Groq/OpenAI compatibles).
 * REGLA ESTRICTA DE PRIVACIDAD WEB:
 * Las claves API NUNCA se guardan en localStorage, sessionStorage, cookies, logs ni URLs.
 * En el navegador viven exclusivamente en memoria RAM de sesión (Map en runtime) y se borran al recargar.
 * En la app Android se cifran con Android Keystore (AES-256-GCM).
 */

import { AiChatMessage, AiProviderKind, OnlineAiConfig } from '../types/atlas';
import { humanizeForBeginners } from './antiJargon';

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
    noteBeginner: 'Funciona dentro de tu dispositivo sin enviar nada afuera. No inventa respuestas de internet.',
    noteAdvanced: 'Motor de reglas y diagnóstico local (sin llamadas HTTP externas ni envío de claves).',
  },
  gemini: {
    id: 'gemini',
    label: 'Google Gemini',
    shortLabel: 'Gemini',
    defaultBaseUrl: 'https://generativelanguage.googleapis.com/v1beta',
    models: ['gemini-2.5-flash', 'gemini-2.5-flash-lite', 'gemini-2.5-pro'],
    requiresKey: true,
    noteBeginner: 'Conecta con tu clave personal de Google Gemini. Solo se usa en esta sesión.',
    noteAdvanced: 'API REST Gemini v1beta con streaming SSE cuando está disponible. Clave solo en RAM de sesión.',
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
    .replace(/AIza[0-9A-Za-z_-]{20,}/g, '[CLAVE_GEMINI_REDACTADA]')
    .replace(/gsk_[0-9A-Za-z]{16,}/g, '[CLAVE_GROQ_REDACTADA]')
    .replace(/sk-[0-9A-Za-z_-]{16,}/g, '[CLAVE_API_REDACTADA]')
    .replace(/Bearer\s+[0-9A-Za-z._-]+/gi, 'Bearer [REDACTADO]');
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

  if (lower.includes('código 12') || lower.includes('codigo 12')) {
    return params.isBeginner
      ? 'Código 12 activo: puedes usar el botón «Comprobar todo» en el Panel para revisar las 12 áreas de tu teléfono paso a paso (memoria, batería, calor, almacenamiento, apps congeladas, red y permisos).'
      : 'Código 12 reconocido: el Panel ejecuta los 12 diagnósticos reales (CPU, RAM, batería, temperatura, almacenamiento, apps/congeladas, permisos, DNS/red, pantalla, Shizuku/Dhizuku, módulos y diario/guardas).';
  }

  if (params.requestedRemoteProvider && params.requestedRemoteProvider !== 'local') {
    const preset = AI_PROVIDER_PRESETS[params.requestedRemoteProvider];
    return params.isBeginner
      ? `Ahora estoy en modo local sin clave guardada para ${preset.shortLabel}, así que no invento respuestas externas. Para conectar con ${preset.shortLabel}, abre «Ajustes de Lilith» arriba, pega tu clave personal y pulsa Probar conexión.`
      : `Sin clave en sesión para ${preset.label} (en web nunca guardamos API keys en localStorage; en Android se cifran con Keystore AES-256-GCM). Configura tu clave en «Ajustes de Lilith» o cambia al modo Local.`;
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
      `Si congelaste una aplicación y quieres recuperarla, ve a Comprobaciones (en Lilith › Comprobaciones) y abre la tarjeta destacada «Congeladas ahora» o usa el botón «Deshacer» en el Diario.`,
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
    `Respuesta local (sin conexión externa): ${params.telemetrySummary}. Puedo orientarte sobre batería, calor, congelar apps, limpieza segura o ejecutar «Código 12». Si quieres respuestas amplias en la nube, conecta Gemini, Groq u OpenAI desde «Ajustes de Lilith».`,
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
      const model = encodeURIComponent(config.model || 'gemini-2.5-flash');
      const resp = await fetch(`${base}/models/${model}:generateContent`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-goog-api-key': cleanKey,
        },
        body: JSON.stringify({
          contents: [{ role: 'user', parts: [{ text: 'Responde solo: OK' }] }],
          generationConfig: { maxOutputTokens: 8 },
        }),
        signal: controller.signal,
      });
      if (!resp.ok) {
        const errBody = redactSecretsFromText(await resp.text().catch(() => ''));
        return {
          ok: false,
          message: `Error Gemini HTTP ${resp.status}: ${errBody.slice(0, 140) || 'revisa clave o modelo.'}`,
          latencyMs: Date.now() - start,
        };
      }
      return {
        ok: true,
        message: `Conexión verificada con Gemini (${config.model}) en ${Date.now() - start} ms.`,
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

export async function sendRemoteAiChat(params: {
  config: OnlineAiConfig;
  apiKey: string;
  history: Pick<AiChatMessage, 'role' | 'text'>[];
  userText: string;
  redactedSummary: string;
  includeTelemetrySummary: boolean;
  isBeginner: boolean;
  signal: AbortSignal;
  onDelta: (partialText: string) => void;
}): Promise<{ text: string; model: string }> {
  const { config, apiKey, history, userText, redactedSummary, includeTelemetrySummary, isBeginner, signal, onDelta } = params;
  const cleanKey = apiKey.trim();
  if (!cleanKey) {
    throw new Error('Falta tu clave en esta sesión. Agrégala en Ajustes de Lilith.');
  }

  const systemInstruction = [
    'Eres Lilith IA, la asistente técnica honesta y segura de Atlas Core.',
    isBeginner
      ? 'Responde en español claro y amigable, SIN tecnicismos crudos (evita adb, UID 2000, dumpsys, SHA-256, JSON o nombres internos).'
      : 'Responde en español técnico preciso y honesto.',
    'Nunca inventes lecturas de hardware ni finjas que aplicaste comandos en Android.',
    includeTelemetrySummary ? `Contexto redactado actual del equipo:\n${redactedSummary}` : '',
  ]
    .filter(Boolean)
    .join('\n\n');

  const recentTurns = history
    .filter((m) => m.text.trim().length > 0)
    .slice(-10)
    .map((m) => ({
      role: m.role === 'user' ? ('user' as const) : ('assistant' as const),
      content: m.text,
    }));

  const base = (config.baseUrl || AI_PROVIDER_PRESETS[config.provider].defaultBaseUrl).replace(/\/+$/, '');

  if (config.provider === 'gemini') {
    const model = encodeURIComponent(config.model || 'gemini-2.5-flash');
    const contents = [
      ...recentTurns.map((t) => ({
        role: t.role === 'assistant' ? 'model' : 'user',
        parts: [{ text: t.content }],
      })),
      { role: 'user', parts: [{ text: userText }] },
    ];

    // Prefer streaming SSE; fallback seamlessly if body has no readable stream
    const resp = await fetch(`${base}/models/${model}:streamGenerateContent?alt=sse`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-goog-api-key': cleanKey,
      },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text: systemInstruction }] },
        contents,
      }),
      signal,
    });

    if (!resp.ok) {
      const errText = redactSecretsFromText(await resp.text().catch(() => ''));
      throw new Error(`Gemini respondió HTTP ${resp.status}: ${errText.slice(0, 180) || 'revisa tu clave y cuota.'}`);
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
              candidates?: { content?: { parts?: { text?: string }[] } }[];
            };
            const chunk = parsed.candidates?.[0]?.content?.parts?.map((p) => p.text ?? '').join('') ?? '';
            if (chunk) {
              fullText += chunk;
              onDelta(fullText);
            }
          } catch {
            // ignore partial SSE chunk
          }
        }
      }
      if (fullText.trim()) {
        return { text: fullText.trim(), model: config.model };
      }
    }

    // Fallback non-streaming response parse if body wasn't streamed
    const fallbackResp = await fetch(`${base}/models/${model}:generateContent`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-goog-api-key': cleanKey,
      },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text: systemInstruction }] },
        contents,
      }),
      signal,
    });
    if (!fallbackResp.ok) {
      throw new Error(`Gemini HTTP ${fallbackResp.status}`);
    }
    const json = (await fallbackResp.json()) as {
      candidates?: { content?: { parts?: { text?: string }[] } }[];
    };
    const finalTxt = json.candidates?.[0]?.content?.parts?.map((p) => p.text ?? '').join('').trim();
    if (!finalTxt) throw new Error('Gemini devolvió una respuesta vacía.');
    return { text: finalTxt, model: config.model };
  }

  // Groq & OpenAI compatible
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
      return { text: fullText.trim(), model: config.model };
    }
  }

  throw new Error('No se recibió texto del proveedor.');
}
